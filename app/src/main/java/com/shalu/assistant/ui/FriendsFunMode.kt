package com.shalu.assistant.ui

import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.shalu.assistant.modules.NeuralVoiceController
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch

private val friendlyRoasts = listOf(
    "Dei {name}, un confidence-ku thaniya oru plot pottu registration panna vendiyathu pola irukku! 😂",
    "{name}, un plan ellam Google Maps route maari — start nalla irukkum, destination mattum suspense! 🤣",
    "Nee late-ah varradhu habit illa da {name}, adhu un brand identity! ⏰",
    "Unakku advice kudutha, advice-ke mental stress varudhu da {name}! 😄",
    "{name}, un speed paatha tortoise kooda 'bro, konjam fast' nu sollum! 🐢"
)

@Composable
fun FriendsFunMode() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var friend by remember { mutableStateOf("") }
    var roast by remember { mutableStateOf("") }
    var index by remember { mutableIntStateOf(0) }
    val voice = remember(context) { NeuralVoiceController(context) }
    DisposableEffect(voice) { onDispose { voice.release() } }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Friends Fun Mode", style = MaterialTheme.typography.titleMedium)
            Text("Friendly Trichy-style nakkal only — keep it fun, not hurtful.",
                style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(friend, { friend = it }, label = { Text("Friend name (optional)") },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            Button(onClick = {
                val name = friend.trim().ifBlank { "macha" }
                roast = friendlyRoasts[index % friendlyRoasts.size].replace("{name}", name)
                index++
            }, modifier = Modifier.fillMaxWidth()) { Text("😂 Generate friendly roast") }
            if (roast.isNotBlank()) {
                Text(roast, style = MaterialTheme.typography.bodyLarge)
                OutlinedButton(onClick = {
                    scope.launch { voice.speak(roast, roast.any { it in '\u0B80'..'\u0BFF' }) }
                }, modifier = Modifier.fillMaxWidth()) { Text("🔊 Speak roast") }
                OutlinedButton(onClick = {
                    val send = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, roast)
                    }
                    context.startActivity(Intent.createChooser(send, "Share fun roast"))
                }, modifier = Modifier.fillMaxWidth()) { Text("Share on WhatsApp / apps") }
            }
        }
    }
}
