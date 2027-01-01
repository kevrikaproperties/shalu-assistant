package com.shalu.assistant

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.shalu.assistant.core.BiometricGate
import com.shalu.assistant.core.ShaluCore
import com.shalu.assistant.modules.TamilEnglishVoiceController
import com.shalu.assistant.modules.VoiceLockGate
import com.shalu.assistant.modules.WhatsAppWebhookClient

private data class Approval(val title: String, val details: String)
private data class Lead(val name: String, val phone: String, val property: String)

class MainActivity : AppCompatActivity() {
    private var voice: TamilEnglishVoiceController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        voice = TamilEnglishVoiceController(this)
        setContent { MaterialTheme { ShaluHomeScreen() } }
    }

    override fun onDestroy() {
        voice?.release()
        voice = null
        super.onDestroy()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ShaluHomeScreen() {
        var enabled by remember { mutableStateOf(ShaluCore.isEnabled(this)) }
        var voiceLock by remember { mutableStateOf(ShaluCore.isVoiceLockEnabled(this)) }
        var locked by remember { mutableStateOf(false) }
        val lockGate = remember { VoiceLockGate() }
        var approvals by remember {
            mutableStateOf(listOf(Approval("Sample approval", "Review this request")))
        }
        var leads by remember { mutableStateOf(emptyList<Lead>()) }
        var leadName by remember { mutableStateOf("") }
        var leadPhone by remember { mutableStateOf("") }
        var leadProperty by remember { mutableStateOf("") }
        var status by remember { mutableStateOf("Ready") }

        Scaffold(
            topBar = { TopAppBar(title = { Text("SHALU ASSISTANT") }) }
        ) { insets ->
            LazyColumn(
                modifier = Modifier.fillMaxSize().padding(insets).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Text("Welcome to Shalu AI", style = MaterialTheme.typography.headlineSmall)
                    Text("Your real estate assistant")
                }
                item {
                    Card {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("Emergency Kill Switch", style = MaterialTheme.typography.titleLarge)
                            Text(if (enabled) "Assistant active" else "Assistant stopped")
                            Button(onClick = {
                                enabled = !enabled
                                ShaluCore.setEnabled(this@MainActivity, enabled)
                                status = if (enabled) "Assistant activated" else "Assistant stopped"
                            }) {
                                Text(if (enabled) "Stop assistant" else "Activate assistant")
                            }
                        }
                    }
                }
                item {
                    Card {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Text("Voice & Convenience Lock", style = MaterialTheme.typography.titleLarge)
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Enable voice lock")
                                Switch(checked = voiceLock, onCheckedChange = {
                                    voiceLock = it
                                    ShaluCore.setVoiceLock(this@MainActivity, it)
                                })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = {
                                    locked = true
                                    lockGate.lock()
                                }) { Text("Lock") }
                                Button(onClick = {
                                    BiometricGate.authenticate(this@MainActivity) { success ->
                                        if (success) {
                                            locked = false
                                            lockGate.unlock()
                                            status = "Unlocked"
                                        }
                                    }
                                }) { Text("Biometric unlock") }
                            }
                            Text(if (locked) "Locked" else "Unlocked")
                        }
                    }
                }
                item {
                    Card {
                        Column(Modifier.padding(16.dp)) {
                            Text("Tamil & English Voice", style = MaterialTheme.typography.titleLarge)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(enabled = enabled && !locked, onClick = {
                                    voice?.speak("வணக்கம்! ஷாலு அசிஸ்டென்டுக்கு வரவேற்கிறோம்.", true)
                                }) { Text("Tamil") }
                                OutlinedButton(enabled = enabled && !locked, onClick = {
                                    voice?.speak("Welcome to Shalu Assistant.", false)
                                }) { Text("English") }
                            }
                        }
                    }
                }
                item { Text("Pending Approvals", style = MaterialTheme.typography.titleLarge) }
                items(approvals) { approval ->
                    Card {
                        Column(Modifier.padding(14.dp)) {
                            Text(approval.title, style = MaterialTheme.typography.titleMedium)
                            Text(approval.details)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    BiometricGate.authenticate(this@MainActivity) { success ->
                                        if (success) {
                                            approvals = approvals.filterNot { it == approval }
                                            status = "Approval completed"
                                        }
                                    }
                                }) { Text("Approve") }
                                TextButton(onClick = {
                                    WhatsAppWebhookClient.shareApproval(
                                        this@MainActivity,
                                        "${approval.title}\n${approval.details}"
                                    )
                                }) { Text("Share") }
                            }
                        }
                    }
                }
                item {
                    Text("Real Estate Leads", style = MaterialTheme.typography.titleLarge)
                    OutlinedTextField(
                        value = leadName, onValueChange = { leadName = it },
                        label = { Text("Customer name") }, modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = leadPhone, onValueChange = { leadPhone = it },
                        label = { Text("Phone number") }, modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = leadProperty, onValueChange = { leadProperty = it },
                        label = { Text("Property name") }, modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(6.dp))
                    Button(onClick = {
                        if (leadName.isNotBlank() && leadPhone.isNotBlank()) {
                            leads = leads + Lead(leadName.trim(), leadPhone.trim(), leadProperty.trim())
                            leadName = ""
                            leadPhone = ""
                            leadProperty = ""
                            status = "Lead saved in this session"
                        } else {
                            status = "Enter customer name and phone"
                        }
                    }) { Text("Save lead") }
                }
                items(leads) { lead ->
                    Card {
                        Column(Modifier.padding(12.dp)) {
                            Text(lead.name, style = MaterialTheme.typography.titleMedium)
                            Text(lead.phone)
                            Text(lead.property)
                        }
                    }
                }
                item { Text(status, color = MaterialTheme.colorScheme.primary) }
            }
        }
    }
}
