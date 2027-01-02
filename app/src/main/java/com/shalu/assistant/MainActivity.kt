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
import androidx.compose.foundation.background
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

@Composable
private fun PersonalHomeContent(voice: NeuralVoiceController?, onSignOut: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { ReminderRepository(context) }
    val reminders by repo.observe().collectAsState(initial = emptyList())
    val active = reminders.filter { !it.completed }.sortedBy { it.dueAtMillis }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Column {
                    Text("Today", style = MaterialTheme.typography.headlineMedium, color = Color(0xFF91486D))
                    Text("Let's grow together • SHALU Personal", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                }
                TextButton(onClick = onSignOut) { Text("Sign out") }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE5EF)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                    horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(contentAlignment = androidx.compose.ui.Alignment.Center) {
                        Box(
                            Modifier.size(158.dp)
                                .background(
                                    androidx.compose.ui.graphics.Brush.sweepGradient(
                                        listOf(Color(0xFFFF7298), Color(0xFFFFC3D4), Color(0xFFBFA6E8), Color(0xFFFF7298))
                                    ),
                                    androidx.compose.foundation.shape.CircleShape
                                ).padding(6.dp)
                                .background(Color(0xFFFFF8FB), androidx.compose.foundation.shape.CircleShape)
                                .padding(5.dp)
                        ) {
                            com.shalu.assistant.ui.ShaluAvatar("today", Modifier.fillMaxSize(), "Original SHALU portrait")
                        }
                    }
                    Text("Vanakkam! ❤️", style = MaterialTheme.typography.titleLarge, color = Color(0xFF85415F))
                    Text("I'm here with you. What shall we do today?", style = MaterialTheme.typography.bodyMedium, color = Color(0xFF604B58))
                    Box(
                        Modifier.fillMaxWidth().height(44.dp)
                            .background(Color(0xFFE86F91), androidx.compose.foundation.shape.RoundedCornerShape(50)),
                        contentAlignment = androidx.compose.ui.Alignment.Center
                    ) {
                        Text("♡  A little time together", color = Color.White, style = MaterialTheme.typography.labelLarge)
                    }
                    Text("Tap Chat below to talk with SHALU", style = MaterialTheme.typography.labelSmall, color = Color(0xFF91486D))
                }
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text("Today at a glance", style = MaterialTheme.typography.titleMedium, color = Color(0xFF75445D))
                Text("${active.size} pending", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
            }
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Card(
                    modifier = Modifier.weight(1f),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFF0E9FB))
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("💧", style = MaterialTheme.typography.titleLarge)
                        Text("Water break", style = MaterialTheme.typography.titleSmall, color = Color(0xFF57456D))
                        Text("Stay hydrated", style = MaterialTheme.typography.bodySmall, color = Color(0xFF655B6D))
                    }
                }
                Card(
                    modifier = Modifier.weight(1f),
                    shape = androidx.compose.foundation.shape.RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F3E9))
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("🌿", style = MaterialTheme.typography.titleLarge)
                        Text("Small steps", style = MaterialTheme.typography.titleSmall, color = Color(0xFF45634A))
                        Text("One thing at a time", style = MaterialTheme.typography.bodySmall, color = Color(0xFF536B57))
                    }
                }
            }
        }
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Your reminders", style = MaterialTheme.typography.titleMedium, color = Color(0xFF75445D))
                    if (active.isEmpty()) {
                        Text("No pending reminders. Take today at your own pace.", style = MaterialTheme.typography.bodyMedium)
                    } else {
                        active.take(4).forEach { item ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.titleSmall)
                                    Text(DateFormat.getDateTimeInstance().format(Date(item.dueAtMillis)), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
                                }
                                Text("♡", color = Color(0xFFE86F91))
                            }
                        }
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
