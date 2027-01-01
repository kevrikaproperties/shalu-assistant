package com.shalu.assistant.modules

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class TamilEnglishVoiceController(
    context: Context
) : TextToSpeech.OnInitListener {
    private var engine: TextToSpeech? = TextToSpeech(context, this)
    private var ready = false

    override fun onInit(status: Int) {
        ready = status == TextToSpeech.SUCCESS
    }

    fun speak(text: String, tamil: Boolean = false) {
        if (!ready) return
        val locale = if (tamil) Locale("ta", "IN") else Locale.US
        val result = engine?.setLanguage(locale) ?: TextToSpeech.ERROR
        if (result >= TextToSpeech.LANG_AVAILABLE) {
            engine?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "shalu_voice")
        }
    }

    fun release() {
        engine?.stop()
        engine?.shutdown()
        engine = null
        ready = false
    }
}
