package com.shalu.assistant.ui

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import com.shalu.assistant.modules.NeuralVoiceController
import kotlinx.coroutines.launch

@Composable
fun NeuralVoiceSettingsCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val controller = remember(context) { NeuralVoiceController(context) }
    var apiKey by remember { mutableStateOf("") }
    var voiceId by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(if (controller.hasCredentials()) "Neural voice credentials are saved securely on this device." else "Offline Android voice is active until you configure a neural voice.") }
    DisposableEffect(controller) { onDispose { controller.release() } }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Natural Female Neural Voice", style = MaterialTheme.typography.titleMedium)
            Text("Optional ElevenLabs multilingual voice. Your API key is stored in Android encrypted preferences, never in the repository. If the service or network is unavailable, SHALU falls back to the installed Android Tamil / English voice.",
                style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(
                apiKey, { apiKey = it }, label = { Text("ElevenLabs API key") },
                visualTransformation = PasswordVisualTransformation(), singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                voiceId, { voiceId = it }, label = { Text("Female voice ID") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            Button(enabled = apiKey.isNotBlank() && voiceId.isNotBlank(), onClick = {
                status = if (controller.saveCredentials(apiKey, voiceId)) {
                    apiKey = ""
                    "Voice settings saved in encrypted device storage."
                } else "Could not save settings. Check the API key and voice ID."
            }, modifier = Modifier.fillMaxWidth()) { Text("Save voice settings securely") }
            OutlinedButton(onClick = {
                controller.clearCredentials()
                apiKey = ""
                voiceId = ""
                status = "Neural voice credentials cleared. Offline voice remains available."
            }, modifier = Modifier.fillMaxWidth()) { Text("Clear saved neural credentials") }
            OutlinedButton(onClick = {
                scope.launch {
                    status = "Testing natural voice…"
                    val neural = controller.speak("வணக்கம் மச்சா! எப்படி இருக்க? நான் ஷாலு, உன்னோட பேச ரெடியா இருக்கேன்.", true)
                    status = if (neural) "Neural voice playback completed." else "Offline fallback played or neural service unavailable."
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Test Tamil female voice") }
            Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        }
    }
}
