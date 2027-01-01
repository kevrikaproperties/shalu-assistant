package com.shalu.assistant

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.shalu.assistant.core.BiometricGate
import com.shalu.assistant.core.ShaluCore
import com.shalu.assistant.modules.AssistantLocale
import com.shalu.assistant.modules.TamilEnglishVoiceController
import com.shalu.assistant.modules.VoiceLockGate

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ShaluHomeScreen(this)
                }
            }
        }
    }
}

@Composable
fun ShaluHomeScreen(activity: FragmentActivity) {
    val context = LocalContext.current
    var killSwitch by remember { mutableStateOf(ShaluCore.killSwitchActive) }
    var statusText by remember { mutableStateOf(ShaluCore.greet()) }
    var localeLabel by remember { mutableStateOf(AssistantLocale.TAMIL_INDIA.label) }
    var voicePhrase by remember { mutableStateOf("shalu open") }
    var lastSpoken by remember { mutableStateOf("") }

    val voiceController = remember {
        TamilEnglishVoiceController(
            context = context,
            onPartialOrFinal = { text, isFinal ->
                lastSpoken = text
                if (isFinal) statusText = "Heard: $text"
            },
            onError = { err -> statusText = err }
        )
    }

    DisposableEffect(Unit) {
        onDispose { voiceController.stopListening() }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Shalu AI Assistant", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(statusText, style = MaterialTheme.typography.bodyMedium)
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Emergency Kill Switch", fontWeight = FontWeight.SemiBold)
                        Text(if (killSwitch) "All actions PAUSED" else "Safety Gate ACTIVE", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(
                        checked = killSwitch,
                        onCheckedChange = {
                            killSwitch = it
                            ShaluCore.killSwitchActive = it
                            ShaluCore.logDecision("Kill switch set to $it", true)
                            statusText = if (it) "Ella actions-um pause panniten da." else "Ready! Fingerprint approval mattum venum."
                        }
                    )
                }
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Voice & Convenience Lock ($localeLabel)", fontWeight = FontWeight.Bold)
                    Text("Last spoken: ${lastSpoken.ifBlank { "-" }}", style = MaterialTheme.typography.bodySmall)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            enabled = !killSwitch,
                            onClick = { voiceController.startListening(killSwitch) }
                        ) { Text("Listen") }
                        OutlinedButton(
                            onClick = { localeLabel = voiceController.toggleLocale().label }
                        ) { Text("TA/EN") }
                    }
                }
            }
        }

        item {
            Text("Pending Approvals (Zero Auto-Send)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        items(ShaluCore.pendingActions) { action ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(action.platform, fontWeight = FontWeight.Bold)
                    Text(action.summary)
                    Text("\"${action.draftMessage}\"", style = MaterialTheme.typography.bodySmall)
                    Button(
                        enabled = !killSwitch,
                        onClick = {
                            val check = VoiceLockGate.evaluateConvenienceMatch(voicePhrase, lastSpoken)
                            BiometricGate.requestApproval(
                                activity = activity,
                                title = "Shalu Approval Gate",
                                subtitle = "${action.platform} • voiceMatch=${check.matched}",
                                onApproved = {
                                    ShaluCore.logDecision(action.summary, true)
                                    statusText = "Approved: ${action.platform}"
                                    if (action.platform == "WhatsApp") {
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, action.draftMessage)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share via WhatsApp"))
                                    }
                                },
                                onDenied = { err ->
                                    ShaluCore.logDecision(action.summary, false)
                                    statusText = "Blocked: $err"
                                }
                            )
                        }
                    ) {
                        Text("Fingerprint Approve & Open")
                    }
                }
            }
        }

        item {
            Text("Real Estate Leads", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        items(ShaluCore.sampleLeads) { lead ->
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("${lead.name} (${lead.status})", fontWeight = FontWeight.Bold)
                    Text("${lead.location} • Budget: ${lead.budget}")
                    Text(lead.phone, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
