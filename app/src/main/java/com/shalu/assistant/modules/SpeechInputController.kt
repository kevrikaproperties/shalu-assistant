package com.shalu.assistant.modules

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

class SpeechInputController(context: Context) {
    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null
    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private var bluetoothRouter: BluetoothAudioRouter? = null
    @Volatile private var delivered = false

    fun start(
        languageTag: String,
        onResult: (String) -> Unit,
        onFailure: (String) -> Unit,
        onListening: (Boolean) -> Unit,
        onPartialResult: (String) -> Unit = {}
    ) {
        if (appContext.checkSelfPermission(android.Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) { onFailure("Microphone permission is required."); return }
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            onFailure("Speech recognition is not available on this device.")
            return
        }
        delivered = false
        bluetoothRouter = BluetoothAudioRouter(appContext).also { it.connectForCommunication() }
        runCatching {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        }
        val activeRecognizer = recognizer ?: runCatching {
            SpeechRecognizer.createSpeechRecognizer(appContext)
        }.getOrElse { error ->
            onFailure(error.localizedMessage ?: "Could not initialize speech recognition.")
            return
        }.also { recognizer = it }

        activeRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) { onListening(true) }
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() { onListening(false) }
            override fun onError(error: Int) {
                onListening(false)
                if (!delivered) onFailure(errorMessage(error))
            }
            override fun onResults(results: Bundle?) {
                onListening(false)
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (text.isNotBlank() && !delivered) { delivered = true; onResult(text) }
                else if (!delivered) onFailure("I couldn't hear any words. Try again.")
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (text.isNotBlank() && !delivered) onPartialResult(text)
            }
            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2800L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1000L)
        }
        try { activeRecognizer.startListening(intent) }
        catch (error: Exception) {
            onListening(false)
            onFailure(error.localizedMessage ?: "Could not start speech recognition.")
        }
    }

    fun stop() { runCatching { recognizer?.stopListening() } }

    fun release() {
        recognizer?.let { instance -> runCatching { instance.cancel() }; runCatching { instance.destroy() } }
        recognizer = null
        bluetoothRouter?.release()
        bluetoothRouter = null
        runCatching { audioManager.mode = AudioManager.MODE_NORMAL }
    }

    private fun errorMessage(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error. Check your microphone."
        SpeechRecognizer.ERROR_CLIENT -> "Speech recognition was interrupted. Try again."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech recognition needs a working network connection."
        SpeechRecognizer.ERROR_NO_MATCH -> "No speech detected. Try again."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech recognition is busy. Try again in a moment."
        SpeechRecognizer.ERROR_SERVER -> "Speech recognition service is unavailable right now."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I didn't hear anything. Try again."
        else -> "Speech recognition failed (code $code)."
    }
}
