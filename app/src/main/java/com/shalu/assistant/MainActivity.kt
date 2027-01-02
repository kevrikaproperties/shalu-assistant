package com.shalu.assistant
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.animation.core.animateFloatAsState
import com.shalu.assistant.modules.ShaluModulePrefs
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Lifecycle
import androidx.core.app.NotificationManagerCompat
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.core.content.ContextCompat
import android.net.Uri
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.net.ConnectivityManager
import android.net.Network
import android.app.role.RoleManager
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shalu.assistant.auth.AuthViewModel
import com.shalu.assistant.core.BiometricGate
import com.shalu.assistant.core.ShaluCore
import com.shalu.assistant.data.ReminderEntity
import com.shalu.assistant.data.ReminderRepository
import com.shalu.assistant.data.UserRepository
import com.shalu.assistant.modules.MessageLanguageHelper
import com.shalu.assistant.modules.ServiceAccess
import com.shalu.assistant.modules.NeuralVoiceController
import com.shalu.assistant.modules.VoiceDialer
import com.shalu.assistant.reminders.ReminderScheduler
import com.shalu.assistant.ui.B1Appearance
import com.shalu.assistant.ui.theme.ShaluTheme
import com.shalu.assistant.ui.auth.LoginScreen
import com.shalu.assistant.ui.auth.OtpScreen
import com.shalu.assistant.ui.ChatPanel
import com.shalu.assistant.ui.B2FoodDietCoachCard
import com.shalu.assistant.ui.ShaluWorkspaceTabs
import com.shalu.assistant.ui.MasterControlDashboard
import com.shalu.assistant.ui.BookingAssistantSection
import com.shalu.assistant.ui.ShaluBookingAssistantCard
import com.shalu.assistant.ui.BankLoanDirectory
import com.shalu.assistant.ui.CompanionCallEntry
import com.shalu.assistant.ui.FriendsFunMode
import com.shalu.assistant.ui.NeuralVoiceSettingsCard
import com.shalu.assistant.ui.EnglishMessageTranslator
import com.shalu.assistant.modules.SpeechInputController
import com.shalu.assistant.data.ChatRepository
import androidx.lifecycle.lifecycleScope
import android.widget.Toast
import android.speech.tts.TextToSpeech
import android.media.AudioManager
import android.hardware.camera2.CameraManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.Firebase
import com.google.firebase.appcheck.appCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

