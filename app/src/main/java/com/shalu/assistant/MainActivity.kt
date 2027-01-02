package com.shalu.assistant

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
import com.shalu.assistant.ui.theme.ShaluTheme
import com.shalu.assistant.ui.auth.LoginScreen
import com.shalu.assistant.ui.auth.OtpScreen
import com.shalu.assistant.ui.ChatPanel
import com.shalu.assistant.ui.B2FoodDietCoachCard
import com.shalu.assistant.ui.ShaluWorkspaceTabs
import com.shalu.assistant.ui.MasterControlDashboard
import com.shalu.assistant.ui.BookingAssistantSection
import com.shalu.assistant.ui.BankLoanDirectory
import com.shalu.assistant.ui.CompanionCallEntry
import com.shalu.assistant.ui.FriendsFunMode
import com.shalu.assistant.ui.NeuralVoiceSettingsCard
import com.shalu.assistant.ui.EnglishMessageTranslator
import com.shalu.assistant.modules.SpeechInputController
import com.shalu.assistant.data.ChatRepository
import androidx.lifecycle.lifecycleScope
import android.widget.Toast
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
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
        wakeSpeech = SpeechInputController(this)
        wakeSpeech?.start(
            java.util.Locale.getDefault().toLanguageTag(),
            onResult = { spoken ->
                if (!VoiceDialer.handle(this@MainActivity, spoken)) {
                    val uid = FirebaseAuth.getInstance().currentUser?.uid
                    if (uid != null) lifecycleScope.launch(Dispatchers.IO) {
                        runCatching { ChatRepository(this@MainActivity).send(uid, spoken) }
                            .onFailure { error -> runOnUiThread { Toast.makeText(this@MainActivity, error.localizedMessage ?: "Could not send voice message", Toast.LENGTH_LONG).show() } }
                    }
                }
            },
            onFailure = { message -> Toast.makeText(this, message, Toast.LENGTH_SHORT).show() },
            onListening = { }
        )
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
        super.onDestroy()
    }
}

