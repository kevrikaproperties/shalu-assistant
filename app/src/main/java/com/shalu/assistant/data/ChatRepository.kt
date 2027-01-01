package com.shalu.assistant.data

import android.content.Context
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.auth.FirebaseAuth
import com.shalu.assistant.modules.GeminiChatEngine
import com.shalu.assistant.modules.ShaluConversationMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.tasks.await

data class ChatSendResult(val reply: String, val syncWarning: String? = null)

class ChatRepository(context: Context) {
    private val db = ShaluDatabase.get(context.applicationContext)
    private val messages = db.chatMessageDao()
    private val memories = db.memoryDao()
    private val firestore = FirebaseFirestore.getInstance()
    private val engine = GeminiChatEngine()

    fun observeMessages(): Flow<List<ChatMessageEntity>> = messages.observeAll()
    fun observeMemories(): Flow<List<MemoryEntity>> = memories.observeAll()

    suspend fun restoreMemories(uid: String): String? {
        return try {
            val user = FirebaseAuth.getInstance().currentUser
                ?: return "Sign in to sync your memories."
            require(user.uid == uid) { "Signed-in account mismatch; cloud sync paused." }
            user.getIdToken(true).await()
            val docs = firestore.collection("users").document(uid)
                .collection("memories").get().await().documents
            val remote = docs.mapNotNull { doc ->
                val value = doc.getString("content") ?: return@mapNotNull null
                MemoryEntity(
                    id = doc.id,
                    content = value,
                    createdAtMillis = doc.getLong("createdAtMillis") ?: 0L,
                    updatedAtMillis = doc.getLong("updatedAtMillis") ?: 0L
                )
            }
            val localById = memories.getAll().associateBy { it.id }
            val remoteById = remote.associateBy { it.id }
            val newerRemote = remote.filter { item ->
                val local = localById[item.id]
                local == null || item.updatedAtMillis > local.updatedAtMillis
            }
            if (newerRemote.isNotEmpty()) memories.upsertAll(newerRemote)
            localById.values.filter { local ->
                val remoteItem = remoteById[local.id]
                remoteItem == null || local.updatedAtMillis > remoteItem.updatedAtMillis
            }.forEach { local ->
                firestore.collection("users").document(uid).collection("memories")
                    .document(local.id).set(
                        mapOf(
                            "content" to local.content,
                            "createdAtMillis" to local.createdAtMillis,
                            "updatedAtMillis" to local.updatedAtMillis
                        )
                    ).await()
            }
            null
        } catch (_: Exception) {
            "Offline Saved • memory sync will retry when your account and connection are ready."
        }
    }

    suspend fun send(uid: String, rawText: String, mode: ShaluConversationMode = ShaluConversationMode.JUST_US): ChatSendResult {
        val user = FirebaseAuth.getInstance().currentUser
            ?: throw IllegalStateException("Please sign in before sending a cloud-synced message.")
        require(user.uid == uid) { "Signed-in account mismatch; sync paused." }
        user.getIdToken(true).await()
        val text = rawText.trim()
        require(text.isNotBlank()) { "Type a message first." }

        val userMessage = ChatMessageEntity(role = "user", text = text)
        messages.insert(userMessage)
        var syncWarning = saveMessage(uid, userMessage)

        val commandAttempt = runCatching { handleMemoryCommand(uid, text) }
        val commandReply = commandAttempt.getOrNull()
        if (commandAttempt.isFailure && syncWarning == null) {
            syncWarning = "Offline Saved • memory change is kept on this device and will retry."
        }
        val reply = commandReply ?: if (commandAttempt.isFailure) {
            "I couldn't sync that memory right now. It's kept locally and will retry when the connection is ready."
        } else {
            val recent = messages.latest(16).asReversed()
            val savedMemories = memories.getAll().map { it.content }
            engine.reply(recent, savedMemories, mode)
        }

        val assistantMessage = ChatMessageEntity(role = "assistant", text = reply)
        messages.insert(assistantMessage)
        val assistantSyncWarning = saveMessage(uid, assistantMessage)
        if (syncWarning == null) syncWarning = assistantSyncWarning
        return ChatSendResult(reply, syncWarning)
    }

    private suspend fun handleMemoryCommand(uid: String, text: String): String? {
        val normalized = text.trim()
        val lower = normalized.lowercase()

        if (lower == "what do you remember?" || lower == "what do you remember" ||
            lower == "நினைவில் என்ன இருக்கு?" || lower == "என்ன நினைவில் இருக்கு?") {
            val all = memories.getAll()
            return if (all.isEmpty()) {
                "I don't have any saved memories yet. Use “Remember that …” to save something."
            } else {
                "Here are your saved memories:\n" + all.joinToString("\n") { "• " + it.content }
            }
        }

        if (lower == "forget all memories" || lower == "forget everything") {
            memories.clear()
            val collection = firestore.collection("users").document(uid).collection("memories")
            collection.get().await().documents.forEach { it.reference.delete().await() }
            return "All saved memories have been cleared from this device and your cloud profile."
        }

        if (lower.startsWith("forget ")) {
            val phrase = normalized.substringAfter(' ').trim().trim('"')
            if (phrase.isBlank()) return "Tell me which memory you want me to forget."
            val matches = memories.getAll().filter { it.content.contains(phrase, ignoreCase = true) }
            matches.forEach { memory ->
                memories.delete(memory.id)
                firestore.collection("users").document(uid).collection("memories")
                    .document(memory.id).delete().await()
            }
            return if (matches.isEmpty()) "I couldn't find a saved memory matching that phrase."
            else "Removed " + matches.size + " matching saved memory item(s)."
        }

        val memoryText = when {
            lower.startsWith("remember that ") -> normalized.substring(14).trim()
            lower.startsWith("remember ") -> normalized.substring(9).trim()
            lower.startsWith("நினைவில் வை ") -> normalized.substringAfter("நினைவில் வை ").trim()
            else -> ""
        }
        if (memoryText.isNotBlank()) {
            val memory = MemoryEntity(content = memoryText)
            memories.insert(memory)
            firestore.collection("users").document(uid).collection("memories")
                .document(memory.id).set(
                    mapOf(
                        "content" to memory.content,
                        "createdAtMillis" to memory.createdAtMillis,
                        "updatedAtMillis" to memory.updatedAtMillis
                    )
                ).await()
            return "Saved to your personal memory: " + memory.content
        }
        return null
    }

    private suspend fun saveMessage(uid: String, message: ChatMessageEntity): String? {
        return try {
            firestore.collection("users").document(uid).collection("chat_messages")
                .document(message.id).set(
                    mapOf(
                        "role" to message.role,
                        "text" to message.text,
                        "createdAtMillis" to message.createdAtMillis
                    )
                ).await()
            null
        } catch (error: Exception) {
            "Offline Saved • message kept on this device; cloud sync will retry."
        }
    }
}
