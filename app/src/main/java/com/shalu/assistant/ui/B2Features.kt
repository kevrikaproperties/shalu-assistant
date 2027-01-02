package com.shalu.assistant.ui

import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.shalu.assistant.data.ReminderRepository
import com.shalu.assistant.modules.VoiceDialer
import com.shalu.assistant.reminders.ReminderScheduler
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

private fun foodAdvice(item: String, allowed: String, avoid: String): String {
    val query = item.trim().lowercase()
    val blocked = avoid.lines().map { it.trim().lowercase() }.filter { it.isNotBlank() }
    val permitted = allowed.lines().map { it.trim().lowercase() }.filter { it.isNotBlank() }
    val bad = blocked.firstOrNull { query.contains(it) || it.contains(query) }
    val good = permitted.firstOrNull { query.contains(it) || it.contains(query) }
    return when {
        query.isBlank() -> "Chellam, enna saapda pora nu sollu. Naan check panren. ❤️"
        bad != null -> "Hey chellam ❤️ '$item' unga avoid list-la irukku. Innaiku skip pannitu, healthy option eduthukalama?"
        good != null -> "Super chellam! ❤️ '$item' unga allowed list-la irukku. Portion balance-ah vechukko."
        else -> "Chellam, '$item' list-la mention pannala. Ingredients and portion check pannitu decide pannalaam. ❤️"
    }
}

