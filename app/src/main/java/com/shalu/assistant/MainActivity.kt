package com.shalu.assistant

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.shalu.assistant.core.BiometricGate
import com.shalu.assistant.core.ShaluCore
import com.shalu.assistant.modules.TamilEnglishVoiceController
import java.util.Base64

private data class Lead(val name: String, val phone: String, val property: String, val note: String)

class MainActivity : AppCompatActivity() {
    private var voice: TamilEnglishVoiceController? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        voice = TamilEnglishVoiceController(this)
        setContent { MaterialTheme { ShaluApp() } }
    }

    override fun onDestroy() {
        voice?.release()
        voice = null
        super.onDestroy()
    }

    private fun loadLeads(): List<Lead> {
        val raw = getSharedPreferences("shalu_crm", MODE_PRIVATE).getString("leads", "") ?: ""
        return raw.split("\\n").filter { it.isNotBlank() }.mapNotNull { line ->
            try {
                val p = String(Base64.getDecoder().decode(line)).split("|", limit = 4)
                if (p.size == 4) Lead(p[0], p[1], p[2], p[3]) else null
            } catch (_: Exception) { null }
        }
    }

    private fun saveLeads(leads: List<Lead>) {
        val raw = leads.joinToString("\\n") {
            Base64.getEncoder().encodeToString("${it.name}|${it.phone}|${it.property}|${it.note}".toByteArray())
        }
        getSharedPreferences("shalu_crm", MODE_PRIVATE).edit().putString("leads", raw).apply()
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ShaluApp() {
        var selectedTab by remember { mutableStateOf(0) }
        var master by remember { mutableStateOf(ShaluCore.isEnabled(this)) }
        var voiceLock by remember { mutableStateOf(ShaluCore.isVoiceLockEnabled(this)) }
        var locked by remember { mutableStateOf(false) }
        var status by remember { mutableStateOf("Shalu is ready • ஷாலு தயார்") }
        var mood by remember { mutableStateOf("How are you feeling today?") }
        var reminder by remember { mutableStateOf("Take a moment for yourself and review today's priorities.") }
        var callControl by remember { mutableStateOf(false) }
        var whatsappControl by remember { mutableStateOf(false) }
        var shoppingControl by remember { mutableStateOf(false) }
        var followUpControl by remember { mutableStateOf(false) }
        val leads = remember { mutableStateListOf<Lead>().also { it.addAll(loadLeads()) } }
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var property by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        val plots = remember {
            mutableStateListOf<String>().also { list ->
                val saved = getSharedPreferences("shalu_plots", MODE_PRIVATE).getString("states", "") ?: ""
                val states = saved.split(",")
                repeat(100) { i -> list.add(states.getOrNull(i)?.takeIf { it in listOf("Available", "Booked", "Sold") } ?: "Available") }
            }
        }

        Scaffold(topBar = { TopAppBar(title = { Text("SHALU  •  Smart Assistant") }) }) { insets ->
            Column(Modifier.fillMaxSize().padding(insets)) {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("♡ Personal") })
                    Tab(selected = selectedTab == 1, onClick = { selectedTab = 1 }, text = { Text("Kevrika Properties") })
                }
                if (selectedTab == 0) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFE8F0))) {
                                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                                    Text("Vanakkam! ❤️", style = MaterialTheme.typography.headlineMedium, color = Color(0xFF8E3157))
                                    Text("Your personal space for Tamil, Tanglish & English.")
                                    Spacer(Modifier.height(8.dp))
                                    Text("Daily focus", style = MaterialTheme.typography.titleMedium)
                                    Text(reminder)
                                }
                            }
                        }
                        item {
                            SectionCard("Mood check-in") {
                                OutlinedTextField(value = mood, onValueChange = { mood = it }, label = { Text("Tell Shalu how you feel") }, modifier = Modifier.fillMaxWidth())
                                Button(onClick = {
                                    reminder = when {
                                        mood.contains("sad", true) || mood.contains("கவலை") -> "It's okay to slow down. Take a breath and reach out to someone you trust."
                                        mood.contains("tired", true) || mood.contains("சோர்வு") -> "Take a short break, drink some water, then choose one small task."
                                        else -> "Great. Pick your top three priorities and start with the easiest one."
                                    }
                                    status = "Mood note updated"
                                }) { Text("Get a gentle suggestion") }
                            }
                        }
                        item {
                            SectionCard("Voice & security") {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                    Text("Enable lock")
                                    Switch(checked = voiceLock, onCheckedChange = {
                                        voiceLock = it
                                        ShaluCore.setVoiceLock(this@MainActivity, it)
                                    })
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { locked = true; status = "Assistant locked" }) { Text("Lock now") }
                                    Button(onClick = {
                                        BiometricGate.authenticate(this@MainActivity) { success ->
                                            locked = !success
                                            status = if (success) "Device biometric accepted" else "Authentication not completed"
                                        }
                                    }) { Text("Device biometric unlock") }
                                }
                                Text(if (locked) "Locked • unlock to use voice" else "Unlocked")
                                Text("Uses your Android device biometric prompt; this is not voice-print recognition.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        item {
                            SectionCard("Speak with Shalu") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(enabled = master && !locked, onClick = { voice?.speak("வணக்கம்! இன்று உங்களுக்கு நான் எப்படி உதவ வேண்டும்?", true) }) { Text("தமிழ் பேசு") }
                                    OutlinedButton(enabled = master && !locked, onClick = { voice?.speak("Hello! How can I help you today?", false) }) { Text("Speak English") }
                                }
                                Text("Tamil / Tanglish / English interface. Speech recognition and automatic translation require an online language service and are not enabled in this build.", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        item { MasterControls(master, { master = it; ShaluCore.setEnabled(this@MainActivity, it); status = if (it) "Master controls enabled" else "Master controls disabled" }, callControl, { callControl = it }, whatsappControl, { whatsappControl = it }, shoppingControl, { shoppingControl = it }, followUpControl, { followUpControl = it }) }
                        item { Text(status, color = MaterialTheme.colorScheme.primary) }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFE7F4F0))) {
                                Column(Modifier.fillMaxWidth().padding(18.dp)) {
                                    Text("KEVRIKA PROPERTIES", style = MaterialTheme.typography.headlineSmall, color = Color(0xFF176B5B))
                                    Text("Real Estate • Leads • Plot availability")
                                    Text("100-plot sample layout. Update each plot status by tapping it.")
                                }
                            }
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                LegendDot(Color(0xFF2E9D70), "Available")
                                LegendDot(Color(0xFFE7A23B), "Booked")
                                LegendDot(Color(0xFFD65B65), "Sold")
                            }
                        }
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                repeat(10) { row ->
                                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                        repeat(10) { col ->
                                            val index = row * 10 + col
                                            val state = plots[index]
                                            val color = when (state) {
                                                "Booked" -> Color(0xFFE7A23B)
                                                "Sold" -> Color(0xFFD65B65)
                                                else -> Color(0xFF2E9D70)
                                            }
                                            Box(
                                                modifier = Modifier.weight(1f).height(43.dp)
                                                    .background(color, RoundedCornerShape(7.dp))
                                                    .clickable {
                                                        plots[index] = when (plots[index]) {
                                                            "Available" -> "Booked"
                                                            "Booked" -> "Sold"
                                                            else -> "Available"
                                                        }
                                                        getSharedPreferences("shalu_plots", MODE_PRIVATE).edit().putString("states", plots.joinToString(",")).apply()
                                                    },
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text((index + 1).toString(), color = Color.White, style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        item { Text("Tap a plot to cycle Available → Booked → Sold → Available.", style = MaterialTheme.typography.bodySmall) }
                        item {
                            SectionCard("Add customer lead") {
                                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Customer name") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone number") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = property, onValueChange = { property = it }, label = { Text("Interested property / plot") }, modifier = Modifier.fillMaxWidth())
                                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Follow-up note") }, modifier = Modifier.fillMaxWidth())
                                Button(onClick = {
                                    if (name.isNotBlank() && phone.length >= 10) {
                                        leads.add(0, Lead(name.trim(), phone.trim(), property.trim(), note.trim()))
                                        saveLeads(leads)
                                        name = ""; phone = ""; property = ""; note = ""
                                        status = "Lead saved on this device"
                                    } else status = "Enter customer name and a valid phone number"
                                }) { Text("Save lead") }
                            }
                        }
                        item { Text("CRM leads (${leads.size})", style = MaterialTheme.typography.titleLarge) }
                        items(leads) { lead ->
                            Card {
                                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                                    Text(lead.name, style = MaterialTheme.typography.titleMedium)
                                    Text(lead.phone)
                                    if (lead.property.isNotBlank()) Text(lead.property)
                                    if (lead.note.isNotBlank()) Text("Note: ${lead.note}")
                                    OutlinedButton(onClick = {
                                        startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${lead.phone}")))
                                    }) { Text("Open phone dialer") }
                                }
                            }
                        }
                        item { Text(status, color = MaterialTheme.colorScheme.primary) }
                    }
                }
            }
        }
    }

    @Composable
    private fun SectionCard(title: String, content: @Composable () -> Unit) {
        Card {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                content()
            }
        }
    }

    @Composable
    private fun MasterControls(
        master: Boolean, onMaster: (Boolean) -> Unit,
        calls: Boolean, onCalls: (Boolean) -> Unit,
        whatsapp: Boolean, onWhatsapp: (Boolean) -> Unit,
        shopping: Boolean, onShopping: (Boolean) -> Unit,
        followUp: Boolean, onFollowUp: (Boolean) -> Unit
    ) {
        SectionCard("Master control dashboard") {
            ControlSwitch("All assistant modules", master, onMaster)
            ControlSwitch("Call screening (UI setting only)", calls, onCalls)
            ControlSwitch("WhatsApp screening (UI setting only)", whatsapp, onWhatsapp)
            ControlSwitch("Shopping / booking suggestions", shopping, onShopping)
            ControlSwitch("Lead follow-up reminders", followUp, onFollowUp)
            Text("Android requires user-granted roles, permissions and trusted service integrations for call screening, WhatsApp access, bookings and automated actions. These switches currently store UI preferences only.", style = MaterialTheme.typography.bodySmall)
        }
    }

    @Composable
    private fun ControlSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text(label, modifier = Modifier.weight(1f))
            Switch(checked = checked, onCheckedChange = onChange)
        }
    }

    @Composable
    private fun LegendDot(color: Color, label: String) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.size(12.dp).background(color, RoundedCornerShape(3.dp)))
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}
