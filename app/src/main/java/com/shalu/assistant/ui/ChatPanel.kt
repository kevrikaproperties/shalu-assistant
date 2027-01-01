package com.shalu.assistant.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.shalu.assistant.R
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.shalu.assistant.data.ChatMessageEntity
import com.shalu.assistant.data.ChatRepository
import com.shalu.assistant.modules.SpeechInputController
import com.shalu.assistant.modules.ShaluConversationMode
import kotlinx.coroutines.launch

@Composable
fun ChatPanel(userId: String) {
    val context = LocalContext.current
    val repository = remember { ChatRepository(context) }
    val scope = rememberCoroutineScope()
    val messages by repository.observeMessages().collectAsState(initial = emptyList())
    val memories by repository.observeMemories().collectAsState(initial = emptyList())
    var draft by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Tamil • Tanglish • English") }
    var busy by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    val reactions = remember { mutableStateMapOf<String, String>() }
    var speechLanguage by remember { mutableStateOf("ta-IN") }
    var conversationMode by remember { mutableStateOf(ShaluConversationMode.JUST_US) }
    val speech = remember(context) { SpeechInputController(context) }
    val microphonePermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            speech?.start(
                speechLanguage,
                onResult = { recognized -> draft = listOf(draft, recognized).filter { it.isNotBlank() }.joinToString(" ") },
                onFailure = { status = it },
                onListening = { listening = it }
            )
        } else {
            status = "Microphone permission was not granted."
        }
    }

    LaunchedEffect(userId) {
        if (userId.isNotBlank()) {
            repository.restoreMemories(userId)?.let { status = it }
        }
    }
    DisposableEffect(speech) {
        onDispose { speech?.release() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Image(painter = painterResource(R.drawable.ic_shalu_launcher), contentDescription = "SHALU avatar", modifier = Modifier.size(48.dp))
            Column {
                Text("SHALU", style = MaterialTheme.typography.titleLarge)
                Text("Talk naturally • Tamil • Tanglish • English", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            androidx.compose.material3.FilterChip(
                selected = conversationMode == ShaluConversationMode.JUST_US,
                onClick = { conversationMode = ShaluConversationMode.JUST_US },
                label = { Text("💗 Just Us") }
            )
            androidx.compose.material3.FilterChip(
                selected = conversationMode == ShaluConversationMode.WORK,
                onClick = { conversationMode = ShaluConversationMode.WORK },
                label = { Text("💼 Work / CRM") }
            )
        }
        Text(if(conversationMode == ShaluConversationMode.WORK) "Professional business assistant mode." else "Everyday Trichy Tamil / Tanglish companion mode.",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.secondary)
        Text("Ask a question or give a task. I’m listening.", style = MaterialTheme.typography.bodyMedium)
        LazyColumn(
            modifier = Modifier.fillMaxWidth().height(260.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Text("Vanakkam! Start chatting in Tamil, Tanglish or English.")
                }
            }
            items(messages, key = { it.id }) { message ->
                ChatBubble(message, reaction = reactions[message.id], onReact = { emoji ->
                    if (reactions[message.id] == emoji) reactions.remove(message.id) else reactions[message.id] = emoji
                })
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("🌸", "🫂", "🥰", "😂", "❤️", "😴", "✨").forEach { sticker ->
                androidx.compose.material3.AssistChip(
                    onClick = { draft = (draft + " " + sticker).trim() },
                    label = { Text(sticker) }
                )
            }
        }
        OutlinedTextField(
            value = draft,
            onValueChange = { draft = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Message SHALU") },
            minLines = 2,
            maxLines = 4
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                enabled = draft.isNotBlank() && !busy && userId.isNotBlank(),
                onClick = {
                    val textToSend = draft.trim()
                    draft = ""
                    busy = true
                    status = "SHALU is thinking…"
                    scope.launch {
                        try {
                            val result = repository.send(userId, textToSend, conversationMode)
                            status = result.syncWarning ?: "Reply received."
                        } catch (error: Exception) {
                            status = error.localizedMessage ?: "Could not get an AI response."
                        } finally {
                            busy = false
                        }
                    }
                }
            ) { Text(if (busy) "Thinking…" else "Send") }
            OutlinedButton(
                enabled = !listening && !busy,
                onClick = {
                    speechLanguage = "ta-IN"
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED) {
                        speech?.start("ta-IN",
                            onResult = { draft = listOf(draft, it).filter { part -> part.isNotBlank() }.joinToString(" ") },
                            onFailure = { status = it },
                            onListening = { listening = it })
                    } else microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                }
            ) { Text(if (listening) "Listening…" else "🎙 தமிழ்") }
            OutlinedButton(
                enabled = !listening && !busy,
                onClick = {
                    speechLanguage = "en-IN"
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                        PackageManager.PERMISSION_GRANTED) {
                        speech?.start("en-IN",
                            onResult = { draft = listOf(draft, it).filter { part -> part.isNotBlank() }.joinToString(" ") },
                            onFailure = { status = it },
                            onListening = { listening = it })
                    } else microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
                }
            ) { Text("🎙 English") }
        }
        Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
        Text("Saved memories: ${memories.size}. Use “Remember that …”, “What do you remember?” or “Forget …”.",
            style = MaterialTheme.typography.bodySmall)
        Text("Memory is saved only when you explicitly ask. Chat history and memories stay local first and sync to your signed-in Firebase profile when permitted.",
            style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun ChatBubble(message: ChatMessageEntity, reaction: String?, onReact: (String) -> Unit) {
    val isUser = message.role == "user"
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = androidx.compose.material3.CardDefaults.cardColors(
            containerColor = if (isUser) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(Modifier.padding(10.dp)) {
            Text(if (isUser) "You" else "SHALU", style = MaterialTheme.typography.labelMedium)
            Spacer(Modifier.height(3.dp))
            Text(message.text, style = MaterialTheme.typography.bodyMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                listOf("❤️", "😂", "👍", "🥰", "😮").forEach { emoji ->
                    androidx.compose.material3.TextButton(
                        onClick = { onReact(emoji) },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 5.dp, vertical = 0.dp)
                    ) {
                        Text(if (reaction == emoji) "$emoji ✓" else emoji)
                    }
                }
            }
        }
    }
}
