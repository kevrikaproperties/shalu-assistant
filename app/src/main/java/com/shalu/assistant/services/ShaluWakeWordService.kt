package com.shalu.assistant.services
import android.app.*
import android.content.Intent
import android.os.*
import android.speech.*
import androidx.core.app.NotificationCompat
import com.shalu.assistant.MainActivity
import com.shalu.assistant.R
import java.util.Locale
class ShaluWakeWordService:Service(),RecognitionListener{
 private var recognizer:SpeechRecognizer?=null
 private val handler=Handler(Looper.getMainLooper())
 private var stopped=false
 override fun onCreate(){
  super.onCreate()
  if(Build.VERSION.SDK_INT>=26)getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL,"SHALU wake word",NotificationManager.IMPORTANCE_LOW))
  val n=NotificationCompat.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_shalu_launcher).setContentTitle("SHALU wake-word active").setContentText("Listening for Hey Shalu where Android permits.").setOngoing(true).build()
  if(Build.VERSION.SDK_INT>=29)startForeground(ID,n,android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE) else startForeground(ID,n)
  if(checkSelfPermission(android.Manifest.permission.RECORD_AUDIO)!=android.content.pm.PackageManager.PERMISSION_GRANTED||!SpeechRecognizer.isRecognitionAvailable(this)){stopSelf();return}
  recognizer=SpeechRecognizer.createSpeechRecognizer(this).also{it.setRecognitionListener(this)}
  listen()
 }
 private fun listen(){
  if(stopped)return
  val i=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply{putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);putExtra(RecognizerIntent.EXTRA_LANGUAGE,Locale.getDefault().toLanguageTag());putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS,true);putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3)}
  try{recognizer?.startListening(i)}catch(_:Exception){retry()}
 }
 private fun retry(){if(!stopped)handler.postDelayed({listen()},1500)}
 private fun check(b:Bundle?){val phrases=b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
  if(phrases.any{it.contains("hey shalu",true)||it.contains("hi shalu",true)||it.contains("hai shalu",true)}){
   stopped=true
   startActivity(Intent(this,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("shalu_wake_word",true))
   stopSelf()
  }else retry()
 }
 override fun onResults(results:Bundle?)=check(results)
 override fun onPartialResults(partialResults:Bundle?)=check(partialResults)
 override fun onError(error:Int)=retry()
 override fun onReadyForSpeech(params:Bundle?)=Unit
 override fun onBeginningOfSpeech()=Unit
 override fun onRmsChanged(rmsdB:Float)=Unit
 override fun onBufferReceived(buffer:ByteArray?)=Unit
 override fun onEndOfSpeech()=Unit
 override fun onEvent(eventType:Int,params:Bundle?)=Unit
 override fun onDestroy(){stopped=true;handler.removeCallbacksAndMessages(null);recognizer?.destroy();recognizer=null;super.onDestroy()}
 override fun onBind(intent:Intent?):IBinder?=null
 companion object{const val CHANNEL="shalu_wake_word";const val ID=7312}
}