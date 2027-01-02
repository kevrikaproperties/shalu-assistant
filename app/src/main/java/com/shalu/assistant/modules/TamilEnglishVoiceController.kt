package com.shalu.assistant.modules
import android.content.Context
import android.media.AudioAttributes
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

class TamilEnglishVoiceController(context:Context):TextToSpeech.OnInitListener{
 private var engine:TextToSpeech?=TextToSpeech(context.applicationContext,this)
 private var ready=false
 override fun onInit(status:Int){
  ready=status==TextToSpeech.SUCCESS
  if(ready){
   engine?.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
   engine?.setPitch(1.12f);engine?.setSpeechRate(0.95f)
   val voices=engine?.voices.orEmpty().filter { it.locale.language.equals("ta",true) && it.locale.country.equals("IN",true) }
   val preferred=voices.sortedWith(
    compareByDescending<android.speech.tts.Voice> { it.name.contains("female",true) }
     .thenBy { it.isNetworkConnectionRequired }
     .thenByDescending { it.quality }
   ).firstOrNull()
   if(preferred!=null) engine?.voice=preferred
  }
 }
 fun speak(text:String,tamil:Boolean=false){
  if(!ready||text.isBlank())return
  val locale=if(tamil)Locale("ta","IN")else Locale("en","IN")
  val result=engine?.setLanguage(locale)?:TextToSpeech.ERROR
  if(result>=TextToSpeech.LANG_AVAILABLE)engine?.speak(text.trim(),TextToSpeech.QUEUE_FLUSH,null,"shalu_voice")
  else{engine?.language=Locale.getDefault();engine?.speak(text.trim(),TextToSpeech.QUEUE_FLUSH,null,"shalu_voice_fallback")}
 }
 suspend fun speakReliable(text:String,tamil:Boolean=false):Boolean {
  if(text.isBlank()) return false
  val initialized=withTimeoutOrNull(12000L){while(!ready&&engine!=null) delay(40L);ready} ?: false
  if(!initialized) return false
  val local=engine ?: return false
  val locale=if(tamil) Locale("ta","IN") else Locale("en","IN")
  if(local.setLanguage(locale)<TextToSpeech.LANG_AVAILABLE) local.language=Locale.getDefault()
  local.setPitch(1.12f);local.setSpeechRate(0.95f)
  return withContext(Dispatchers.Main) {
   suspendCancellableCoroutine { continuation ->
    val id="shalu_speech_${UUID.randomUUID()}"
    local.setOnUtteranceProgressListener(object:UtteranceProgressListener(){
     override fun onStart(utteranceId:String)=Unit
     override fun onDone(utteranceId:String){if(utteranceId==id&&continuation.isActive)continuation.resume(true)}
     override fun onError(utteranceId:String){if(utteranceId==id&&continuation.isActive)continuation.resume(false)}
     override fun onError(utteranceId:String,errorCode:Int){if(utteranceId==id&&continuation.isActive)continuation.resume(false)}
    })
    val result=local.speak(text.trim(),TextToSpeech.QUEUE_FLUSH,null,id)
    if(result!=TextToSpeech.SUCCESS&&continuation.isActive)continuation.resume(false)
    continuation.invokeOnCancellation{runCatching{local.stop()}}
   }
  }
 }
 suspend fun synthesizeToFile(text:String,tamil:Boolean,destination:File):Boolean{
  if(text.isBlank())return false
  val initialized=withTimeoutOrNull(10000L){while(!ready&&engine!=null)delay(50L);ready}?:false
  if(!initialized)return false
  val localEngine=engine?:return false
  destination.parentFile?.mkdirs()
  val locale=if(tamil)Locale("ta","IN")else Locale("en","IN")
  if(localEngine.setLanguage(locale)<TextToSpeech.LANG_AVAILABLE)localEngine.language=Locale.getDefault()
  localEngine.setPitch(1.12f);localEngine.setSpeechRate(0.97f)
  val id="shalu_export_${UUID.randomUUID()}"
  return suspendCancellableCoroutine{continuation->
   continuation.invokeOnCancellation{runCatching{localEngine.stop()}}
   localEngine.setOnUtteranceProgressListener(object:UtteranceProgressListener(){
    override fun onStart(utteranceId:String)=Unit
    override fun onDone(utteranceId:String){if(utteranceId==id&&continuation.isActive)continuation.resume(true)}
    override fun onError(utteranceId:String){if(utteranceId==id&&continuation.isActive)continuation.resume(false)}
    override fun onError(utteranceId:String,errorCode:Int){if(utteranceId==id&&continuation.isActive)continuation.resume(false)}
    override fun onStop(utteranceId:String,interrupted:Boolean){if(utteranceId==id&&continuation.isActive)continuation.resume(false)}
   })
   val result=localEngine.synthesizeToFile(text.trim(),Bundle(),destination,id)
   if(result!=TextToSpeech.SUCCESS&&continuation.isActive)continuation.resume(false)
  }
 }
 fun release(){engine?.stop();engine?.shutdown();engine=null;ready=false}
}