@Composable
fun B2FoodDietCoachCard() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("shalu_b2_diet", Context.MODE_PRIVATE) }
    val repo = remember(context) { ReminderRepository(context) }
    val scope = rememberCoroutineScope()
    var allowed by remember { mutableStateOf(prefs.getString("allowed", "Protein\nVegetables\nHome food\nFruit") ?: "") }
    var avoid by remember { mutableStateOf(prefs.getString("avoid", "Junk food\nOily snacks\nSweets\nSoft drinks\nLate-night snacks") ?: "") }
    var meal by remember { mutableStateOf("") }
    var reply by remember { mutableStateOf("") }
    var water by remember { mutableIntStateOf(prefs.getInt("water_glasses", 0)) }
    var streak by remember { mutableIntStateOf(prefs.getInt("diet_streak", 0)) }
    var breakfast by remember { mutableStateOf(prefs.getString("breakfast_time", "08:00") ?: "08:00") }
    var lunch by remember { mutableStateOf(prefs.getString("lunch_time", "13:00") ?: "13:00") }
    var snack by remember { mutableStateOf(prefs.getString("snack_time", "17:00") ?: "17:00") }
    var dinner by remember { mutableStateOf(prefs.getString("dinner_time", "20:00") ?: "20:00") }
    var waterTime by remember { mutableStateOf(prefs.getString("water_time", "10:00") ?: "10:00") }
    var status by remember { mutableStateOf("") }
    val logs = remember { mutableStateListOf<String>().apply {
        addAll(prefs.getStringSet("meal_logs", emptySet())?.toList().orEmpty().sortedDescending())
    } }
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Food Control & Diet Coach", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text("Chellama care • Your personal food preferences stay on this device.", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(allowed, { allowed = it }, modifier = Modifier.fillMaxWidth(), label = { Text("CAN EAT • one item per line") }, minLines = 3)
            OutlinedTextField(avoid, { avoid = it }, modifier = Modifier.fillMaxWidth(), label = { Text("MUST AVOID • one item per line") }, minLines = 3)
            Button(onClick = {
                prefs.edit().putString("allowed", allowed).putString("avoid", avoid).apply()
                status = "Your food lists are saved on this phone."
            }, modifier = Modifier.fillMaxWidth()) { Text("Save food lists") }
            Divider()
            Text("Quick meal check", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(meal, { meal = it }, modifier = Modifier.fillMaxWidth(), label = { Text("What are you going to eat? e.g. biryani, parotta, tea") })
            Button(enabled = meal.isNotBlank(), onClick = {
                reply = foodAdvice(meal, allowed, avoid)
                val row = System.currentTimeMillis().toString() + " • " + meal.trim() + " — " + reply
                logs.add(0, row)
                prefs.edit().putStringSet("meal_logs", logs.take(40).toSet()).apply()
            }, modifier = Modifier.fillMaxWidth()) { Text("Check my meal ❤️") }
            if (reply.isNotBlank()) Text(reply, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
            Divider()
            Text("Water check-in", style = MaterialTheme.typography.titleMedium)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("$water glasses today", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = {
                    water = (water + 1).coerceAtMost(30)
                    prefs.edit().putInt("water_glasses", water).apply()
                }) { Text("＋ Water") }
            }
            LinearProgressIndicator(progress = { (water / 8f).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            Text("Daily meal & water reminder times", style = MaterialTheme.typography.titleMedium)
            OutlinedTextField(breakfast, { breakfast = it }, label = { Text("Breakfast (HH:MM)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(lunch, { lunch = it }, label = { Text("Lunch (HH:MM)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(snack, { snack = it }, label = { Text("Evening snack (HH:MM)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(dinner, { dinner = it }, label = { Text("Dinner (HH:MM)") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(waterTime, { waterTime = it }, label = { Text("Water check-in (HH:MM)") }, modifier = Modifier.fillMaxWidth())
            Button(onClick = {
                val slots = listOf("Breakfast" to breakfast, "Lunch" to lunch, "Evening snack" to snack, "Dinner" to dinner, "Water check-in" to waterTime)
                val invalid = slots.firstOrNull { runCatching { val p = it.second.split(":"); p.size != 2 || p[0].toInt() !in 0..23 || p[1].toInt() !in 0..59 }.getOrDefault(true) }
                if (invalid != null) {
                    status = "Please enter " + invalid.first + " time as HH:MM (24-hour format)."
                } else {
                    prefs.edit().putString("breakfast_time", breakfast).putString("lunch_time", lunch)
                        .putString("snack_time", snack).putString("dinner_time", dinner).putString("water_time", waterTime).apply()
                    scope.launch {
                        slots.forEach { (label, value) ->
                            val parts = value.split(":")
                            val cal = Calendar.getInstance().apply {
                                set(Calendar.HOUR_OF_DAY, parts[0].toInt())
                                set(Calendar.MINUTE, parts[1].toInt())
                                set(Calendar.SECOND, 0)
                                set(Calendar.MILLISECOND, 0)
                                if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
                            }
                            val id = repo.add("SHALU check-in: $label", cal.timeInMillis, dailyRepeat = true)
                            ReminderScheduler.schedule(context, id, "SHALU check-in: $label", cal.timeInMillis, true)
                        }
                        status = "Daily check-ins scheduled. Android notification and exact-alarm permissions may affect delivery."
                    }
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Save daily check-ins") }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Diet-followed streak: $streak days", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.weight(1f))
                OutlinedButton(onClick = {
                    streak += 1
                    prefs.edit().putInt("diet_streak", streak).apply()
                    status = "Super! Diet-followed day saved. Keep going, chellam. ❤️"
                }) { Text("Diet followed") }
            }
            if (logs.isNotEmpty()) {
                Text("Recent food checks", style = MaterialTheme.typography.titleMedium)
                logs.take(4).forEach { Text(it.substringAfter(" • "), style = MaterialTheme.typography.bodySmall) }
            }
            if (status.isNotBlank()) Text(status, color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
fun VoiceControlSuite(onNavigate: (String) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("shalu_b2_diet", Context.MODE_PRIVATE) }
    val scope = rememberCoroutineScope()
    val repo = remember(context) { ReminderRepository(context) }
    var transcript by remember { mutableStateOf("") }
    var response by remember { mutableStateOf("Tap the mic and say a SHALU command in Tamil, Tanglish or English.") }
    var pendingCall by remember { mutableStateOf("") }
    var callDialog by remember { mutableStateOf(false) }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        val engine = TextToSpeech(context) { }
        tts = engine
        onDispose { engine.stop(); engine.shutdown(); tts = null }
    }
    fun speak(message: String) {
        response = message
        val tamil = message.any { it in '\u0B80'..'\u0BFF' }
        tts?.language = if (tamil) Locale("ta", "IN") else Locale("en", "IN")
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "shalu_voice_command")
    }
    fun route(command: String) {
        val text = command.trim()
        val lower = text.lowercase()
        val call = Regex("(?i)^shalu\\s+call\\s+(.+)$").find(text)?.groupValues?.get(1)
        if (!call.isNullOrBlank()) {
            pendingCall = call.trim()
            callDialog = true
            speak("Chellam, dialer open panna confirm pannunga. Number or contact: $pendingCall")
            return
        }
        val food = Regex("(?i)^shalu\\s+food\\s+check\\s+(.+)$").find(text)?.groupValues?.get(1)
            ?: Regex("(?i)^naan\\s+(.+?)\\s+sapdalama\\??$").find(text)?.groupValues?.get(1)
        if (!food.isNullOrBlank()) {
            val advice = foodAdvice(food, prefs.getString("allowed", "Protein\nVegetables\nHome food") ?: "", prefs.getString("avoid", "Junk food\nOily snacks\nSweets\nSoft drinks\nLate-night snacks") ?: "")
            speak(advice)
            return
        }
        if (lower.contains("shalu kalai mode")) {
            context.getSharedPreferences("shalu_b2_voice", Context.MODE_PRIVATE).edit().putBoolean("kalai_mode", true).apply()
            speak("Adei macha! Un confidence Trichy Rockfort madhiri height-u; aana alarm adicha udane snooze panra speed vera level! 😂")
            return
        }
        val reminder = Regex("(?i)^shalu\\s+reminder\\s+(.+)$").find(text)?.groupValues?.get(1)
        if (!reminder.isNullOrBlank()) {
            scope.launch {
                val due = System.currentTimeMillis() + 60L * 60L * 1000L
                val id = repo.add(reminder.trim(), due)
                ReminderScheduler.schedule(context, id, reminder.trim(), due, false)
                speak("Chellam, reminder save panniten. One hour-la remind panren.")
            }
            return
        }
        val expense = Regex("(?i)^shalu\\s+expense\\s+([0-9]+(?:\\.[0-9]{1,2})?)\\s+(.+)$").find(text)
        if (expense != null) {
            val amount = expense.groupValues[1].toDoubleOrNull() ?: 0.0
            val note = expense.groupValues[2].trim()
            val store = context.getSharedPreferences("shalu_b1_daily", Context.MODE_PRIVATE)
            val rows = store.getStringSet("expenses", emptySet())?.toMutableSet() ?: mutableSetOf()
            rows.add("$note • ₹$amount")
            store.edit().putStringSet("expenses", rows).apply()
            speak("Expense ₹$amount, $note, save panniten chellam.")
            return
        }
        val nav = Regex("(?i)^shalu\\s+navigate\\s+(.+)$").find(text)?.groupValues?.get(1)
        if (!nav.isNullOrBlank()) {
            val target = nav.trim()
            onNavigate(target)
            speak("Seri chellam, $target open panren.")
            return
        }
        speak("Chellam, command puriyala. Shalu call, food check, kalai mode, reminder, expense, navigate nu sollunga.")
    }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!heard.isNullOrBlank()) {
            transcript = heard
            route(heard)
        } else speak("Kekka mudiyala chellam. Innum oru thadavai sollu.")
    }
    Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Full Voice Control Suite", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
            Text("Tamil • Tanglish • English • Foreground voice commands")
            OutlinedTextField(transcript, { transcript = it }, modifier = Modifier.fillMaxWidth(), label = { Text("Recognised command") })
            Button(onClick = {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ta-IN")
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ta-IN")
                    putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak a SHALU command")
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                runCatching { speech.launch(intent) }.onFailure { speak("Speech recognition available illa. Android speech service check pannunga.") }
            }, modifier = Modifier.fillMaxWidth()) { Text("🎙 Tap to speak") }
            Text(response, color = MaterialTheme.colorScheme.secondary)
            Text("Commands: Shalu call 9876543210 • Shalu food check parotta • naan biryani sapdalama? • Shalu kalai mode • Shalu reminder [text] • Shalu expense 250 snacks • Shalu navigate Daily", style = MaterialTheme.typography.bodySmall)
        }
    }
    if (callDialog) {
        AlertDialog(
            onDismissRequest = { callDialog = false },
            title = { Text("Confirm dial request") },
            text = { Text("Open Android dialler for: $pendingCall? You will review and place the call yourself.") },
            confirmButton = {
                TextButton(onClick = {
                    callDialog = false
                    val activity = context as? android.app.Activity
                    if (activity != null && pendingCall.any { it.isLetter() }) {
                        VoiceDialer.handle(activity, "call $pendingCall")
                    } else {
                        val number = pendingCall.filter { it.isDigit() || it == '+' }
                        if (number.length >= 5) runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + Uri.encode(number)))) }
                        else speak("Chellam, valid phone number sollunga.")
                    }
                }) { Text("Open dialler") }
            },
            dismissButton = { TextButton(onClick = { callDialog = false }) { Text("Cancel") } }
        )
    }
}
