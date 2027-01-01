package com.shalu.assistant.services
import android.telecom.Call
import android.telecom.CallScreeningService
import android.speech.tts.TextToSpeech
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.net.Uri
import androidx.core.content.ContextCompat
import com.shalu.assistant.modules.ShaluModulePrefs
import java.util.Locale
class ShaluCallScreeningService:CallScreeningService(){
 private var tts:TextToSpeech?=null
 override fun onCreate(){super.onCreate();tts=TextToSpeech(this){s->if(s==TextToSpeech.SUCCESS)tts?.language=Locale.getDefault()}}
 override fun onScreenCall(details:Call.Details){
  val number=details.handle?.schemeSpecificPart.orEmpty()
  if(ShaluModulePrefs.enabled(this,"call_management")){val caller=resolveCaller(this,number);val template=ShaluModulePrefs.string(this,"call_alert_template","Incoming call from {caller}. You can answer or reject using your phone controls.");tts?.speak(template.replace("{caller}",caller),TextToSpeech.QUEUE_ADD,null,"shalu_incoming_call")}
  respondToCall(details,CallResponse.Builder().setDisallowCall(false).setRejectCall(false).setSkipCallLog(false).setSkipNotification(false).build())
 }
 override fun onDestroy(){tts?.stop();tts?.shutdown();tts=null;super.onDestroy()}
 private fun resolveCaller(c:Context,n:String):String{
  if(n.isBlank())return "an unknown number"
  if(ContextCompat.checkSelfPermission(c,android.Manifest.permission.READ_CONTACTS)!=PackageManager.PERMISSION_GRANTED)return n
  return try{val u=Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI,Uri.encode(n));c.contentResolver.query(u,arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),null,null,null)?.use{if(it.moveToFirst())it.getString(0)?.takeIf{v->v.isNotBlank()}?:n else n}?:n}catch(_:Exception){n}
 }
}