package com.shalu.assistant.modules

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * Uses Android's installed Tamil/English voice as an offline safety net.
 * Android selects the normal media output route (including supported Bluetooth
 * A2DP devices); SHALU deliberately does not force SCO for speech playback.
 */
class TamilEnglishVoiceController(context: Context) : TextToSpeech.OnInitListener {
    private var engine: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var ready = false

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
        if (ready) {
            engine?.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            engine?.setPitch(1.04f)
            engine?.setSpeechRate(0.94f)
        }
    }

    fun speak(text: String, tamil: Boolean = false) {
        if (!ready || text.isBlank()) return
        val locale = if (tamil) Locale("ta", "IN") else Locale("en", "IN")
        val result = engine?.setLanguage(locale) ?: TextToSpeech.ERROR
        if (result >= TextToSpeech.LANG_AVAILABLE) {
            engine?.speak(text.trim(), TextToSpeech.QUEUE_FLUSH, null, "shalu_voice")
        } else {
            // Preserve intelligible fallback when the requested locale is missing.
            engine?.language = Locale.getDefault()
            engine?.speak(text.trim(), TextToSpeech.QUEUE_FLUSH, null, "shalu_voice_fallback")
        }
    }

    fun release() {
        engine?.stop()
        engine?.shutdown()
        engine = null
        ready = false
    }
}
