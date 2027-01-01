package com.shalu.assistant.modules

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Optional ElevenLabs multilingual neural speech with encrypted local credentials.
 * Android TTS remains the offline fallback and uses the system's normal media route.
 */
class NeuralVoiceController(context: Context) {
    private val appContext = context.applicationContext
    private val fallback = TamilEnglishVoiceController(appContext)

    private fun preferences() = runCatching {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            appContext,
            "shalu_neural_voice",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }.getOrNull()

    fun saveCredentials(apiKey: String, voiceId: String): Boolean {
        if (apiKey.isBlank() || !voiceId.matches(Regex("[A-Za-z0-9_-]{5,64}"))) return false
        return runCatching {
            preferences()?.edit()?.putString("api_key", apiKey.trim())
                ?.putString("voice_id", voiceId.trim())?.apply() ?: return false
            true
        }.getOrDefault(false)
    }

    fun hasCredentials(): Boolean {
        val prefs = preferences() ?: return false
        return !prefs.getString("api_key", null).isNullOrBlank() &&
            !prefs.getString("voice_id", null).isNullOrBlank()
    }

    fun clearCredentials() {
        preferences()?.edit()?.remove("api_key")?.remove("voice_id")?.apply()
    }

    suspend fun speak(text: String, tamil: Boolean = false): Boolean {
        if (text.isBlank()) return false
        val prefs = preferences()
        val apiKey = prefs?.getString("api_key", null).orEmpty()
        val voiceId = prefs?.getString("voice_id", null).orEmpty()
        if (apiKey.isBlank() || voiceId.isBlank()) {
            fallback.speak(text, tamil)
            return false
        }

        return try {
            val audioFile = withContext(Dispatchers.IO) {
                val file = File.createTempFile("shalu_neural_", ".mp3", appContext.cacheDir)
                try {
                    val connection = (URL("https://api.elevenlabs.io/v1/text-to-speech/$voiceId")
                        .openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 15_000
                        readTimeout = 45_000
                        doOutput = true
                        setRequestProperty("xi-api-key", apiKey)
                        setRequestProperty("Content-Type", "application/json")
                        setRequestProperty("Accept", "audio/mpeg")
                    }
                    try {
                        val payload = JSONObject()
                            .put("text", text.take(4500))
                            .put("model_id", "eleven_multilingual_v2")
                            .put("voice_settings", JSONObject()
                                .put("stability", 0.48)
                                .put("similarity_boost", 0.78)
                                .put("style", 0.32)
                                .put("use_speaker_boost", true))
                        connection.outputStream.use { it.write(payload.toString().toByteArray(Charsets.UTF_8)) }
                        if (connection.responseCode !in 200..299) {
                            throw IllegalStateException("Neural voice service unavailable (HTTP ${connection.responseCode}).")
                        }
                        connection.inputStream.use { input -> file.outputStream().use(input::copyTo) }
                    } finally {
                        connection.disconnect()
                    }
                    file
                } catch (error: Exception) {
                    file.delete()
                    throw error
                }
            }
            try {
                withContext(Dispatchers.Main) { playAudio(audioFile) }
                true
            } finally {
                audioFile.delete()
            }
        } catch (_: Exception) {
            fallback.speak(text, tamil)
            false
        }
    }

    private suspend fun playAudio(file: File) = suspendCancellableCoroutine<Unit> { continuation ->
        val player = MediaPlayer()
        continuation.invokeOnCancellation {
            runCatching { player.stop() }
            runCatching { player.release() }
        }
        player.setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                .build()
        )
        player.setOnPreparedListener { it.start() }
        player.setOnCompletionListener {
            it.release()
            if (continuation.isActive) continuation.resume(Unit)
        }
        player.setOnErrorListener { mediaPlayer, what, extra ->
            mediaPlayer.release()
            if (continuation.isActive) continuation.resumeWithException(
                IllegalStateException("Neural audio playback failed ($what/$extra).")
            )
            true
        }
        try {
            player.setDataSource(file.absolutePath)
            player.prepareAsync()
        } catch (error: Exception) {
            player.release()
            if (continuation.isActive) continuation.resumeWithException(error)
        }
    }

    fun release() {
        fallback.release()
    }
}
