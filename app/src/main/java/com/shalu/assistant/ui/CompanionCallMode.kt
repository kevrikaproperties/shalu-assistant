package com.shalu.assistant.ui

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import com.shalu.assistant.data.ChatMessageEntity
import com.shalu.assistant.modules.GeminiChatEngine
import com.shalu.assistant.modules.ShaluConversationMode
import com.shalu.assistant.modules.SpeechInputController
import com.shalu.assistant.modules.NeuralVoiceController
import kotlinx.coroutines.launch

@Composable
fun CompanionCallEntry() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var open by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Tap the call button and speak naturally.") }
    val conversation = remember { mutableStateListOf<ChatMessageEntity>() }
    val speech = remember(context) { SpeechInputController(context) }
    val voice = remember(context) { NeuralVoiceController(context) }
    val engine = remember { GeminiChatEngine() }

    fun beginListening() {
        speech.start(
            "ta-IN",
            onResult = { words ->
                conversation.add(ChatMessageEntity(role = "user", text = words))
                status = "You: $words"
                busy = true
                scope.launch {
                    try {
                        val answer = engine.reply(conversation.toList(), emptyList(), ShaluConversationMode.JUST_US)
                        conversation.add(ChatMessageEntity(role = "assistant", text = answer))
                        status = answer
                        voice.speak(answer, answer.any { it in '\u0B80'..'\u0BFF' })
                    } catch (error: Exception) {
                        status = error.localizedMessage ?: "SHALU could not connect. Please try again."
                    } finally {
                        busy = false
                    }
                }
            },
            onFailure = { status = it },
            onListening = { listening = it }
        )
    }

    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) beginListening() else status = "Microphone permission is needed for Companion Call."
    }

    DisposableEffect(speech, voice) {
        onDispose { speech.release(); voice.release() }
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("SHALU Companion Call", style = MaterialTheme.typography.titleMedium)
            Text("Full-screen voice conversation with hands-free playback. Android voice output uses the installed voice as the offline fallback.",
                style = MaterialTheme.typography.bodySmall)
            Button(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
                Text("☎ Start Companion Call")
            }
        }
    }

    if (open) {
        Dialog(
            onDismissRequest = { open = false; speech.stop() },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Column(
                modifier = Modifier.fillMaxSize().background(
                    Brush.verticalGradient(listOf(Color(0xFFFFF3F7), Color(0xFFECE7FA), Color(0xFFFFF9F3)))
                ).padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { speech.stop(); open = false }) { Text("End call") }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    ShaluAvatar(
                        if (listening) "listening" else if (busy) "thinking" else "happy",
                        modifier = Modifier.size(220.dp),
                        description = "SHALU companion call portrait"
                    )
                    Text("SHALU", style = MaterialTheme.typography.headlineMedium, color = Color(0xFF8F456B))
                    Text(if (busy) "Thinking…" else if (listening) "Listening…" else "Connected • Just Us",
                        style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                        repeat(13) { index ->
                            Box(
                                Modifier.width(4.dp).height(
                                    (if (listening || busy) 12 + (index * 7 % 24) else 7 + (index % 3) * 3).dp
                                ).background(Color(0xFFB85D87), CircleShape)
                            )
                        }
                    }
                    Text(status, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF514650))
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Button(
                        enabled = !busy && !listening,
                        onClick = {
                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                beginListening()
                            } else micPermission.launch(Manifest.permission.RECORD_AUDIO)
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (listening) "Listening…" else "🎙 Tap to speak") }
                    OutlinedButton(onClick = {
                        scope.launch { voice.speak("வணக்கம்! சொல்லு மச்சா, கேட்கிறேன்.", true) }
                    }, modifier = Modifier.fillMaxWidth()) { Text("Play greeting") }
                    Text("Bluetooth playback follows Android's supported media route. Headset microphone selection depends on the phone and speech-recognition service.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
