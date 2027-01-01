package com.shalu.assistant.modules

import androidx.fragment.app.FragmentActivity
import com.shalu.assistant.core.BiometricGate

data class VoiceMatchResult(
    val matched: Boolean,
    val confidence: Float,
    val reason: String
)

object VoiceLockGate {
    private const val MIN_CONFIDENCE = 0.85f

    fun evaluateConvenienceMatch(enrolledPhrase: String?, spokenTranscript: String): VoiceMatchResult {
        if (enrolledPhrase.isNullOrBlank()) {
            return VoiceMatchResult(false, 0f, "No voice passphrase enrolled.")
        }
        val normEnrolled = enrolledPhrase.trim().lowercase()
        val normSpoken = spokenTranscript.trim().lowercase()
        val score = if (normSpoken == normEnrolled) 0.92f else 0.25f
        return VoiceMatchResult(
            matched = score >= MIN_CONFIDENCE,
            confidence = score,
            reason = if (score >= MIN_CONFIDENCE) {
                "Convenience voice check passed (fingerprint still required)."
            } else {
                "Voice check did not match owner passphrase."
            }
        )
    }

    fun authorizeSensitiveAction(
        activity: FragmentActivity,
        actionTitle: String,
        subtitle: String,
        voiceCheck: VoiceMatchResult,
        onAuthorized: () -> Unit,
        onRejected: (String) -> Unit
    ) {
        if (!voiceCheck.matched) {
            onRejected(voiceCheck.reason)
            return
        }
        BiometricGate.requestApproval(
            activity = activity,
            title = actionTitle,
            subtitle = "$subtitle • ${voiceCheck.reason}",
            onApproved = onAuthorized,
            onDenied = onRejected
        )
    }
}
