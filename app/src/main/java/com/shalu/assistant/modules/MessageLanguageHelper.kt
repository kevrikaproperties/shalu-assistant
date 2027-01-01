package com.shalu.assistant.modules

import java.util.Locale

enum class ShaluLanguage { TAMIL, TANGLISH, ENGLISH }

object MessageLanguageHelper {
    private val tamilWords = mapOf(
        "vanakkam" to "வணக்கம்", "macha" to "மச்சா", "epdi" to "எப்படி",
        "iruka" to "இருக்கா", "irukinga" to "இருக்கீங்க", "enna" to "என்ன",
        "seri" to "சரி", "venum" to "வேண்டும்", "pannu" to "பண்ணு",
        "solu" to "சொல்லு", "nandri" to "நன்றி", "saptiya" to "சாப்பிட்டியா",
        "nalla" to "நல்ல", "iruken" to "இருக்கேன்", "illa" to "இல்லை",
        "aama" to "ஆமா", "romba" to "ரொம்ப", "konjam" to "கொஞ்சம்",
        "ungalukku" to "உங்களுக்கு", "naan" to "நான்", "nan" to "நான்",
        "neenga" to "நீங்கள்", "nee" to "நீ", "vaanga" to "வாங்க",
        "ponga" to "போங்க", "po" to "போ", "va" to "வா", "kudu" to "கொடு",
        "kudunga" to "கொடுங்க", "help" to "உதவி", "love" to "அன்பு"
    )

    fun detect(text: String): ShaluLanguage = when {
        text.any { it in '\\u0B80'..'\\u0BFF' } -> ShaluLanguage.TAMIL
        Regex("(?i)\\\\b(macha|epdi|enna|seri|iruka|venum|pannu|solu|da|di)\\\\b")
            .containsMatchIn(text) -> ShaluLanguage.TANGLISH
        else -> ShaluLanguage.ENGLISH
    }

    // Dictionary-based transliteration for common Tanglish words; unknown words remain unchanged.
    fun transliterateTanglish(text: String): String {
        val tokens = Regex("[\\\\p{L}]+|[^\\\\p{L}]+").findAll(text)
        return tokens.joinToString("") { match ->
            val token = match.value
            if (token.firstOrNull()?.isLetter() == true) {
                val converted = tamilWords[token.lowercase(Locale.ROOT)]
                if (converted == null) token else {
                    when {
                        token.first().isUpperCase() -> converted
                        else -> converted
                    }
                }
            } else token
        }
    }

    fun replyFor(text: String): String = when (detect(text)) {
        ShaluLanguage.TAMIL -> "சரி, புரிந்தது. இதை நான் கவனிக்கிறேன்."
        ShaluLanguage.TANGLISH -> "Seri macha, purinjiduchu. Naan help panren."
        ShaluLanguage.ENGLISH -> "Got it. I can help you with that."
    }

    fun normalizeForSpeech(text: String): String =
        text.trim().replace(Regex("\\\\s+"), " ").lowercase(Locale.ROOT)
}
