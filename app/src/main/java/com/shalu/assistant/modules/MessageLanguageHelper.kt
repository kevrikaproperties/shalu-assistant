package com.shalu.assistant.modules

import java.util.Locale

enum class ShaluLanguage { TAMIL, TANGLISH, ENGLISH }

object MessageLanguageHelper {
    private val tamilWords = mapOf(
        "vanakkam" to "வணக்கம்", "macha" to "மச்சா", "machan" to "மச்சான்",
        "epdi" to "எப்படி", "eppadi" to "எப்படி", "iruka" to "இருக்கா",
        "irukiya" to "இருக்கியா", "irukinga" to "இருக்கீங்க", "irukku" to "இருக்கு",
        "iruken" to "இருக்கேன்", "irukom" to "இருக்கோம்", "enna" to "என்ன",
        "ennaku" to "எனக்கு", "enakku" to "எனக்கு", "unakku" to "உனக்கு",
        "ungalukku" to "உங்களுக்கு", "unga" to "உங்க", "ungal" to "உங்கள்",
        "seri" to "சரி", "sari" to "சரி", "venum" to "வேண்டும்", "vendam" to "வேண்டாம்",
        "pannu" to "பண்ணு", "pannunga" to "பண்ணுங்க", "panren" to "பண்ணுறேன்",
        "panrேன்" to "பண்ணுறேன்", "solu" to "சொல்லு", "sollu" to "சொல்லு",
        "sollunga" to "சொல்லுங்க", "nandri" to "நன்றி", "saptiya" to "சாப்பிட்டியா",
        "saaptiya" to "சாப்பிட்டியா", "saapten" to "சாப்பிட்டேன்", "nalla" to "நல்ல",
        "illa" to "இல்லை", "illai" to "இல்லை", "aama" to "ஆமா", "ama" to "ஆமா",
        "romba" to "ரொம்ப", "konjam" to "கொஞ்சம்", "naan" to "நான்", "nan" to "நான்",
        "neenga" to "நீங்கள்", "nee" to "நீ", "na" to "நான்", "vaanga" to "வாங்க",
        "ponga" to "போங்க", "po" to "போ", "vaa" to "வா", "va" to "வா",
        "kudu" to "கொடு", "kudunga" to "கொடுங்க", "irunga" to "இருங்க",
        "paravailla" to "பரவாயில்லை", "paravala" to "பரவாயில்ல", "mudiyum" to "முடியும்",
        "mudiyathu" to "முடியாது", "theriyum" to "தெரியும்", "therila" to "தெரியல",
        "pidikkum" to "பிடிக்கும்", "pidikala" to "பிடிக்கல", "help" to "உதவி",
        "love" to "அன்பு", "happy" to "சந்தோஷம்", "sad" to "வருத்தம்",
        "tired" to "சோர்வு", "thanks" to "நன்றி", "please" to "தயவுசெய்து",
        "good" to "நல்ல", "morning" to "காலை", "night" to "இரவு",
        "today" to "இன்று", "tomorrow" to "நாளை", "time" to "நேரம்",
        "sapadu" to "சாப்பாடு", "thanni" to "தண்ணி", "veedu" to "வீடு",
        "velai" to "வேலை", "phone" to "போன்", "call" to "கால்",
        "message" to "மெசேஜ்", "seekiram" to "சீக்கிரம்", "ippo" to "இப்போ",
        "apram" to "அப்புறம்", "eppo" to "எப்போ", "enga" to "எங்க",
        "inga" to "இங்க", "anga" to "அங்க", "yen" to "ஏன்", "epdiya" to "எப்படியா"
    )

    private val tanglishHints = setOf(
        "macha", "machan", "epdi", "eppadi", "enna", "ennaku", "enakku",
        "seri", "sari", "iruka", "irukiya", "irukinga", "venum", "vendam",
        "pannu", "pannunga", "panren", "solu", "sollu", "da", "di", "saptiya",
        "saaptiya", "aama", "romba", "konjam", "neenga", "vaanga", "ponga",
        "paravala", "therila", "ippo", "apram", "thanni", "sapadu"
    )

