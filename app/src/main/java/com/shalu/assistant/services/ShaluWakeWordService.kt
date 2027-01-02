package com.shalu.assistant.services
import android.app.*
import android.content.Intent
import android.os.*
import android.speech.*
import androidx.core.app.NotificationCompat
import com.shalu.assistant.MainActivity
import com.shalu.assistant.R
import java.util.Locale
import android.content.pm.PackageManager

class ShaluWakeWordService:Service(),RecognitionListener{
 private var recognizer:SpeechRecognizer?=null
 private val handler=Handler(Looper.getMainLooper())
 private var stopped=false
 private var retryPending=false
 private var consecutiveNoMatch=0
 private val retryRunnable=Runnable{retryPending=false;recreateAndListen()}
 private val prefs by lazy{getSharedPreferences("shalu_wake_status",MODE_PRIVATE)}
 private fun status(value:String){prefs.edit().putString("status",value).apply()}
 override fun onCreate(){
  super.onCreate()
  if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL,"SHALU wake word",NotificationManager.IMPORTANCE_LOW))
  val n=NotificationCompat.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_shalu_launcher).setContentTitle("SHALU wake-word active").setContentText("Listening for Hey Shalu where Android permits.").setOngoing(true).build()
  if(Build.VERSION.SDK_INT>=29)startForeground(ID,n,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) else startForeground(ID,n)
  if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED||!SpeechRecognizer.isRecognitionAvailable(this)){status("Microphone permission or speech service unavailable");stopSelf();return}
  recreateAndListen()
 }
 private fun listen(){
  if(stopped)return
  val i=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply{
   putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
   putExtra(RecognizerIntent.EXTRA_LANGUAGE,Locale.getDefault().toLanguageTag())
   putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true)
   putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3)
   putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,2800L)
   putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,1800L)
  }
  status("Listening...")
  try{recognizer?.startListening(i)}catch(_:Exception){scheduleRetry("Restarting microphone...")}
 }
 private fun scheduleRetry(message:String?=null){
  if(stopped||retryPending)return
  if(message!=null)status(message)
  retryPending=true
  handler.postDelayed(retryRunnable,500)
 }
 private fun recreateAndListen(){
  if(stopped)return
  val old=recognizer;recognizer=null
  runCatching{old?.cancel()};runCatching{old?.destroy()}
  if(stopped)return
  try{recognizer=SpeechRecognizer.createSpeechRecognizer(this).also{it.setRecognitionListener(this)};listen()}
  catch(_:Exception){scheduleRetry("Restarting microphone...")}
 }
 private fun check(b:Bundle?,final:Boolean){
  val phrases=b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
  val heard=phrases.firstOrNull().orEmpty()
  if(heard.isNotBlank())status("Heard: "+heard)
  val wake=phrases.any{phrase->val n=phrase.lowercase().replace(Regex("[^a-z ]")," ").replace(Regex("\\s+")," ").trim();n.contains("hey shalu")||n.contains("hi shalu")||n.contains("hai shalu")||n=="shalu"||n.startsWith("shalu ")}
  if(wake){
   stopped=true
   startActivity(Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("shalu_wake_word",true))
   stopSelf()
  }else if(final){consecutiveNoMatch=0;scheduleRetry()}
 }
 override fun onResults(results:Bundle?)=check(results,true)
 override fun onPartialResults(partialResults:Bundle?)=check(partialResults,false)
 override fun onError(error:Int){
  if(stopped)return
  if(error==SpeechRecognizer.ERROR_NO_MATCH||error==SpeechRecognizer.ERROR_SPEECH_TIMEOUT){
   consecutiveNoMatch++
   if(consecutiveNoMatch>=5)status("Microphone is having trouble. Retrying...")
   scheduleRetry()
  }else{consecutiveNoMatch=0;status("Microphone restarting...");scheduleRetry()}
 }
 override fun onReadyForSpeech(params:Bundle?)=Unit
 override fun onBeginningOfSpeech()=Unit
 override fun onRmsChanged(rmsdB:Float)=Unit
 override fun onBufferReceived(buffer:ByteArray?)=Unit
 override fun onEndOfSpeech()=Unit
 override fun onEvent(eventType:Int,params:Bundle?)=Unit
 override fun onDestroy(){
  stopped=true;handler.removeCallbacksAndMessages(null)
  runCatching{recognizer?.cancel()};runCatching{recognizer?.destroy()};recognizer=null
  if(prefs.getString("status","")=="Listening...")status("Stopped")
  super.onDestroy()
 }
 override fun onBind(intent:Intent?):IBinder?=null
 companion object{const val CHANNEL="shalu_wake_word";const val ID=7312}
}