@Composable
private fun PersonalHome(voice: NeuralVoiceController?, onSignOut: () -> Unit) {
    ShaluWorkspaceTabs {
        PersonalHomeContent(voice = voice, onSignOut = onSignOut)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PersonalHomeContent(voice: NeuralVoiceController?, onSignOut: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val repo = remember { ReminderRepository(context) }
    val reminders by repo.observe().collectAsState(initial = emptyList())
    val moodEntries by repo.observeMoods().collectAsState(initial = emptyList())
    var title by remember { mutableStateOf("") }
    var hoursAhead by remember { mutableStateOf("1") }
    var dailyRepeat by remember { mutableStateOf(false) }
    var mood by remember { mutableStateOf("") }
    var draftMessage by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Shalu is ready • ஷாலு தயார்") }
    val listState = rememberLazyListState()
    var navigationExpanded by remember { mutableStateOf(false) }
    var master by remember { mutableStateOf(ShaluCore.isEnabled(context)) }
    var voiceLock by remember { mutableStateOf(ShaluCore.isVoiceLockEnabled(context)) }
    var notificationAccess by remember { mutableStateOf(ServiceAccess.hasNotificationAccess(context)) }
    var callRole by remember { mutableStateOf(false) }
    var exactAlarmAllowed by remember { mutableStateOf(Build.VERSION.SDK_INT < 31 || context.getSystemService(android.app.AlarmManager::class.java).canScheduleExactAlarms()) }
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
    val exactAlarmSettings = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { exactAlarmAllowed = Build.VERSION.SDK_INT < 31 || context.getSystemService(android.app.AlarmManager::class.java).canScheduleExactAlarms() }

    LaunchedEffect(Unit) {
        callRole = ServiceAccess.hasCallScreeningRole(context)
        exactAlarmAllowed = Build.VERSION.SDK_INT < 31 || context.getSystemService(android.app.AlarmManager::class.java).canScheduleExactAlarms()
        val signedInUser = FirebaseAuth.getInstance().currentUser
        val verifiedPhone = signedInUser?.phoneNumber
        if (signedInUser?.isEmailVerified == true && !verifiedPhone.isNullOrBlank()) {
            runCatching { UserRepository().saveVerifiedUser(signedInUser, verifiedPhone) }
        }
        runCatching { repo.syncToCloud() }.onFailure { error ->
            status = "Cloud sync failed: ${error.localizedMessage ?: "Unknown error"}"
        }
    }

    // Retry local-first pending changes whenever Android reports a network reconnect.
    DisposableEffect(context, repo) {
        val connectivity = context.getSystemService(ConnectivityManager::class.java)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                scope.launch {
                    runCatching { repo.syncToCloud() }
                        .onSuccess { status = "Cloud sync complete." }
                        .onFailure { error ->
                            status = "Offline changes kept safely; cloud sync will retry: ${error.localizedMessage ?: "Unknown error"}"
                        }
                }
            }
        }
        try { connectivity.registerDefaultNetworkCallback(callback) } catch (_: Exception) { }
        onDispose {
            try { connectivity.unregisterNetworkCallback(callback) } catch (_: Exception) { }
        }
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text("SHALU • Personal Assistant") },
            actions = {
                Box {
                    TextButton(onClick = { navigationExpanded = true }) { Text("Go to") }
                    DropdownMenu(expanded = navigationExpanded, onDismissRequest = { navigationExpanded = false }) {
                        DropdownMenuItem(text = { Text("AI Chat") }, onClick = {
                            navigationExpanded = false; scope.launch { listState.animateScrollToItem(2) }
                        })
                        DropdownMenuItem(text = { Text("Reminders") }, onClick = {
                            navigationExpanded = false; scope.launch { listState.animateScrollToItem(3) }
                        })
                        DropdownMenuItem(text = { Text("Mood check-ins") }, onClick = {
                            navigationExpanded = false; scope.launch { listState.animateScrollToItem(4 + reminders.size) }
                        })
                        DropdownMenuItem(text = { Text("Settings") }, onClick = {
                            navigationExpanded = false; scope.launch { listState.animateScrollToItem(9 + reminders.size) }
                        })
                    }
                }
                TextButton(onClick = onSignOut) { Text("Sign out") }
            })
    }) { insets ->
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(insets).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Section("Today at a glance") {
                    Text("${reminders.count { !it.completed }} active reminders • ${moodEntries.size} mood check-ins")
                    reminders.filter { !it.completed }.minByOrNull { it.dueAtMillis }?.let { next -> Text("Next: ${next.title} • ${DateFormat.getDateTimeInstance().format(Date(next.dueAtMillis))}") }
                    Text(if (reminders.any { !it.completed }) "Suggestion: review your next reminder and keep one small priority for today." else "Suggestion: add one priority for today when you are ready.")
                }
            }
            item { B2FoodDietCoachCard() }
            item {
                Section("Vanakkam! ❤️") {
                    Text("Your personal space for Tamil, Tanglish & English.")
                    Text("Daily reminders, gentle check-ins and privacy-first Android controls.")
                }
            }
            item {
                Section("AI conversation • SHALU") {
                    ChatPanel(userId = FirebaseAuth.getInstance().currentUser?.uid.orEmpty())
                    CompanionCallEntry()
                    FriendsFunMode()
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
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Checkbox(checked = dailyRepeat, onCheckedChange = { dailyRepeat = it })
                        Text("Repeat every day")
                    }
                    Button(enabled = title.isNotBlank() && (hoursAhead.toLongOrNull() ?: 0L) in 1L..720L, onClick = {
                        val due = System.currentTimeMillis() + (hoursAhead.toLong() * 3_600_000L)
                        val savedTitle = title.trim()
                        val repeats = dailyRepeat
                        scope.launch {
                            val id = repo.add(savedTitle, due, mood, repeats)
                            val exactAlarm = ReminderScheduler.schedule(context, id, savedTitle, due, repeats)
                            val syncResult = runCatching { repo.syncToCloud() }
                            title = ""
                            status = syncResult.exceptionOrNull()?.let { error ->
                                "Reminder saved locally; cloud sync failed: ${error.localizedMessage ?: "Unknown error"}"
                            } ?: (if (repeats) "Daily reminder scheduled" else "Reminder scheduled") + if (exactAlarm) " with exact timing." else " in approximate mode (allow exact alarms for precise timing)."
                            dailyRepeat = false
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
                            .onSuccess { status = "Reminder completed and synced." }
                            .onFailure { error ->
                                status = "Reminder completed locally; cloud sync will retry: ${error.localizedMessage ?: "Unknown error"}"
                            }
                    }
                }, onDelete = {
                    scope.launch {
                        ReminderScheduler.cancel(context, reminder.id)
                        runCatching { repo.delete(reminder.id) }
                            .onSuccess { status = "Reminder deleted." }
                            .onFailure { error ->
                                status = "Reminder deleted locally; cloud delete will retry: ${error.localizedMessage ?: "Unknown error"}"
                            }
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
                        status = if (com.shalu.assistant.modules.ShaluModulePrefs.enabled(context, "emotional_reminders", true)) MessageLanguageHelper.moodResponse(mood) else "Mood saved. Emotional reminder suggestions are currently switched off."
                        scope.launch {
                            val savedMood = mood.trim()
                            runCatching {
                                repo.addMood(savedMood, status)
                                val lowerMood = savedMood.lowercase()
                                val needsGentleFollowUp = listOf("sad","upset","worried","stress","anxious","tired","exhausted","கவலை","வருத்தம்","சோகம்","கஷ்டம்","சோர்வு","களைப்பு").any { lowerMood.contains(it) }
                                if (needsGentleFollowUp && com.shalu.assistant.modules.ShaluModulePrefs.enabled(context, "emotional_reminders", true)) {
                                    val due = System.currentTimeMillis() + 4L * 60L * 60L * 1000L
                                    val reminderId = repo.add("Gentle SHALU check-in: take a pause, hydrate and see how you feel.", due, savedMood)
                                    ReminderScheduler.schedule(context, reminderId, "Gentle SHALU check-in", due, false)
                                }
                                repo.syncToCloud()
                            }.onSuccess {
                                mood = ""
                                status = "Mood check-in saved and synced."
                            }.onFailure { error ->
                                mood = ""
                                status = "Mood check-in saved locally; cloud sync will retry: ${error.localizedMessage ?: "Unknown error"}"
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
                EnglishMessageTranslator()
            }
            item {
                Section("Tamil / Tanglish / English message helper") {
                    OutlinedTextField(
                        draftMessage, { draftMessage = it },
                        label = { Text("Type a message in any supported style") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (draftMessage.isNotBlank()) {
                        val detected = MessageLanguageHelper.detect(draftMessage)
                        val tamilScript = MessageLanguageHelper.transliterateTanglish(draftMessage)
                        Text("Detected language: " + detected.name)
                        if (detected == com.shalu.assistant.modules.ShaluLanguage.TANGLISH) {
                            Text("Tamil script: " + tamilScript)
                            OutlinedButton(onClick = {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, tamilScript)
                                }
                                context.startActivity(Intent.createChooser(share, "Share Tamil message"))
                            }) { Text("Share Tamil-script version") }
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
                            scope.launch { voice?.speak("வணக்கம்! இன்று உங்களுக்கு நான் எப்படி உதவ வேண்டும்?", true) }
                        }) { Text("தமிழ் பேசு") }
                        OutlinedButton(enabled = master, onClick = {
                            scope.launch { voice?.speak("Hello! How can I help you today?", false) }
                        }) { Text("Speak English") }
                    }
                    Text("Basic language detection supports Tamil, Tanglish and English. It is not full AI translation or phonetic transliteration.")
                    NeuralVoiceSettingsCard()
                }
            }
            item {
                MasterControlDashboard()
                BookingAssistantSection()
                Section("Bank Loan Directory & Eligibility") { BankLoanDirectory() }
            }
            item {
                Section("Android permission & service status") {
                    Text("Notifications: " + if (notificationAllowed) "Granted" else "Not granted")
                    if (!notificationAllowed && Build.VERSION.SDK_INT >= 33) {
                        Button(onClick = {
                            notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                        }) { Text("Grant notification permission") }
                    }
                    Text("Exact alarm access: " + if (exactAlarmAllowed) "Allowed — precise reminders available" else "Not allowed — Android will use approximate reminders")
                    if (Build.VERSION.SDK_INT >= 31 && !exactAlarmAllowed) {
                        OutlinedButton(onClick = {
                            exactAlarmSettings.launch(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM))
                        }) { Text("Allow exact alarms") }
                        Text("Android may deny exact alarms by default. SHALU still schedules an inexact reminder until access is granted.", style = MaterialTheme.typography.bodySmall)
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
            if (item.dailyRepeat) Text("Repeats every day", color = MaterialTheme.colorScheme.primary)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!item.completed) Button(onClick = onDone) { Text("Done") }
                TextButton(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}
