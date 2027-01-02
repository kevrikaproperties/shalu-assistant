package com.shalu.assistant.ui

import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import android.content.Context
import java.util.Locale

@Composable
fun B1ToolsPanel() {
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var translated by remember { mutableStateOf("") }
    var dictionary by remember { mutableStateOf("") }
    val words = remember { mapOf("macha" to "buddy / bro", "semma" to "awesome / excellent", "sappa" to "boring / disappointing", "vera level" to "next level", "paravala" to "it's okay / not bad", "paathukalam" to "we'll see / take care of it", "seekiram" to "quickly / soon", "nalla irukku" to "it's good", "enna panra" to "what are you doing?", "seri" to "okay / fine", "kandippa" to "definitely", "romba" to "very / a lot", "konjam" to "a little", "varren" to "I'm coming", "saptiya" to "have you eaten?") }
    Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Quick message helper", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(text, { text = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Draft a message") }, minLines = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = text.isNotBlank(), onClick = { translated = text.trim() }) { Text("Polish draft") }
            OutlinedButton(enabled = (translated.ifBlank { text }).isNotBlank(), onClick = {
                val share = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, translated.ifBlank { text }) }
                context.startActivity(Intent.createChooser(share, "Share message"))
            }) { Text("Share") }
        }
        if (translated.isNotBlank()) Text(translated)
        Divider()
        Text("Offline Tanglish dictionary", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(dictionary, { dictionary = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Try: macha, semma, paravala…") })
        val found = words[dictionary.trim().lowercase()]
        if (found != null) Text(found, color = MaterialTheme.colorScheme.primary)
        else if (dictionary.isNotBlank()) Text("No offline entry yet. Try a common phrase from the examples.", style = MaterialTheme.typography.bodySmall)
        Text("Dictionary is stored in the app code and works offline. For full Tamil/Tanglish translation, use the AI Translator above (internet required).", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun B1DailyPanel() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("shalu_b1_daily", Context.MODE_PRIVATE) }
    var mood by remember { mutableStateOf(prefs.getString("mood", "") ?: "") }
    var expense by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var total by remember { mutableStateOf(prefs.getFloat("expense_total", 0f).toString()) }
    val routines = listOf("Morning check-in", "Hydration", "Stretch / break", "Night wind-down")
    val checked = remember { mutableStateMapOf<String, Boolean>() }
    routines.forEach { if (checked[it] == null) checked[it] = prefs.getBoolean("routine_" + it, false) }
    val entries = remember { mutableStateListOf<String>().apply { addAll(prefs.getStringSet("expenses", emptySet())?.toList().orEmpty()) } }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Daily care & mood", style = MaterialTheme.typography.titleMedium)
        routines.forEach { label ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = checked[label] == true, onCheckedChange = {
                    checked[label] = it
                    prefs.edit().putBoolean("routine_" + label, it).apply()
                })
                Text(label)
            }
        }
        OutlinedTextField(mood, { mood = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Mood check-in") })
        Button(enabled = mood.isNotBlank(), onClick = {
            prefs.edit().putString("mood", mood.trim()).putString("mood_time", System.currentTimeMillis().toString()).apply()
            status = "Mood saved on this device."
        }) { Text("Save mood") }
        Divider()
        Text("Personal expense tracker", style = MaterialTheme.typography.titleMedium)
        OutlinedTextField(expense, { expense = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Expense / category") })
        OutlinedTextField(amount, { amount = it.filter { c -> c.isDigit() || c == '.' }.take(10) }, modifier = Modifier.fillMaxWidth(), label = { Text("Amount (₹)") })
        Button(enabled = expense.isNotBlank() && (amount.toDoubleOrNull() ?: 0.0) > 0, onClick = {
            val value = amount.toDouble()
            val row = expense.trim() + " • ₹" + "%.2f".format(value)
            entries.add(0, row)
            val sum = entries.sumOf { it.substringAfter("₹", "0").toDoubleOrNull() ?: 0.0 }
            prefs.edit().putStringSet("expenses", entries.toSet()).putFloat("expense_total", sum.toFloat()).apply()
            total = sum.toString(); expense = ""; amount = ""; status = "Expense saved locally."
        }) { Text("Add expense") }
        Text("Recorded total: ₹" + total)
        entries.take(5).forEach { Text("• " + it, style = MaterialTheme.typography.bodySmall) }
        if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.primary)
        Text("Care check-ins, mood and expenses are saved locally on this device. This quick tracker is not a bank account sync.", style = MaterialTheme.typography.bodySmall)
    }
}

object B1Appearance {
    var themeName by mutableStateOf("Velvet Rose")
    var bubbleStyle by mutableStateOf("Soft Pill")
    fun load(context: Context) {
        val p = context.getSharedPreferences("shalu_b1_appearance", Context.MODE_PRIVATE)
        themeName = p.getString("theme", "Velvet Rose") ?: "Velvet Rose"
        bubbleStyle = p.getString("bubble", "Soft Pill") ?: "Soft Pill"
    }
    fun selectTheme(context: Context, value: String) {
        themeName = value
        context.getSharedPreferences("shalu_b1_appearance", Context.MODE_PRIVATE).edit().putString("theme", value).apply()
    }
    fun selectBubble(context: Context, value: String) {
        bubbleStyle = value
        context.getSharedPreferences("shalu_b1_appearance", Context.MODE_PRIVATE).edit().putString("bubble", value).apply()
    }
}

@Composable
fun B1CompanionPanel() {
    val context = LocalContext.current
    LaunchedEffect(Unit) { B1Appearance.load(context) }
    val themes = listOf("Velvet Rose", "Twilight Lavender", "Golden Sunset", "Soft Moonlight")
    val bubbles = listOf("Soft Pill", "Glass Card", "Classic Minimal")
    val expressions = listOf("happy", "wave", "love", "laugh", "sad", "sleepy", "thinking", "surprised", "wink", "shy", "excited", "calm", "comfort", "curious", "proud", "playful")
    val faces = listOf("😊","👋","🥰","😂","😢","😴","🤔","😮","😉","☺️","🤩","😌","🫂","🧐","😎","😜")
    val moodPrefs = remember { context.getSharedPreferences("shalu_mood", Context.MODE_PRIVATE) }
    var selected by remember { mutableIntStateOf(moodPrefs.getInt("selected_mood", 0).coerceIn(0, 15)) }
    var callScript by remember { mutableStateOf("Hi, naan Shalu. Sollunga, enna pesalaam?") }
    var callStatus by remember { mutableStateOf("Voice helper is foreground-only. Speech recognition opens Android's recognizer.") }
    var fullCall by remember { mutableStateOf(false) }
    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) { callScript = spoken; callStatus = "Speech captured. You can read it aloud below." }
    }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        val engine = TextToSpeech(context) { }
        tts = engine
        onDispose { engine.stop(); engine.shutdown(); tts = null }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Personalise SHALU", style = MaterialTheme.typography.titleMedium)
        Text("Themes")
        themes.forEach { name -> FilterChip(selected = B1Appearance.themeName == name, onClick = { B1Appearance.selectTheme(context, name) }, label = { Text(name) }) }
        Text("Chat bubble style")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            bubbles.forEach { name -> FilterChip(selected = B1Appearance.bubbleStyle == name, onClick = { B1Appearance.selectBubble(context, name) }, label = { Text(name) }) }
        }
        Divider()
        Text("16 mood states • original portrait with live mood indicator")
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            faces.forEachIndexed { i, face ->
                FilterChip(selected = selected == i, onClick = { selected = i; moodPrefs.edit().putInt("selected_mood", i).apply() }, label = { Text(face) })
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ShaluAvatar(expressions[selected], Modifier.size(76.dp))
            Text(faces[selected] + " " + expressions[selected].replaceFirstChar { it.uppercase() })
        }
        Divider()
        Text("SHALU voice helper", style = MaterialTheme.typography.titleMedium)
        Button(onClick = { fullCall = true }, modifier = Modifier.fillMaxWidth()) { Text("Open full-screen SHALU voice call") }
        if (fullCall) Dialog(onDismissRequest = { fullCall = false }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(24.dp))
                    ShaluAvatar("listening", Modifier.size(180.dp))
                    Text("SHALU • Voice Call", style = MaterialTheme.typography.headlineMedium)
                    Text("Foreground voice session • Android Speech Recognizer + Text-to-Speech", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(callScript, { callScript = it }, modifier = Modifier.fillMaxWidth().weight(1f), label = { Text("Conversation / dictated text") })
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = { tts?.language = if (callScript.any { it.code in 0x0B80..0x0BFF }) Locale("ta", "IN") else Locale("en", "IN"); tts?.speak(callScript, TextToSpeech.QUEUE_FLUSH, null, "shalu_call_screen") }) { Text("Speak") }
                        OutlinedButton(onClick = { val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply { putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM); putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ta-IN") }; runCatching { speechLauncher.launch(intent) }.onFailure { callStatus = "Recognizer unavailable." } }) { Text("Dictate") }
                        OutlinedButton(onClick = { fullCall = false }) { Text("End") }
                    }
                    Text(callStatus, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        OutlinedTextField(callScript, { callScript = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Call script / speech text") }, minLines = 2)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ta-IN")
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to SHALU")
                }
                runCatching { speechLauncher.launch(intent) }.onFailure { callStatus = "Speech recognition is unavailable on this device." }
            }) { Text("🎙 Dictate") }
            Button(enabled = callScript.isNotBlank(), onClick = {
                tts?.language = if (callScript.any { it in '\u0B80'..'\u0BFF' }) Locale("ta", "IN") else Locale("en", "IN")
                tts?.speak(callScript, TextToSpeech.QUEUE_FLUSH, null, "shalu_b1_voice")
                callStatus = "Speaking with Android TTS."
            }) { Text("🔊 Speak") }
        }
        Text(callStatus, style = MaterialTheme.typography.bodySmall)
        Text("Outbound call helper")
        var phone by remember { mutableStateOf("") }
        OutlinedTextField(phone, { phone = it.filter { c -> c.isDigit() || c == '+' }.take(16) }, modifier = Modifier.fillMaxWidth(), label = { Text("Phone number") })
        Button(enabled = phone.length >= 5, onClick = {
            runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(phone)))) }
                .onFailure { callStatus = "Could not open the phone dialer." }
        }) { Text("Open dialer (you confirm the call)") }
        Text("No background microphone, automatic answer or hidden calling. Android controls permissions and call confirmation.", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
fun B1CrmTools() {
    val context = LocalContext.current
    var area by remember { mutableStateOf("1200") }
    var rate by remember { mutableStateOf("500") }
    var registration by remember { mutableStateOf("8") }
    var clientPhone by remember { mutableStateOf("") }
    var clientName by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("Vanakkam, thank you for your interest in Kevrika Properties. Shall we arrange a site visit?") }
    val stages = listOf("New", "Contacted", "Site Visit", "Negotiation", "Closed")
    var stage by remember { mutableStateOf("New") }
    val base = (area.toDoubleOrNull() ?: 0.0) * (rate.toDoubleOrNull() ?: 0.0)
    val total = base * (1 + (registration.toDoubleOrNull() ?: 0.0) / 100.0)
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Kevrika Properties • Trichy", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text("Lead pipeline quick actions")
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            stages.forEach { item -> FilterChip(selected = stage == item, onClick = { stage = item }, label = { Text(item) }) }
        }
        OutlinedTextField(clientName, { clientName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Client name") })
        OutlinedTextField(clientPhone, { clientPhone = it.filter { c -> c.isDigit() || c == '+' }.take(16) }, modifier = Modifier.fillMaxWidth(), label = { Text("Client phone") })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = clientPhone.length >= 5, onClick = {
                runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(clientPhone)))) }
            }) { Text("Call") }
            OutlinedButton(enabled = clientPhone.length >= 5, onClick = {
                val uri = Uri.parse("https://wa.me/" + clientPhone.filter { it.isDigit() })
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
            }) { Text("WhatsApp") }
        }
        Text("Current lead stage: " + stage, style = MaterialTheme.typography.bodySmall)
        Divider()
        Text("Plot price & estimated registration")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(area, { area = it.filter { c -> c.isDigit() || c == '.' } }, modifier = Modifier.weight(1f), label = { Text("Sq.ft") })
            OutlinedTextField(rate, { rate = it.filter { c -> c.isDigit() || c == '.' } }, modifier = Modifier.weight(1f), label = { Text("₹ / sq.ft") })
        }
        OutlinedTextField(registration, { registration = it.filter { c -> c.isDigit() || c == '.' } }, modifier = Modifier.fillMaxWidth(), label = { Text("Registration estimate (%)") })
        Text("Plot value: ₹" + "%.2f".format(base))
        Text("Estimated total: ₹" + "%.2f".format(total), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
        Divider()
        Text("Work message drafter")
        OutlinedTextField(message, { message = it }, modifier = Modifier.fillMaxWidth(), minLines = 3)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { message = "வணக்கம், Kevrika Properties சார்பாக தொடர்பு கொள்கிறோம். தள பார்வைக்கு உங்களுக்கு ஏற்ற நேரத்தை தெரிவிக்கவும்." }) { Text("Tamil") }
            OutlinedButton(onClick = { message = "Vanakkam! Kevrika Properties-la irundhu pesuren. Site visit-ku ungalukku convenient-aana time sollunga." }) { Text("Tanglish") }
            OutlinedButton(onClick = { message = "Hello, this is Kevrika Properties. Please share a convenient time for your site visit." }) { Text("English") }
        }
        OutlinedButton(onClick = {
            val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, message) }
            context.startActivity(Intent.createChooser(send, "Share work message"))
        }) { Text("Share work message") }
        Text("Trichy corridor reference: Trichy–Chennai NH45 • Siruganur • Tiruppattur • Peramangalam • Vayalur • Thuraiyur road. Verify current project availability, approvals and rates before quoting.", style = MaterialTheme.typography.bodySmall)
        Text("Lead details entered here are a quick-action form; the existing Kevrika CRM workspace below is the saved lead register and sync path.", style = MaterialTheme.typography.bodySmall)
    }
}