    fun detect(text: String): ShaluLanguage = when {
        text.any { it in '\u0B80'..'\u0BFF' } -> ShaluLanguage.TAMIL
        Regex("(?i)\\b(" + tanglishHints.joinToString("|") { Regex.escape(it) } + ")\\b")
            .containsMatchIn(text) -> ShaluLanguage.TANGLISH
        else -> ShaluLanguage.ENGLISH
    }

    // Dictionary-based transliteration: punctuation and unknown words are preserved.
    fun transliterateTanglish(text: String): String =
        Regex("\\p{L}+|[^\\p{L}]+").findAll(text).joinToString("") { match ->
            val token = match.value
            if (token.firstOrNull()?.isLetter() == true)
                tamilWords[token.lowercase(Locale.ROOT)] ?: token
            else token
        }

    fun replyFor(text: String): String = when (detect(text)) {
        ShaluLanguage.TAMIL -> "சரி, புரிந்தது. இதை நான் கவனிக்கிறேன்."
        ShaluLanguage.TANGLISH -> "Seri macha, purinjiduchu. Naan help panren."
        ShaluLanguage.ENGLISH -> "Got it. I can help you with that."
    }

    fun moodResponse(text: String): String {
        val value = text.lowercase(Locale.ROOT)
        val language = detect(text)
        val response = when {
            listOf("sad", "upset", "worried", "stress", "anxious", "கவலை", "வருத்தம்", "சோகம்", "கஷ்டம்", "tension").any(value::contains) ->
                Triple("பரவாயில்லை. கொஞ்சம் ஓய்வு எடுத்துக்கோங்க; நம்பிக்கையான ஒருவரிடம் பேசுவது உதவியாக இருக்கும்.", "Paravala. Konjam rest edunga; nambikkaiyana oruthar kitta pesunga.", "It's okay to have a difficult moment. Take a gentle pause and consider talking with someone you trust.")
            listOf("tired", "exhausted", "sleepy", "சோர்வு", "களைப்பு", "தூக்கம்").any(value::contains) ->
                Triple("சிறிது ஓய்வு எடுங்கள், தண்ணீர் குடியுங்கள். அடுத்ததாக ஒரு சிறிய வேலையை மட்டும் செய்யுங்கள்.", "Konjam rest edunga, thanni kudinga. Adutha oru chinna velai mattum pannunga.", "Take a short break, drink some water, and focus on just one small next step.")
            listOf("happy", "great", "good", "excited", "சந்தோஷம்", "மகிழ்ச்சி", "நல்லா").any(value::contains) ->
                Triple("அருமை! உங்களுக்கு மகிழ்ச்சி தந்த விஷயத்துக்கு இன்று கொஞ்சம் நேரம் ஒதுக்குங்கள்.", "Super! Ungalukku santhosham kudutha vishayathukku konjam time spend pannunga.", "That's lovely. Make a little time today for whatever brought you joy.")
            listOf("angry", "frustrated", "கோபம்", "எரிச்சல்").any(value::contains) ->
                Triple("சற்று இடைவெளி எடுத்துக்கொண்டு மெதுவாக மூச்சை இழுத்து விடுங்கள். பிறகு அமைதியாக முடிவு செய்யலாம்.", "Konjam break eduthu slow-ah breathe pannunga. Apram calm-ah decide pannalam.", "Give yourself a little space, breathe slowly, and return to the situation when you're ready.")
            else -> Triple("சரி, உங்களை கேட்டுக்கொண்டேன். இன்று உங்களுக்கு உதவியாக நான் இருக்கிறேன்.", "Seri, naan kekkuren. Innaiku ungalukku help panna naan irukken.", "Thanks for checking in. I'm here to help you think through the next step.")
        }
        return when (language) {
            ShaluLanguage.TAMIL -> response.first
            ShaluLanguage.TANGLISH -> response.second
            ShaluLanguage.ENGLISH -> response.third
        }
    }

    fun normalizeForSpeech(text: String): String =
        text.trim().replace(Regex("\\s+"), " ").lowercase(Locale.ROOT)
}
