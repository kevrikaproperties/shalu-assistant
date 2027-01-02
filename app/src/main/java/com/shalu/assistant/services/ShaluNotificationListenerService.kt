package com.shalu.assistant.services
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.speech.tts.TextToSpeech
import com.shalu.assistant.modules.ShaluModulePrefs
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel

class ShaluNotificationListenerService: NotificationListenerService() {
 private var tts: TextToSpeech? = null
 private var ttsReady=false
 private val ioScope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
 private val pendingSpeech=java.util.concurrent.ConcurrentLinkedQueue<String>()
 override fun onCreate() {
  super.onCreate()
  tts = TextToSpeech(this) { s ->
   if (s == TextToSpeech.SUCCESS) {
    ttsReady=true
    tts?.language=Locale.getDefault()
    while(pendingSpeech.isNotEmpty()) pendingSpeech.poll()?.let { tts?.speak(it,TextToSpeech.QUEUE_ADD,null,"shalu_notification") }
   }
  }
 }
 private fun saveBooking(title: String, body: String, pkg: String) {
  val text = (title + " " + body).replace(Regex("\\s+"), " ").trim()
  val low = text.lowercase()
  val relevant = listOf("booking", "booked", "ticket", "pnr", "order", "reservation", "புக்கிங்", "டிக்கெட்").any { low.contains(it) }
  if (!relevant) return
  val id = Regex("(?i)\\b(?:PNR|booking\\s*(?:id|no|number)?|order\\s*(?:id|no|number)?)\\s*[:#-]?\\s*([A-Z0-9-]{5,})").find(text)?.groupValues?.getOrNull(1)
   ?: Regex("\\b[A-Z0-9]{6,12}\\b").find(text)?.value
  val time = Regex("(?i)\\b(?:\\d{1,2}:\\d{2}\\s*(?:am|pm)?|\\d{1,2}[-/]\\d{1,2}[-/]\\d{2,4})\\b").find(text)?.value.orEmpty()
  val kind = when { low.contains("train") || low.contains("irctc") -> "Train"; low.contains("bus") || low.contains("redbus") -> "Bus"; low.contains("flight") || low.contains("airline") -> "Flight"; low.contains("movie") || low.contains("bookmyshow") -> "Movie"; low.contains("swiggy") || low.contains("zomato") -> "Food"; else -> "Booking" }
  val line = listOf(kind, id?.let { "ID $it" }, time.takeIf { it.isNotBlank() }, text.take(110)).filterNotNull().joinToString(" • ")
  runCatching {
   val master = MasterKey.Builder(this).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
   val pref = EncryptedSharedPreferences.create(this, "shalu_booking_secure", master,
    EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV, EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
   val old = pref.getString("my_bookings", "").orEmpty()
   if (!old.contains(line)) pref.edit().putString("my_bookings", (line + "\n" + old).take(5000)).apply()
  }
 }
 override fun onNotificationPosted(sbn: StatusBarNotification?) {
  val n = sbn ?: return
  if (n.packageName == packageName || n.isOngoing) return
  if (n.packageName in ShaluModulePrefs.blockedPackages(this)) return
  val pkg = n.packageName
  val isWhatsApp = pkg == "com.whatsapp" || pkg == "com.whatsapp.w4b"
  val isInstagram = pkg == "com.instagram.android"
  val isSms = pkg in setOf("com.google.android.apps.messaging", "com.android.mms", "com.samsung.android.messaging")
  if (isWhatsApp && !ShaluModulePrefs.enabled(this, "message_whatsapp", true)) return
  if (isInstagram && !ShaluModulePrefs.enabled(this, "message_instagram", true)) return
  if (isSms && !ShaluModulePrefs.enabled(this, "message_sms", true)) return
  val e = n.notification.extras
  val title = e.getCharSequence("android.title")?.toString().orEmpty()
  val body = e.getCharSequence("android.text")?.toString().orEmpty()
  if (ShaluModulePrefs.enabled(this, "floating_bubble") && android.provider.Settings.canDrawOverlays(this)) {
   val kind = when {
    pkg in setOf("com.android.dialer", "com.google.android.dialer", "com.samsung.android.dialer") -> "call"
    listOf("booking", "booked", "reservation", "ticket", "reminder", "appointment").any { (title + " " + body).contains(it, true) } -> "work"
    isWhatsApp || isInstagram || isSms -> "message"
    else -> "general"
   }
   runCatching { androidx.core.content.ContextCompat.startForegroundService(this, Intent(this, ShaluFloatingBubbleService::class.java).putExtra("kind", kind).putExtra("message", listOf(title, body).filter { it.isNotBlank() }.joinToString(". "))) }
  }
  val title = e.getCharSequence("android.title")?.toString().orEmpty()
  val body = e.getCharSequence("android.text")?.toString().orEmpty()
  ioScope.launch { saveBooking(title, body, n.packageName) }
  val callApp = n.packageName in setOf("com.android.dialer", "com.google.android.dialer", "com.samsung.android.dialer")
  val callText = (title + " " + body).lowercase()
  val missed = callApp && listOf("missed call", "rejected", "declined", "தவறவிட்ட", "அழைப்பை நிராகரித்த").any { callText.contains(it) }
  if (!ShaluModulePrefs.enabled(this, "notification_read_aloud") && !(missed && ShaluModulePrefs.enabled(this, "call_management"))) return
  if (title.isBlank() && body.isBlank()) return
  val app = try { packageManager.getApplicationLabel(packageManager.getApplicationInfo(n.packageName, 0)).toString() } catch (_: Exception) { "App" }
  val speech=listOf(app,title,body).filter { it.isNotBlank() }.joinToString(". ")
  if(ttsReady) tts?.speak(speech,TextToSpeech.QUEUE_ADD,null,"shalu_notification") else pendingSpeech.offer(speech)
 }
 override fun onDestroy() { ioScope.cancel(); tts?.stop(); tts?.shutdown(); tts = null; super.onDestroy() }
}