package com.shalu.assistant.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.net.URLEncoder

private data class BookingKind(val name: String, val emoji: String, val baseUrl: String, val queryLabel: String)
private val bookingKinds = listOf(
    BookingKind("Bus", "🚌", "https://www.redbus.in/bus-tickets/", "From and to"),
    BookingKind("Movies", "🎬", "https://in.bookmyshow.com/explore/movies", "Movie name"),
    BookingKind("Train", "🚆", "https://www.irctc.co.in/nget/train-search", "From and to"),
    BookingKind("Flight", "✈️", "https://www.makemytrip.com/flight/search", "From and to"),
    BookingKind("Food", "🍔", "https://www.swiggy.com/search?query=", "Food item"),
    BookingKind("Shopping", "🛒", "https://www.amazon.in/s?k=", "Product name")
)

private fun bookingPrefs(context: Context) = runCatching {
    val master = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
    EncryptedSharedPreferences.create(
        context, "shalu_booking_secure",
        master, EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )
}.getOrElse { context.getSharedPreferences("shalu_booking_secure_fallback", Context.MODE_PRIVATE) }

@Composable
fun ShaluBookingAssistantCard() {
    val context = LocalContext.current
    val prefs = remember { bookingPrefs(context) }
    var selected by remember { mutableStateOf<BookingKind?>(null) }
    var settingsOpen by remember { mutableStateOf(false) }
    var webUrl by remember { mutableStateOf<String?>(null) }
    var from by remember { mutableStateOf(prefs.getString("from", "") ?: "") }
    var to by remember { mutableStateOf(prefs.getString("to", "") ?: "") }
    var date by remember { mutableStateOf(prefs.getString("date", "") ?: "") }
    var seat by remember { mutableStateOf(prefs.getString("seat", "Window") ?: "Window") }
    var query by remember { mutableStateOf("") }
    var address by remember { mutableStateOf(prefs.getString("address", "") ?: "") }
    var appChoice by remember { mutableStateOf(prefs.getString("app_${selected?.name}", "") ?: "") }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("⚡ SHALU Booking Assistant", color = Color(0xFF75445D), fontWeight = FontWeight.Bold)
                Text("Tell me what you need — I’ll prepare the search and guide checkout.", color = Color(0xFF8A6D7B), style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = { settingsOpen = true }) { Text("⚙️ Booking Process Settings") }
        }
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            bookingKinds.chunked(3).forEach { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    row.forEach { kind ->
                        Column(Modifier.width(88.dp).clickable {
                            selected = kind
                            query = ""
                            appChoice = prefs.getString("app_${kind.name}", "") ?: ""
                        }, horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(56.dp).background(Brush.linearGradient(listOf(Color(0xFFFFC5D8), Color(0xFFE6D5F6))), CircleShape), contentAlignment = Alignment.Center) {
                                Text(kind.emoji, style = MaterialTheme.typography.headlineSmall)
                            }
                            Text(kind.name, color = Color(0xFF75445D), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    selected?.let { kind ->
        AlertDialog(
            onDismissRequest = { selected = null },
            title = { Text("${kind.emoji} ${kind.name} with Shalu") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("I’ll use your saved details where available. Check everything before continuing.")
                    if (kind.name in listOf("Bus", "Train", "Flight")) {
                        OutlinedTextField(from, { from = it }, label = { Text("From") }, singleLine = true)
                        OutlinedTextField(to, { to = it }, label = { Text("To") }, singleLine = true)
                        OutlinedTextField(date, { date = it }, label = { Text("Travel date (DD-MM-YYYY)") }, singleLine = true)
                        OutlinedTextField(seat, { seat = it }, label = { Text("Preferred seat / class") }, singleLine = true)
                    } else if (kind.name == "Movies") {
                        OutlinedTextField(query, { query = it }, label = { Text("Movie name") }, singleLine = true)
                        OutlinedTextField(date, { date = it }, label = { Text("Date / showtime preference") }, singleLine = true)
                        OutlinedTextField(seat, { seat = it }, label = { Text("Preferred seat") }, singleLine = true)
                    } else {
                        OutlinedTextField(query, { query = it }, label = { Text(if (kind.name == "Food") "Food / restaurant / item" else "Product name") }, singleLine = true)
                        OutlinedTextField(address, { address = it }, label = { Text("Saved delivery address") }, minLines = 2)
                    }
                    Text("Payment and OTP remain under your control.", color = Color(0xFF438A65), style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(onClick = {
                    prefs.edit().putString("from", from).putString("to", to).putString("date", date)
                        .putString("seat", seat).putString("address", address).apply()
                    val term = if (kind.name in listOf("Bus", "Train", "Flight")) "$from $to $date $seat" else "$query $date $seat"
                    val encoded = URLEncoder.encode(term.trim(), "UTF-8")
                    val url = when (kind.name) {
                        "Bus" -> "https://www.redbus.in/bus-tickets/$encoded"
                        "Train" -> "https://www.irctc.co.in/nget/train-search"
                        "Flight" -> "https://www.makemytrip.com/flight/search?itinerary=$encoded"
                        "Movies" -> "https://in.bookmyshow.com/explore/movies"
                        "Food" -> "https://www.swiggy.com/search?query=$encoded"
                        else -> "https://www.amazon.in/s?k=$encoded"
                    }
                    webUrl = url
                    selected = null
                }) { Text("Prepare booking") }
            },
            dismissButton = { TextButton(onClick = { selected = null }) { Text("Cancel") } }
        )
    }

    if (settingsOpen) {
        AlertDialog(
            onDismissRequest = { settingsOpen = false },
            title = { Text("⚙️ Booking Process Settings") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val accessibilityEnabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)?.contains(context.packageName) == true
                    val autofillEnabled = Settings.Secure.getString(context.contentResolver, "autofill_service").orEmpty().isNotBlank()
                    Text("Accessibility: ${if (accessibilityEnabled) "Enabled" else "Not enabled"}")
                    Text("Android Autofill: ${if (autofillEnabled) "Configured" else "Not configured"}")
                    Text("Passenger defaults: ${if (from.isBlank() && to.isBlank()) "Not saved" else "$from → $to"}")
                    Text("Delivery address: ${if (address.isBlank()) "Not saved" else "Saved on this device"}")
                    Text("Preferred seat / class: $seat")
                    Text("Preferred app: default provider links (changeable per category in a future provider-specific integration).", style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(from, { from = it }, label = { Text("Default home / From location") }, singleLine = true)
                    OutlinedTextField(to, { to = it }, label = { Text("Frequent destination") }, singleLine = true)
                    OutlinedTextField(seat, { seat = it }, label = { Text("Preferred seat / class") }, singleLine = true)
                    OutlinedTextField(address, { address = it }, label = { Text("Delivery address") }, minLines = 2)
                }
            },
            confirmButton = {
                Button(onClick = {
                    prefs.edit().putString("from", from).putString("to", to).putString("seat", seat).putString("address", address).apply()
                    settings = false
                }) { Text("Save securely") }
            },
            dismissButton = {
                TextButton(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) { Text("Enable Accessibility") }
            }
        )
    }

    webUrl?.let { url ->
        AlertDialog(
            onDismissRequest = { webUrl = null },
            title = { Text("SHALU checkout assistant") },
            text = {
                Column(Modifier.fillMaxWidth().height(480.dp)) {
                    Text("Review search results and continue on the provider site. SHALU does not submit payment or OTP.", style = MaterialTheme.typography.bodySmall)
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx ->
                            WebView(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                                this.settings.javaScriptEnabled = true
                                this.settings.domStorageEnabled = true
                                webViewClient = WebViewClient()
                                webChromeClient = WebChromeClient()
                                loadUrl(url)
                            }
                        },
                        update = { it.loadUrl(url) }
                    )
                }
            },
            confirmButton = { TextButton(onClick = { webUrl = null }) { Text("Close") } },
            dismissButton = { TextButton(onClick = { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))); webUrl = null }) { Text("Open provider app") } }
        )
    }
}
