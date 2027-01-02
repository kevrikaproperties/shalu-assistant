package com.shalu.assistant.modules
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.AudioFocusRequest
import android.media.MediaPlayer
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Optional key-backed ElevenLabs speech; key-free devices use the best installed Tamil Android TTS voice. */
class NeuralVoiceController(context:Context){
 @Volatile var lastError:String?=null
  private set
 private val appContext=context.applicationContext
 private val fallback=TamilEnglishVoiceController(appContext)
 private fun preferences()=runCatching{
  val key=MasterKey.Builder(appContext).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
  EncryptedSharedPreferences.create(appContext,"shalu_neural_voice",key,
   EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
   EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
 }.getOrNull()
 fun saveCredentials(apiKey:String,voiceId:String):Boolean{
  if(apiKey.isBlank()||!voiceId.matches(Regex("[A-Za-z0-9_-]{5,64}")))return false
  return runCatching{preferences()?.edit()?.putString("api_key",apiKey.trim())
   ?.putString("voice_id",voiceId.trim())?.apply()?:return false;true}.getOrDefault(false)
 }
 fun hasCredentials():Boolean{
  val p=preferences()?:return false
  return !p.getString("api_key",null).isNullOrBlank()&&!p.getString("voice_id",null).isNullOrBlank()
 }
 fun clearCredentials(){preferences()?.edit()?.remove("api_key")?.remove("voice_id")?.apply()}
 suspend fun speak(text:String,tamil:Boolean=false):Boolean{
  if(text.isBlank())return false
  val credentials=withContext(Dispatchers.IO){val p=preferences();p?.getString("api_key",null).orEmpty() to p?.getString("voice_id",null).orEmpty()}
  val apiKey=credentials.first;val voiceId=credentials.second
  if(apiKey.isBlank()||voiceId.isBlank()) return fallback.speakReliable(text,tamil)
  lastError=null
  return try{
   val file=withContext(Dispatchers.IO){
    val temp=File.createTempFile("shalu_neural_",".mp3",appContext.cacheDir)
    try{requestNeuralAudio(apiKey,voiceId,text,temp);temp}catch(e:Exception){temp.delete();throw e}
   }
   try{withContext(Dispatchers.Main){playAudio(file)};true}finally{file.delete()}
  }catch(error:Exception){
   lastError=error.message ?: error.javaClass.simpleName
   android.widget.Toast.makeText(appContext,"Neural voice: $lastError",android.widget.Toast.LENGTH_LONG).show()
   fallback.speakReliable(text,tamil)
  }
 }
 /** MP3 from neural voice, or WAV from Android TTS when offline. */
 suspend fun createAudioFile(text:String,tamil:Boolean,outputDirectory:File,baseName:String):File?{
  if(text.isBlank())return null
  outputDirectory.mkdirs()
  val credentials=withContext(Dispatchers.IO){val p=preferences();p?.getString("api_key",null).orEmpty() to p?.getString("voice_id",null).orEmpty()}
  val apiKey=credentials.first;val voiceId=credentials.second
  if(apiKey.isNotBlank()&&voiceId.isNotBlank()){
   val mp3=File(outputDirectory,"$baseName.mp3")
   val ok=runCatching{withContext(Dispatchers.IO){requestNeuralAudio(apiKey,voiceId,text,mp3)};mp3.exists()&&mp3.length()>0L}.getOrDefault(false)
   if(ok)return mp3
   mp3.delete()
  }
  val wav=File(outputDirectory,"$baseName.wav")
  val ok=runCatching{fallback.synthesizeToFile(text,tamil,wav)}.getOrDefault(false)
  if(ok&&wav.exists()&&wav.length()>0L)return wav
  wav.delete();return null
 }
 private fun requestNeuralAudio(apiKey:String,voiceId:String,text:String,destination:File){
  val connection=(URL("https://api.elevenlabs.io/v1/text-to-speech/$voiceId").openConnection() as HttpURLConnection).apply{
   requestMethod="POST";connectTimeout=15000;readTimeout=45000;doOutput=true
   setRequestProperty("xi-api-key",apiKey);setRequestProperty("Content-Type","application/json");setRequestProperty("Accept","audio/mpeg")
  }
  try{
   val payload=JSONObject().put("text",text.take(4500)).put("model_id","eleven_multilingual_v2")
    .put("voice_settings",JSONObject().put("stability",0.48).put("similarity_boost",0.78)
     .put("style",0.32).put("use_speaker_boost",true))
   connection.outputStream.use{it.write(payload.toString().toByteArray(Charsets.UTF_8))}
   if(connection.responseCode !in 200..299) {
    val code=connection.responseCode
    val detail=runCatching { (connection.errorStream ?: connection.inputStream).bufferedReader().use { it.readText() }.take(1200) }.getOrDefault("")
    val message=runCatching { JSONObject(detail).optJSONObject("detail")?.optString("message") }.getOrNull().orEmpty()
    throw IllegalStateException("ElevenLabs HTTP $code: " + (message.ifBlank { detail.ifBlank { connection.responseMessage } }))
   }
   destination.parentFile?.mkdirs()
   connection.inputStream.use{input->destination.outputStream().use(input::copyTo)}
  }finally{connection.disconnect()}
 }
 private suspend fun playAudio(file:File)=suspendCancellableCoroutine<Unit>{continuation->
  val player=MediaPlayer()
  val audio=appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
  val attrs=AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build()
  val focus=AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT).setAudioAttributes(attrs).build()
  audio.requestAudioFocus(focus)
  fun release(){runCatching{player.release()};runCatching{audio.abandonAudioFocusRequest(focus)}}
  continuation.invokeOnCancellation{runCatching{player.stop()};release()}
  player.setAudioAttributes(attrs)
  player.setOnPreparedListener{it.start()}
  player.setOnCompletionListener{release();if(continuation.isActive)continuation.resume(Unit)}
  player.setOnErrorListener{_,what,extra->
   release()
   if(continuation.isActive)continuation.resumeWithException(IllegalStateException("Neural audio playback failed ($what/$extra)."))
   true
  }
  try{player.setDataSource(file.absolutePath);player.prepareAsync()}
  catch(e:Exception){release();if(continuation.isActive)continuation.resumeWithException(e)}
 }
 fun release(){fallback.release()}
}
