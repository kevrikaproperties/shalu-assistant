package com.shalu.assistant.data
import android.content.Context
import android.util.Log
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.auth.FirebaseAuth
import com.shalu.assistant.modules.GeminiChatEngine
import com.shalu.assistant.modules.ShaluConversationMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

data class ChatSendResult(val reply:String,val syncWarning:String?=null,val aiError:String?=null)

/**
 * Just Us -> shalu_just_us_chat.db + users/{uid}/private_personal_chat
 * Work -> shalu_work_chat.db + users/{uid}/chat_messages
 * The former shared local history is deliberately not read into either transcript.
 */
class ChatRepository(context:Context){
 private val appContext=context.applicationContext
 private val justUsMessages=JustUsChatDatabase.get(appContext).chatMessageDao()
 private val workMessages=WorkChatDatabase.get(appContext).chatMessageDao()
 private val memories=ShaluDatabase.get(appContext).memoryDao()
 private val firestore by lazy { FirebaseFirestore.getInstance() }
 private val engine=GeminiChatEngine()
 private fun messagesFor(mode:ShaluConversationMode):ChatMessageDao=
  if(mode==ShaluConversationMode.WORK) workMessages else justUsMessages
 fun observeMessages(mode:ShaluConversationMode=ShaluConversationMode.JUST_US):Flow<List<ChatMessageEntity>> =
  messagesFor(mode).observeAll()
 fun observeMemories():Flow<List<MemoryEntity>> =memories.observeAll()

 suspend fun restoreMemories(uid:String):String? { return try {
  val user=FirebaseAuth.getInstance().currentUser?:return "Sign in to sync your personal memories."
  require(user.uid==uid){"Signed-in account mismatch; cloud sync paused."}
  user.getIdToken(true).await()
  val docs=firestore.collection("users").document(uid).collection("memories").get().await().documents
  val remote=docs.mapNotNull{doc->
   val value=doc.getString("content")?:return@mapNotNull null
   MemoryEntity(id=doc.id,content=value,createdAtMillis=doc.getLong("createdAtMillis")?:0L,
    updatedAtMillis=doc.getLong("updatedAtMillis")?:0L)
  }
  val localById=memories.getAll().associateBy{it.id}
  val remoteById=remote.associateBy{it.id}
  val newer=remote.filter{item->val local=localById[item.id];local==null||item.updatedAtMillis>local.updatedAtMillis}
  if(newer.isNotEmpty()) memories.upsertAll(newer)
  localById.values.filter{local->val remoteItem=remoteById[local.id];remoteItem==null||local.updatedAtMillis>remoteItem.updatedAtMillis}.forEach{local->
   firestore.collection("users").document(uid).collection("memories").document(local.id).set(mapOf(
    "content" to local.content,"createdAtMillis" to local.createdAtMillis,"updatedAtMillis" to local.updatedAtMillis
   )).await()
  }
  null
 } catch (_: Exception) { "Offline Saved • personal memory sync will retry when your account and connection are ready." } }

 suspend fun send(uid:String,rawText:String,mode:ShaluConversationMode=ShaluConversationMode.JUST_US):ChatSendResult {
  val text=rawText.trim()
  require(text.isNotBlank()) { "Type a message first." }
  val modeMessages=messagesFor(mode)
  val userMessage=ChatMessageEntity(role="user",text=text)
  modeMessages.insert(userMessage)

  // Local-first: Firebase/Auth/Firestore failures must never block a conversation.
  val authUser=FirebaseAuth.getInstance().currentUser
  val cloudUid=uid.takeIf { it.isNotBlank() && authUser?.uid==it }
  var syncWarning:String?=null
  if(cloudUid!=null) {
   runCatching { authUser!!.getIdToken(true).await(); saveMessage(cloudUid,userMessage,mode) }
    .onFailure { syncWarning="Saved on this device. Cloud sync will retry after account permissions are ready." }
  } else {
   syncWarning="Saved on this device. Sign in to sync this chat."
  }

  val commandReply=if(mode==ShaluConversationMode.JUST_US) runCatching { handleMemoryCommandLocal(text) }.getOrNull() else null
  var aiError:String?=null
  val reply=commandReply ?: try {
   val recent=modeMessages.latest(16).asReversed()
   val saved=if(mode==ShaluConversationMode.JUST_US) memories.getAll().map { it.content } else emptyList()
   engine.reply(recent,saved,mode)
  } catch (error:Exception) {
   val detail=generateSequence(error as Throwable?) { it.cause }.take(5)
    .joinToString(" <- ") { cause -> cause.javaClass.simpleName+": "+(cause.message?: "no message") }
   aiError=detail
   Log.e("ShaluChatAI","Live AI request failed: $detail",error)
   "SHALU AI connection failed. Debug: $detail"
  }
  val assistantMessage=ChatMessageEntity(role="assistant",text=reply)
  modeMessages.insert(assistantMessage)
  if(cloudUid!=null) runCatching { saveMessage(cloudUid,assistantMessage,mode) }
   .onFailure { syncWarning="Reply saved locally; cloud sync will retry." }
  return ChatSendResult(reply,syncWarning,aiError)
 }

 private suspend fun handleMemoryCommandLocal(text:String):String? {
  val normalized=text.trim()
  val lower=normalized.lowercase()
  if(lower=="what do you remember?"||lower=="what do you remember"||lower=="நினைவில் என்ன இருக்கு?"||lower=="என்ன நினைவில் இருக்கு?") {
   val all=memories.getAll()
   return if(all.isEmpty()) "I don't have any saved personal memories yet. Use “Remember that …” to save something."
    else "Here are your saved personal memories:\n"+all.joinToString("\n") { "• "+it.content }
  }
  if(lower=="forget all memories"||lower=="forget everything") {
   memories.clear()
   return "All saved personal memories have been cleared from this device."
  }
  if(lower.startsWith("forget ")) {
   val phrase=normalized.substringAfter(' ').trim().trim('"')
   if(phrase.isBlank()) return "Tell me which personal memory you want me to forget."
   val matches=memories.getAll().filter { it.content.contains(phrase,ignoreCase=true) }
   matches.forEach { memories.delete(it.id) }
   return if(matches.isEmpty()) "I couldn't find a saved personal memory matching that phrase."
    else "Removed "+matches.size+" matching personal memory item(s) from this device."
  }
  val memoryText=when {
   lower.startsWith("remember that ")->normalized.substring(14).trim()
   lower.startsWith("remember ")->normalized.substring(9).trim()
   lower.startsWith("நினைவில் வை ")->normalized.substringAfter("நினைவில் வை ").trim()
   else->""
  }
  if(memoryText.isNotBlank()) {
   memories.insert(MemoryEntity(content=memoryText))
   return "Saved to your personal memory on this device: "+memoryText
  }
  return null
 }

 private suspend fun saveMessage(uid:String,message:ChatMessageEntity,mode:ShaluConversationMode):String?=try{
  val userDoc=firestore.collection("users").document(uid)
  val target=if(mode==ShaluConversationMode.WORK)
   userDoc.collection("office_crm").document("workspace").collection("chat_messages").document(message.id)
  else userDoc.collection("private_personal_chat").document(message.id)
  target.set(mapOf("role" to message.role,"text" to message.text,"createdAtMillis" to message.createdAtMillis,"mode" to mode.name)).await()
  null
 }catch(_:Exception){"Offline Saved • message kept in this mode's separate local storage; cloud sync will retry."}
}
