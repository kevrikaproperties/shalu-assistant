package com.shalu.assistant.modules

import java.net.HttpURLConnection
import java.net.URL
import org.json.JSONObject

data class WhatsAppDraftPayload(
    val recipientPhoneE164: String,
    val leadName: String,
    val siteName: String,
    val messageBody: String,
    val isPromotional: Boolean
)

data class WebhookResult(
    val ok: Boolean,
    val statusCode: Int,
    val detail: String
)

class WhatsAppWebhookClient(
    private val relayEndpointUrl: String,
    private val clientKeyHeader: String
) {
    fun buildHubVerifyChallengeQuery(mode: String, verifyToken: String, challenge: String): String =
        "?hub.mode=$mode&hub.verify_token=$verifyToken&hub.challenge=$challenge"

    fun sendApprovedDraft(payload: WhatsAppDraftPayload, biometricApproved: Boolean): WebhookResult {
        if (!biometricApproved) {
            return WebhookResult(false, 403, "Blocked: missing owner biometric approval.")
        }

        val json = JSONObject().apply {
            put("to", payload.recipientPhoneE164)
            put("lead_name", payload.leadName)
            put("site_name", payload.siteName)
            put("body", payload.messageBody)
            put("channel_hint", if (payload.isPromotional) "marketing_messages_api" else "service_reply")
        }

        return try {
            val conn = (URL(relayEndpointUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 10_000
                readTimeout = 10_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("X-Shalu-Client-Key", clientKeyHeader)
            }
            conn.outputStream.use { it.write(json.toString().toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val responseText = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()
                ?.use { it.readText() }
                .orEmpty()
            conn.disconnect()
            WebhookResult(code in 200..299, code, responseText.ifBlank { "HTTP $code" })
        } catch (ex: Exception) {
            WebhookResult(false, -1, ex.message ?: "Network error")
        }
    }
}