class MainActivity : AppCompatActivity() {
    private val authVm: AuthViewModel by viewModels { AuthViewModel.factory(this) }
    private var voice: NeuralVoiceController? = null
    private var wakeSpeech: SpeechInputController? = null
    private var wakeTts: TextToSpeech? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        B1Appearance.load(this)
        if (BuildConfig.DEBUG) {
            Firebase.appCheck.installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
        }
        voice = NeuralVoiceController(this)
        setContent {
            ShaluTheme {
                val state by authVm.state.collectAsState()
                when {
                    state.authenticated -> PersonalHome(
                        voice = voice,
                        onSignOut = { authVm.signOut() }
                    )
                    state.phoneCodeSent -> OtpScreen(authVm)
                    else -> LoginScreen(viewModel = authVm)
                }
            }
        }
        if (intent?.getBooleanExtra("shalu_wake_word", false) == true) startWakeSpeech()
    }

    private fun startWakeSpeech() {
        wakeSpeech?.release()
        wakeSpeech = null
        wakeTts?.shutdown()
        wakeTts = TextToSpeech(this) { status ->
            if (status != TextToSpeech.SUCCESS || isFinishing || isDestroyed) {
                restartWakeWordListening()
                return@TextToSpeech
            }
            val engine = wakeTts ?: return@TextToSpeech
            engine.language = java.util.Locale("ta", "IN")
            engine.setPitch(1.12f)
            engine.setSpeechRate(0.97f)
            engine.setOnUtteranceProgressListener(object : android.speech.tts.UtteranceProgressListener() {
                override fun onStart(utteranceId: String) = Unit
                override fun onError(utteranceId: String) {
                    if (utteranceId == "shalu_ack") restartWakeWordListening()
                }
                override fun onDone(utteranceId: String) {
                    if (utteranceId == "shalu_ack" && !isFinishing && !isDestroyed) runOnUiThread { startCommandRecognition() }
                }
            })
            engine.speak("Sollunga Nish", TextToSpeech.QUEUE_FLUSH, null, "shalu_ack")
        }
    }

    private fun startCommandRecognition() {
        wakeSpeech?.release()
        wakeSpeech = SpeechInputController(this)
        var actionHandledFromPartial = false
        wakeSpeech?.start(java.util.Locale("ta", "IN").toLanguageTag(),
            onResult = { spoken ->
                if (!actionHandledFromPartial) {
                    val command = spoken.trim()
                    val handled = handlePageOneCommand(command)
                    if (!handled && !VoiceDialer.handle(this@MainActivity, command)) {
                        val uid = FirebaseAuth.getInstance().currentUser?.uid
                        if (uid != null) lifecycleScope.launch(Dispatchers.IO) {
                            runCatching { ChatRepository(this@MainActivity).send(uid, command) }
                                .onFailure { e -> runOnUiThread { Toast.makeText(this@MainActivity, e.localizedMessage ?: "Chat failed", Toast.LENGTH_LONG).show() } }
                        }
                    }
                }
                restartWakeWordListening()
            },
            onFailure = { message ->
                if (!actionHandledFromPartial) Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
                restartWakeWordListening()
            },
            onListening = { },
            onPartialResult = { partial ->
                if (!actionHandledFromPartial) {
                    val command = partial.trim()
                    val handled = handlePageOneCommand(command) || VoiceDialer.handle(this@MainActivity, command)
                    if (handled) {
                        actionHandledFromPartial = true
                        wakeSpeech?.stop()
                        restartWakeWordListening()
                    }
                }
            }
        )
    }

    private fun restartWakeWordListening() {
        if (isFinishing || isDestroyed) return
        wakeSpeech?.release()
        wakeSpeech = null
        window.decorView.postDelayed({
            if (!isFinishing && !isDestroyed &&
                ContextCompat.checkSelfPermission(this, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                runCatching {
                    ContextCompat.startForegroundService(this, Intent(this, com.shalu.assistant.services.ShaluWakeWordService::class.java))
                }.onFailure { Toast.makeText(this, "Wake-word restart failed: " + it.localizedMessage, Toast.LENGTH_LONG).show() }
            }
        }, 800)
    }

    private fun handlePageOneCommand(command: String): Boolean {
        val s = command.lowercase()
        when {
            listOf("lock phone", "lock screen", "phone lock", "போன் லாக்").any { s.contains(it) } -> {
                val ok = com.shalu.assistant.services.ShaluAccessibilityService.lockScreen()
                Toast.makeText(this, if (ok) "Phone locked" else "Enable SHALU Accessibility to lock phone", Toast.LENGTH_LONG).show()
                if (!ok) startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                return true
            }
            listOf("wake screen", "screen wake").any { s.contains(it) } -> {
                window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                window.decorView.keepScreenOn = true
                Toast.makeText(this, "Screen kept awake while SHALU is open", Toast.LENGTH_SHORT).show()
                return true
            }
            s.contains("volume up") || s.contains("increase volume") -> {
                (getSystemService(AUDIO_SERVICE) as AudioManager).adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_RAISE, AudioManager.FLAG_SHOW_UI); return true
            }
            s.contains("volume down") || s.contains("decrease volume") -> {
                (getSystemService(AUDIO_SERVICE) as AudioManager).adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_LOWER, AudioManager.FLAG_SHOW_UI); return true
            }
            s.contains("flashlight") || s.contains("torch") || s.contains("டார்ச்") -> {
                runCatching {
                    val cm = getSystemService(CAMERA_SERVICE) as CameraManager
                    val id = cm.cameraIdList.first { cm.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
                    val on = !ShaluModulePrefs.enabled(this, "flashlight_on")
                    cm.setTorchMode(id, on); ShaluModulePrefs.setEnabled(this, "flashlight_on", on)
                }.onFailure { e -> Toast.makeText(this, "Flashlight unavailable: " + e.localizedMessage, Toast.LENGTH_LONG).show() }
                return true
            }
            s.startsWith("open ") || s.startsWith("launch ") -> {
                val label = command.substringAfter(' ').trim()
                val pm = packageManager
                val app = pm.getInstalledApplications(0).firstOrNull { pm.getApplicationLabel(it).toString().equals(label, true) || pm.getApplicationLabel(it).toString().contains(label, true) }
                val launch = app?.let { pm.getLaunchIntentForPackage(it.packageName) }
                if (launch != null) startActivity(launch) else Toast.makeText(this, "App not found: " + label, Toast.LENGTH_SHORT).show()
                return true
            }
            s.contains("book") || s.contains("booking") || s.contains("புக்கிங்") -> {
                val target = when {
                    s.contains("train") -> "https://www.irctc.co.in/nget/train-search"
                    s.contains("flight") -> "https://www.makemytrip.com/flights/"
                    s.contains("movie") -> "https://in.bookmyshow.com/explore/movies"
                    s.contains("food") || s.contains("restaurant") -> "https://www.swiggy.com/"
                    s.contains("hotel") -> "https://www.makemytrip.com/hotels/"
                    else -> "https://www.redbus.in/"
                }
                val feedback = "Opening the booking service."
                Toast.makeText(this, feedback, Toast.LENGTH_SHORT).show()
                wakeTts?.speak(feedback, TextToSpeech.QUEUE_ADD, null, "shalu_booking_feedback")
                runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target))) }
                    .onFailure { Toast.makeText(this, "Could not open booking service: " + it.localizedMessage, Toast.LENGTH_LONG).show() }
                return true
            }
            s.startsWith("message ") || s.startsWith("send message ") -> {
                val body = command.substringAfter("message ", command.substringAfter("send message ", ""))
                startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).putExtra("sms_body", body))
                return true
            }
        }
        return false
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra("shalu_wake_word", false)) startWakeSpeech()
    }

    override fun onDestroy() {
        voice?.release()
        voice = null
        wakeSpeech?.release()
        wakeSpeech = null
        wakeTts?.shutdown()
        wakeTts = null
        super.onDestroy()
    }
}

