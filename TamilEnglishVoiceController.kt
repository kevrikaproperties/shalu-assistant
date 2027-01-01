package com.shalu.assistant.modules

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

enum class AssistantLocale(val bcp47: String, val label: String) {
    TAMIL_INDIA("ta-IN", "Tamil (ta-IN)"),
    ENGLISH_INDIA("en-IN", "English (en-IN)")
}

class TamilEnglishVoiceController(
    private val context: Context,
    private val onPartialOrFinal: (text: String, isFinal: Boolean) -> Unit,
    private val onError: (message: String) -> Unit
) {
    private var recognizer: SpeechRecognizer? = null
    var activeLocale: AssistantLocale = AssistantLocale.TAMIL_INDIA
        private set

    fun toggleLocale(): AssistantLocale {
        activeLocale = if (activeLocale == AssistantLocale.TAMIL_INDIA) {
            AssistantLocale.ENGLISH_INDIA
        } else {
            AssistantLocale.TAMIL_INDIA
        }
        return activeLocale
    }

    fun startListening(killSwitchActive: Boolean) {
        if (killSwitchActive) {
            onError("Kill Switch active — voice input paused.")
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Speech recognition is not available on this device.")
            return
        }

        stopListening()
        val sr = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = sr

        sr.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = Unit
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit

            override fun onError(error: Int) {
                onError("Voice capture error code: $error")
            }

            override fun onResults(results: Bundle?) {
                val match = results
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (match.isNotBlank()) {
                    onPartialOrFinal(match, true)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val match = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (match.isNotBlank()) {
                    onPartialOrFinal(match, false)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) = Unit
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, activeLocale.bcp47)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, Locale.forLanguageTag(activeLocale.bcp47))
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        sr.startListening(intent)
    }

    fun stopListening() {
        recognizer?.stopListening()
        recognizer?.destroy()
        recognizer = null
    }
}
