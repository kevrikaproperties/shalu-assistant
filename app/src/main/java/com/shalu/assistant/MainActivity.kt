package com.shalu.assistant

import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.app.role.RoleManager
import android.provider.Settings
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shalu.assistant.auth.AuthViewModel
import com.shalu.assistant.core.BiometricGate
import com.shalu.assistant.core.ShaluCore
import com.shalu.assistant.data.ReminderEntity
import com.shalu.assistant.data.ReminderRepository
import com.shalu.assistant.modules.MessageLanguageHelper
import com.shalu.assistant.modules.ServiceAccess
import com.shalu.assistant.modules.TamilEnglishVoiceController
import com.shalu.assistant.reminders.ReminderScheduler
import com.shalu.assistant.ui.auth.LoginScreen
import com.shalu.assistant.ui.auth.OtpScreen
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.util.Date

class MainActivity : AppCompatActivity() {
    private val authVm: AuthViewModel by viewModels { AuthViewModel.factory(this) }
    private var emailLink by mutableStateOf<String?>(null)
    private var voice: TamilEnglishVoiceController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        emailLink = intent?.data?.toString()
        voice = TamilEnglishVoiceController(this)
        setContent {
            MaterialTheme {
                val state by authVm.state.collectAsState()
                when {
                    state.authenticated -> PersonalHome(
                        voice = voice,
                        onSignOut = { authVm.signOut() }
                    )
                    state.phoneCodeSent -> OtpScreen(authVm)
                    else -> LoginScreen(
                        viewModel = authVm,
                        hostingDomain = "YOUR_PROJECT_ID.firebaseapp.com",
                        emailLink = emailLink
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        emailLink = intent.data?.toString()
    }

    override fun onDestroy() {
        voice?.release()
        voice = null
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonalHome(voice: TamilEnglishVoiceController?, onSignOut: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { ReminderRepository(context) }
    val reminders by repo.observe().collectAsState(initial = emptyList())
    val moodEntries by repo.observeMoods().collectAsState(initial = emptyList())
    var title by remember { mutableStateOf("") }
    var hoursAhead by remember { mutableStateOf("1") }
    var mood by remember { mutableStateOf("") }
    var draftMessage by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Shalu is ready • ஷாலு தயார்") }
    var master by remember { mutableStateOf(ShaluCore.isEnabled(context)) }
    var voiceLock by remember { mutableStateOf(ShaluCore.isVoiceLockEnabled(context)) }
    var notificationAccess by remember { mutableStateOf(ServiceAccess.hasNotificationAccess(context)) }
    var callRole by remember { mutableStateOf(false) }
    var notificationAllowed by remember {
        mutableStateOf(Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED)
    }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { notificationAllowed = it }
    val notificationSettings = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { notificationAccess = ServiceAccess.hasNotificationAccess(context) }
    val callRoleRequest = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { callRole = ServiceAccess.hasCallScreeningRole(context) }

    LaunchedEffect(Unit) {
        callRole = ServiceAccess.hasCallScreeningRole(context)
        runCatching { repo.syncToCloud() }
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text("SHALU • Personal Assistant") },
            actions = { TextButton(onClick = onSignOut) { Text("Sign out") } })
    }) { insets ->
        LazyColumn(
            Modifier.fillMaxSize().padding(insets).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Section("Vanakkam! ❤️") {
                    Text("Your personal space for Tamil, Tanglish & English.")
                    Text("Daily reminders, gentle check-ins and privacy-first Android controls.")
                }
            }
            item {
                Section("Daily reminders") {
                    OutlinedTextField(title, { title = it }, label = { Text("What should Shalu remind you?") },
                        modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(
                        value = hoursAhead,
                        onValueChange = { hoursAhead = it.filter(Char::isDigit).take(3) },
                        label = { Text("Remind me in how many hours? (1–720)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(enabled = title.isNotBlank() && (hoursAhead.toLongOrNull() ?: 0L) in 1L..720L, onClick = {
                        val due = System.currentTimeMillis() + (hoursAhead.toLong() * 3_600_000L)
                        val savedTitle = title.trim()
                        scope.launch {
                            val id = repo.add(savedTitle, due, mood)
                            ReminderScheduler.schedule(context, id, savedTitle, due)
                            runCatching { repo.syncToCloud() }
                            title = ""
                            status = "Reminder scheduled on this device."
                        }
                    }) { Text("Schedule reminder") }
                    if (reminders.isEmpty()) Text("No reminders yet.")
                }
            }
            items(reminders, key = { it.id }) { reminder ->
                ReminderCard(reminder, onDone = {
                    scope.launch {
                        repo.complete(reminder.id)
                        ReminderScheduler.cancel(context, reminder.id)
                        runCatching { repo.syncToCloud() }
                    }
                }, onDelete = {
                    scope.launch {
                        ReminderScheduler.cancel(context, reminder.id)
                        runCatching { repo.delete(reminder.id) }
                    }
                })
            }
            item {
                Section("Mood-aware check-in") {
                    OutlinedTextField(mood, { mood = it },
                        label = { Text("How are you feeling? / இன்று எப்படி இருக்கீங்க?") },
                        modifier = Modifier.fillMaxWidth())
                    if (mood.isNotBlank() && MessageLanguageHelper.detect(mood) == com.shalu.assistant.modules.ShaluLanguage.TANGLISH) {
                        Text("Tamil script: " + MessageLanguageHelper.transliterateTanglish(mood))
                    }
                    Button(enabled = mood.isNotBlank(), onClick = {
                        status = when {
                            mood.contains("sad", true) || mood.contains("கவலை") ->
                                "It's okay to slow down. Breathe and reach out to someone you trust."
                            mood.contains("tired", true) || mood.contains("சோர்வு") ->
                                "Take a short break, drink water and choose one small task."
                            mood.contains("happy", true) || mood.contains("சந்தோஷம்") ->
                                "That's lovely. Make a little time for what made you happy."
                            else -> MessageLanguageHelper.replyFor(mood)
                        }
                        scope.launch {
                            runCatching {
                                repo.addMood(mood, status)
                                repo.syncToCloud()
                            }
                        }
                    }) { Text("Check in with Shalu") }
                    Text(status, color = MaterialTheme.colorScheme.primary)
                }
            }
            item {
                Section("Recent mood check-ins") {
                    if (moodEntries.isEmpty()) Text("Your check-in history will appear here.")
                    moodEntries.take(5).forEach { entry ->
                        Text(entry.mood, style = MaterialTheme.typography.titleSmall)
                        Text(entry.response)
                        Text(DateFormat.getDateTimeInstance().format(Date(entry.createdAtMillis)),
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                Section("Tamil / Tanglish / English message helper") {
                    OutlinedTextField(
                        draftMessage, { draftMessage = it },
                        label = { Text("Type a message in any supported style") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (draftMessage.isNotBlank()) {
                        Text("Detected language: " + MessageLanguageHelper.detect(draftMessage).name)
                        if (MessageLanguageHelper.detect(draftMessage) == com.shalu.assistant.modules.ShaluLanguage.TANGLISH) {
                            Text("Tamil script: " + MessageLanguageHelper.transliterateTanglish(draftMessage))
                        }
                    }
                    Button(enabled = draftMessage.isNotBlank(), onClick = {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, draftMessage)
                        }
                        context.startActivity(Intent.createChooser(share, "Share message"))
                    }) { Text("Share message") }
                    Text("Tanglish conversion uses a small built-in word dictionary. Unknown words stay as typed.")
                }
            }
            item {
                Section("Speak with Shalu") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(enabled = master, onClick = {
                            voice?.speak("வணக்கம்! இன்று உங்களுக்கு நான் எப்படி உதவ வேண்டும்?", true)
                        }) { Text("தமிழ் பேசு") }
                        OutlinedButton(enabled = master, onClick = {
                            voice?.speak("Hello! How can I help you today?", false)
                        }) { Text("Speak English") }
                    }
                    Text("Basic language detection supports Tamil, Tanglish and English. It is not full AI translation or phonetic transliteration.")
                }
            }
            item {
                Section("Android permission & service status") {
                    Text("Notifications: " + if (notificationAllowed) "Granted" else "Not granted")
                    if (!notificationAllowed && Build.VERSION.SDK_INT >= 33) {
                        Button(onClick = {
                            notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }) { Text("Grant notification permission") }
                    }
                    Text("Call screening role: " + if (callRole) "Granted" else "Not granted")
                    Button(onClick = {
                        if (Build.VERSION.SDK_INT >= 29) {
                            val roles = context.getSystemService(RoleManager::class.java)
                            if (roles.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                                callRoleRequest.launch(roles.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING))
                            } else status = "Call screening role unavailable on this device."
                        } else status = "Call screening requires Android 10 or later."
                    }) { Text("Request call screening role") }
                    Text("Notification access: " + if (notificationAccess) "Granted" else "Not granted")
                    Button(onClick = {
                        notificationSettings.launch(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    }) { Text("Open notification access settings") }
                    Text("Call screening service currently allows calls. Notification listener does not read or store notification contents.")
                }
            }
            item {
                Section("Personal controls") {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Assistant enabled")
                        Switch(master, {
                            master = it
                            ShaluCore.setEnabled(context, it)
                        })
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Device biometric lock")
                        Switch(voiceLock, {
                            voiceLock = it
                            ShaluCore.setVoiceLock(context, it)
                        })
                    }
                    Text("Biometric uses Android device authentication, not voice-print recognition.")
                    TextButton(onClick = {
                        val activity = context as? androidx.appcompat.app.AppCompatActivity
                        if (activity != null) BiometricGate.authenticate(activity) {
                            status = if (it) "Device authentication accepted." else "Authentication not completed."
                        }
                    }) { Text("Test biometric") }
                }
            }
            item { Text("Local-first storage • Cloud sync is best-effort after Firebase setup.", style = MaterialTheme.typography.bodySmall) }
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
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!item.completed) Button(onClick = onDone) { Text("Done") }
                TextButton(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}