@Composable
private fun PersonalHome(voice: NeuralVoiceController?, onSignOut: () -> Unit) {
    ShaluWorkspaceTabs {
        PersonalHomeContent(voice = voice, onSignOut = onSignOut)
    }
}

@Composable
private fun PersonalHomeContent(voice: NeuralVoiceController?, onSignOut: () -> Unit) {
    val context = LocalContext.current
    var permissionsOpen by remember { mutableStateOf(false) }
    val lifecycleOwner = LocalLifecycleOwner.current
    var refresh by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) refresh++ }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val homePhoto = remember {
        context.resources.getIdentifier("shalu_home_realistic", "drawable", context.packageName)
            .takeIf { it != 0 } ?: R.drawable.shalu_avatar_main
    }
    val cutePhoto = remember {
        context.resources.getIdentifier("shalu_cute_smart", "drawable", context.packageName)
            .takeIf { it != 0 } ?: homePhoto
    }
    val mesh = Brush.linearGradient(listOf(Color(0xFFFFF0F5), Color(0xFFFCE4EC), Color(0xFFF3E5F5), Color(0xFFFFF0F5)))
    if (permissionsOpen) {
        ShaluPermissionsHub(refresh) { permissionsOpen = false }
        return
    }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(mesh),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("Today, Nish 💜", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold, color = Color(0xFF81465F))
                    Text("Your little corner with Shalu", color = Color(0xFF8E6C7D))
                }
                ShaluEmojiPill("🚪", "Sign out", false, onSignOut)
            }
        }
        item {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.fillMaxWidth().height(244.dp).background(
                    Brush.linearGradient(listOf(Color(0xFFFF91B5), Color(0xFFE7B9F0), Color(0xFFFFD5E2))),
                    RoundedCornerShape(32.dp)
                ).padding(5.dp)) {
                    Image(
                        painter = painterResource(homePhoto),
                        contentDescription = "SHALU realistic home portrait",
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(28.dp))
                    )
                    Row(
                        Modifier.align(Alignment.BottomStart).padding(12.dp)
                            .background(Color.White.copy(alpha = .82f), RoundedCornerShape(50))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(9.dp).background(Color(0xFF36B879), CircleShape))
                        Spacer(Modifier.width(7.dp))
                        Text("Ready for you", color = Color(0xFF4B6657), fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Hi Nish nan than un shalu💜, unakaka nan iruken 🙋",
                    modifier = Modifier.fillMaxWidth().background(Color.White.copy(alpha = .82f), RoundedCornerShape(50)).padding(horizontal = 16.dp, vertical = 13.dp),
                    color = Color(0xFF854B69), fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center
                )
            }
        }
        item {
            ShaluGlassCard(compact = true) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("📞 Call Control & Smart Answer", fontWeight = FontWeight.Bold, color = Color(0xFF75445D), modifier = Modifier.weight(1f))
                    ShaluStatusPill(if (ShaluModulePrefs.enabled(context, "call_management") || ShaluModulePrefs.enabled(context, "call_announcement") || ShaluModulePrefs.enabled(context, "unavailable_auto_attend") || ShaluModulePrefs.enabled(context, "caller_summary")) "🟢 Active" else "⚪ Off")
                }
                ShaluEmojiPill("⚙️", "Process Settings", false) { permissionsOpen = true }
                var attend by remember { mutableStateOf(ShaluModulePrefs.enabled(context, "call_management")) }
                var announce by remember { mutableStateOf(ShaluModulePrefs.enabled(context, "call_announcement")) }
                var auto by remember { mutableStateOf(ShaluModulePrefs.enabled(context, "unavailable_auto_attend")) }
                var caller by remember { mutableStateOf(ShaluModulePrefs.enabled(context, "caller_summary")) }
                ShaluToggle("📞 Attend / Reject Calls", attend) { attend = it; ShaluModulePrefs.setEnabled(context, "call_management", it) }
                ShaluToggle("🗣️ Voice Ring Announcement", announce) { announce = it; ShaluModulePrefs.setEnabled(context, "call_announcement", it) }
                ShaluToggle("🤖 Unavailable Auto-Attend", auto) { auto = it; ShaluModulePrefs.setEnabled(context, "unavailable_auto_attend", it) }
                ShaluToggle("📝 Caller Name & Summary", caller) { caller = it; ShaluModulePrefs.setEnabled(context, "caller_summary", it) }
                Text("Android controls call-screening role and call-answer permissions. These switches save preferences; they do not grant those roles.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF8A6D7B))
            }
        }
        item {
            ShaluGlassCard {
                var bubbleEnabled by remember { mutableStateOf(ShaluModulePrefs.enabled(context, "floating_bubble")) }
                Text("💗 Floating SHALU Bubble", fontWeight = FontWeight.ExtraBold, color = Color(0xFF75445D))
                ShaluToggle("Show SHALU over other apps", bubbleEnabled) { enabled ->
                    bubbleEnabled = enabled
                    ShaluModulePrefs.setEnabled(context, "floating_bubble", enabled)
                    if (enabled && !Settings.canDrawOverlays(context)) context.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + context.packageName)))
                    else {
                        val service = Intent(context, com.shalu.assistant.services.ShaluFloatingBubbleService::class.java)
                        if (enabled) ContextCompat.startForegroundService(context, service) else context.stopService(service)
                    }
                }
                Text("Tap SHALU for Read Message, Reply, Ask Shalu or Open App.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF8A6D7B))
            }
        }
        item {
            ShaluGlassCard {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("💬 Message Control & Smart Reply", fontWeight = FontWeight.ExtraBold, color = Color(0xFF75445D), modifier = Modifier.weight(1f))
                    ShaluStatusPill(if (NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)) "🟢 Active" else "⚪ Off")
                }
                ShaluEmojiPill("⚙️", "Process Settings", false) { permissionsOpen = true }
                var read by remember { mutableStateOf(ShaluModulePrefs.enabled(context, "notification_read_aloud")) }
                var reply by remember { mutableStateOf(ShaluModulePrefs.enabled(context, "smart_auto_reply")) }
                var direct by remember { mutableStateOf(ShaluModulePrefs.enabled(context, "direct_reply")) }
                ShaluToggle("🔊 Notification Read Aloud", read) { read = it; ShaluModulePrefs.setEnabled(context, "notification_read_aloud", it) }
                ShaluToggle("💌 Smart Auto-Reply", reply) { reply = it; ShaluModulePrefs.setEnabled(context, "smart_auto_reply", it) }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ShaluEmojiPill("🤔", "Ask Before Sending", !direct) { direct = false; ShaluModulePrefs.setEnabled(context, "direct_reply", false) }
                    ShaluEmojiPill("⚡", "Direct Reply", direct) { direct = true; ShaluModulePrefs.setEnabled(context, "direct_reply", true) }
                }
                var whatsapp by remember { mutableStateOf(ShaluModulePrefs.enabled(context, "message_whatsapp", true)) }
                var instagram by remember { mutableStateOf(ShaluModulePrefs.enabled(context, "message_instagram", true)) }
                var sms by remember { mutableStateOf(ShaluModulePrefs.enabled(context, "message_sms", true)) }
                Text("App handling", fontWeight = FontWeight.SemiBold, color = Color(0xFF75445D))
                ShaluToggle("🟢 WhatsApp messages", whatsapp) { whatsapp = it; ShaluModulePrefs.setEnabled(context, "message_whatsapp", it) }
                ShaluToggle("📸 Instagram messages", instagram) { instagram = it; ShaluModulePrefs.setEnabled(context, "message_instagram", it) }
                ShaluToggle("✉️ SMS messages", sms) { sms = it; ShaluModulePrefs.setEnabled(context, "message_sms", it) }
                Text("Message reading uses Android Notification Access. App toggles filter supported notifications; sending replies depends on each app exposing a supported RemoteInput action.", style = MaterialTheme.typography.bodySmall, color = Color(0xFF8A6D7B))
            }
        }
        item { ShaluGlassCard { ShaluBookingAssistantCard() } }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End, verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(54.dp).background(Brush.linearGradient(listOf(Color(0xFFFF8FB2), Color(0xFFCE9DEB))), CircleShape).padding(3.dp).background(Color.White, CircleShape).padding(2.dp)) {
                    Image(painter = painterResource(cutePhoto), contentDescription = "SHALU cute smart portrait", contentScale = ContentScale.Crop, alignment = Alignment.TopCenter, modifier = Modifier.fillMaxSize().clip(CircleShape))
                }
                Spacer(Modifier.width(8.dp))
                Text("Your cute smart Shalu ✨", color = Color(0xFF854B69), fontWeight = FontWeight.SemiBold)
            }
        }
        item {
            Text("SHALU v" + BuildConfig.VERSION_NAME, modifier = Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 8.dp), textAlign = TextAlign.Center, color = Color(0xFF9B7890), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable private fun ShaluGlassCard(compact: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White.copy(alpha = .78f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Brush.linearGradient(listOf(Color(0xFFFFB8D0), Color.White, Color(0xFFEAD7F5))))
    ) { Column(Modifier.fillMaxWidth().padding(if (compact) 12.dp else 18.dp), verticalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 11.dp), content = content) }
}
@Composable private fun ShaluStatusPill(label: String) {
    Text(label, modifier = Modifier.background(Color.White.copy(alpha=.75f), RoundedCornerShape(50)).padding(horizontal=11.dp, vertical=7.dp), color=Color(0xFF63866D), fontWeight=FontWeight.SemiBold)
}
@Composable private fun ShaluEmojiPill(emoji: String, label: String, active: Boolean, onClick: () -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (pressed) .96f else 1f, label = "shaluPillScale")
    Surface(
        modifier = Modifier.graphicsLayer { scaleX=scale; scaleY=scale }.clickable { pressed=true; onClick(); pressed=false },
        shape = RoundedCornerShape(50),
        color = Color.Transparent,
        contentColor = Color(0xFF75445D),
        shadowElevation = if (active) 8.dp else 3.dp,
        tonalElevation = 0.dp
    ) {
        Box(Modifier.background(if (active) Brush.linearGradient(listOf(Color(0xFFFF8FB5), Color(0xFFD9A4F2))) else Brush.linearGradient(listOf(Color(0xFFFFFEFF), Color(0xFFF5EAF7))), RoundedCornerShape(50)).padding(horizontal=13.dp, vertical=8.dp)) {
            Text("$emoji $label", color=if (active) Color.White else Color(0xFF75445D), fontWeight=FontWeight.Bold)
        }
    }
}
@Composable private fun ShaluToggle(label: String, checked: Boolean, onChecked: (Boolean) -> Unit) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if(pressed) .97f else 1f, label="shaluToggleScale")
    Row(Modifier.fillMaxWidth().graphicsLayer { scaleX=scale; scaleY=scale }.clickable { pressed=true; onChecked(!checked); pressed=false }.background(if(checked) Brush.linearGradient(listOf(Color(0xFFFFA5C3), Color(0xFFD7A6F0))) else Brush.linearGradient(listOf(Color(0xFFFFFEFF), Color(0xFFF2EAF5))), RoundedCornerShape(22.dp)).padding(horizontal=12.dp, vertical=7.dp), verticalAlignment=Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color=if (checked) Color(0xFF63364F) else Color(0xFF714B5F), fontWeight=FontWeight.SemiBold)
        Text(if (checked) "ON" else "OFF", modifier=Modifier.padding(end=8.dp), color=if (checked) Color(0xFF75445D) else Color(0xFF927E8B), style=MaterialTheme.typography.labelSmall, fontWeight=FontWeight.ExtraBold)
        Box(Modifier.width(38.dp).height(22.dp).background(if (checked) Color(0xFF8D4E9D) else Color(0xFFD7C9D5), RoundedCornerShape(50)).padding(3.dp), contentAlignment=if (checked) Alignment.CenterEnd else Alignment.CenterStart) {
            Box(Modifier.size(16.dp).background(Color.White, CircleShape))
        }
    }
}
@Composable private fun ShaluPermissionsHub(refresh: Int, onBack: () -> Unit) {
    val c = LocalContext.current
    val admin = android.app.admin.DevicePolicyManager::class.java.let { c.getSystemService(it) }
    val adminComponent = android.content.ComponentName(c, com.shalu.assistant.services.ShaluDeviceAdminReceiver::class.java)
    val adminEnabled = admin.isAdminActive(adminComponent)
    val accessibility = com.shalu.assistant.services.ShaluAccessibilityService.isEnabled()
    val notification = NotificationManagerCompat.getEnabledListenerPackages(c).contains(c.packageName)
    val wake = ShaluModulePrefs.enabled(c, "wake_word")
    var permissionRefresh by remember { mutableIntStateOf(refresh) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { permissionRefresh++ }
    val rows = listOf(
        "🎙️ Microphone" to android.Manifest.permission.RECORD_AUDIO,
        "📞 Phone" to android.Manifest.permission.READ_PHONE_STATE,
        "👥 Contacts" to android.Manifest.permission.READ_CONTACTS
    )
    var testTtsReady by remember { mutableStateOf(false) }
    val testTts = remember(c) { TextToSpeech(c) { status -> testTtsReady = status == TextToSpeech.SUCCESS } }
    DisposableEffect(testTts) { onDispose { testTts.stop(); testTts.shutdown() } }
    Column(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0xFFFFF0F5),Color(0xFFFCE4EC),Color(0xFFF3E5F5)))).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement=Arrangement.spacedBy(12.dp)) {
        ShaluEmojiPill("⬅️", "Back to Today", false, onBack)
        Text("Permissions Hub", style=MaterialTheme.typography.headlineMedium, color=Color(0xFF81465F), fontWeight=FontWeight.Bold)
        ShaluGlassCard {
            Text("🔊 Voice check", color=Color(0xFF75445D),fontWeight=FontWeight.SemiBold)
            ShaluEmojiPill("🔊","Test Voice",false) {
                if (testTtsReady) {
                    val audio = c.getSystemService(android.content.Context.AUDIO_SERVICE) as AudioManager
                    audio.setStreamVolume(AudioManager.STREAM_MUSIC, audio.getStreamVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1), 0)
                    testTts.language = java.util.Locale("ta","IN")
                    testTts.setAudioAttributes(android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA).setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build())
                    testTts.speak("Hi Nish, naan un Shalu pesuren!",TextToSpeech.QUEUE_FLUSH,null,"shalu_test_voice")
                } else Toast.makeText(c,"Voice engine is still starting. Tap again in a moment.",Toast.LENGTH_SHORT).show()
            }
            ShaluStatusPill(if(testTtsReady)"🟢 Voice ready" else "🟡 Starting voice")
        }
        ShaluGlassCard {
            var micStatus by remember { mutableStateOf(c.getSharedPreferences("shalu_wake_status",0).getString("status","Not listening").orEmpty()) }
            LaunchedEffect(wake) {
                while (wake) {
                    micStatus = c.getSharedPreferences("shalu_wake_status",0).getString("status","Starting microphone...").orEmpty()
                    kotlinx.coroutines.delay(700)
                }
            }
            Text("Hey Shalu Wake Word", color=Color(0xFF75445D),fontWeight=FontWeight.SemiBold)
            ShaluStatusPill(if(wake) "🟢 $micStatus" else "⚪ Off")
            ShaluEmojiPill("🎧", if(wake) "Turn Wake Word Off" else "Enable Wake Word", wake) {
                val micOk=ContextCompat.checkSelfPermission(c,android.Manifest.permission.RECORD_AUDIO)==android.content.pm.PackageManager.PERMISSION_GRANTED
                if(!micOk) permissionLauncher.launch(arrayOf(android.Manifest.permission.RECORD_AUDIO))
                else {
                    val enable=!ShaluModulePrefs.enabled(c,"wake_word")
                    ShaluModulePrefs.setEnabled(c,"wake_word",enable)
                    val service=Intent(c,com.shalu.assistant.services.ShaluWakeWordService::class.java)
                    if(enable) ContextCompat.startForegroundService(c,service) else c.stopService(service)
                }
            }
            Text("Android/OEM background microphone limits may interrupt continuous listening.",style=MaterialTheme.typography.bodySmall,color=Color(0xFF8A6D7B))
        }
        ShaluGlassCard {
            Text("Accessibility",color=Color(0xFF75445D),fontWeight=FontWeight.SemiBold)
            ShaluStatusPill(if(accessibility) "🟢 Enabled" else "⚪ Off")
            ShaluEmojiPill("♿","Enable Accessibility",accessibility){c.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))}
        }
        ShaluGlassCard {
            Text("Device Admin (Lock)",color=Color(0xFF75445D),fontWeight=FontWeight.SemiBold)
            ShaluStatusPill(if(adminEnabled) "🟢 Active" else "⚪ Not enabled")
            ShaluEmojiPill("🛡️","Enable Device Admin",adminEnabled){
                val intent=Intent(android.app.admin.DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).putExtra(android.app.admin.DevicePolicyManager.EXTRA_DEVICE_ADMIN,adminComponent).putExtra(android.app.admin.DevicePolicyManager.EXTRA_ADD_EXPLANATION,"Allow SHALU to lock the phone when you explicitly request it.")
                c.startActivity(intent)
            }
            ShaluEmojiPill("🔒","Lock Phone",false){if(adminEnabled)admin.lockNow() else if(!com.shalu.assistant.services.ShaluAccessibilityService.lockScreen())c.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))}
        }
        ShaluGlassCard {
            var bubbleEnabled by remember { mutableStateOf(ShaluModulePrefs.enabled(c, "floating_bubble")) }
            Text("💗 Floating SHALU Bubble", color=Color(0xFF75445D), fontWeight=FontWeight.SemiBold)
            ShaluStatusPill(if (Settings.canDrawOverlays(c)) "🟢 Overlay permission ready" else "⚪ Permission needed")
            ShaluToggle("Show SHALU over other apps", bubbleEnabled) { enabled ->
                bubbleEnabled = enabled
                ShaluModulePrefs.setEnabled(c, "floating_bubble", enabled)
                if (enabled && !Settings.canDrawOverlays(c)) c.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + c.packageName)))
                else {
                    val service = Intent(c, com.shalu.assistant.services.ShaluFloatingBubbleService::class.java)
                    if (enabled) ContextCompat.startForegroundService(c, service) else c.stopService(service)
                }
            }
        }
        ShaluGlassCard {
            Text("Notification Listener",color=Color(0xFF75445D),fontWeight=FontWeight.SemiBold)
            ShaluStatusPill(if(notification) "🟢 Active" else "⚪ Off")
            ShaluEmojiPill("💬","Enable Notification Access",notification){c.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))}
        }
        rows.forEach { (label,permission) ->
            val granted=ContextCompat.checkSelfPermission(c,permission)==android.content.pm.PackageManager.PERMISSION_GRANTED
            ShaluGlassCard {
                Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
                    Text(label,Modifier.weight(1f),color=Color(0xFF75445D),fontWeight=FontWeight.SemiBold)
                    ShaluStatusPill(if(granted)"🟢 Granted" else "⚪ Off")
                }
                if(!granted) ShaluEmojiPill("⚙️","Enable $label",false){
                    val activity = c as? android.app.Activity
                    if (activity != null && !activity.shouldShowRequestPermissionRationale(permission) &&
                        c.getSharedPreferences("shalu_permission_requests",0).getBoolean(permission,false)) {
                        c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,Uri.parse("package:"+c.packageName)))
                    } else {
                        c.getSharedPreferences("shalu_permission_requests",0).edit().putBoolean(permission,true).apply()
                        permissionLauncher.launch(arrayOf(permission))
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Card {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@Composable
private fun ReminderCard(item: ReminderEntity, onDone: () -> Unit, onDelete: () -> Unit) {
    Card {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text(item.title, style = MaterialTheme.typography.titleMedium)
            Text(DateFormat.getDateTimeInstance().format(Date(item.dueAtMillis)))
            if (item.mood.isNotBlank()) Text("Mood: " + item.mood)
            if (item.dailyRepeat) Text("Repeats every day", color = MaterialTheme.colorScheme.primary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!item.completed) Button(onClick = onDone) { Text("Done") }
                TextButton(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}
