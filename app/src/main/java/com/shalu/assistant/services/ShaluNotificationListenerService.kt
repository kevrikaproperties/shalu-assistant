package com.shalu.assistant.services
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import com.shalu.assistant.modules.ShaluModulePrefs
import java.util.Locale
class ShaluNotificationListenerService:NotificationListenerService(){
 private var tts:TextToSpeech?=null
 override fun onCreate(){super.onCreate();tts=TextToSpeech(this){s->if(s==TextToSpeech.SUCCESS)tts?.language=Locale.getDefault()}}
 override fun onNotificationPosted(sbn:StatusBarNotification?){
  val n=sbn?:return
  if(n.packageName==packageName||n.isOngoing)return
  if(n.packageName in ShaluModulePrefs.blockedPackages(this))return
  if(n.packageName=="com.whatsapp"&&ShaluModulePrefs.enabled(this,"whatsapp_screening"))return
  val e=n.notification.extras
  val title=e.getCharSequence("android.title")?.toString().orEmpty()
  val body=e.getCharSequence("android.text")?.toString().orEmpty()
  val callApp=n.packageName in setOf("com.android.dialer","com.google.android.dialer","com.samsung.android.dialer")
  val callText=(title+" "+body).lowercase()
  val missedOrRejected=callApp && listOf("missed call","rejected","declined","தவறவிட்ட","அழைப்பை நிராகரித்த").any{callText.contains(it)}
  if(!ShaluModulePrefs.enabled(this,"notification_read_aloud") && !(missedOrRejected && ShaluModulePrefs.enabled(this,"call_management")))return
  if(title.isBlank()&&body.isBlank())return
  val app=try{packageManager.getApplicationLabel(packageManager.getApplicationInfo(n.packageName,0)).toString()}catch(_:Exception){"App"}
  tts?.speak(listOf(app,title,body).filter{it.isNotBlank()}.joinToString(". "),TextToSpeech.QUEUE_ADD,null,"shalu_notification")
 }
 override fun onDestroy(){tts?.stop();tts?.shutdown();tts=null;super.onDestroy()}
}