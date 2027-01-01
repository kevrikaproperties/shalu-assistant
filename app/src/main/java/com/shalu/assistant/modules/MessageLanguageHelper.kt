package com.shalu.assistant.modules

import java.util.Locale

enum class ShaluLanguage { TAMIL, TANGLISH, ENGLISH }

object MessageLanguageHelper {
    fun detect(text: String): ShaluLanguage = when {
        text.any { it in '\u0B80'..'\u0BFF' } -> ShaluLanguage.TAMIL
        Regex("(?i)\\b(macha|epdi|enna|seri|iruka|venum|pannu|solu|da|di)\\b").containsMatchIn(text) -> ShaluLanguage.TANGLISH
        else -> ShaluLanguage.ENGLISH
    }

    // Lightweight phrase helper, not a full machine transliterator or translator.
    fun replyFor(text: String): String = when (detect(text)) {
        ShaluLanguage.TAMIL -> "சரி, புரிந்தது. இதை நான் கவனிக்கிறேன்."
        ShaluLanguage.TANGLISH -> "Seri macha, purinjiduchu. Naan help panren."
        ShaluLanguage.ENGLISH -> "Got it. I can help you with that."
    }

    fun normalizeForSpeech(text: String): String = text.trim().replace(Regex("\\s+"), " ")
        .lowercase(Locale.ROOT)
}
