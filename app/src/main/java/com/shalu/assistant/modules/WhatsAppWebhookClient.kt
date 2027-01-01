package com.shalu.assistant.modules

import android.content.Context
import android.content.Intent

object WhatsAppWebhookClient {
    fun shareApproval(context: Context, message: String) {
        val whatsapp = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, message)
            setPackage("com.whatsapp")
        }

        try {
            context.startActivity(whatsapp)
        } catch (_: Exception) {
            val share = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            context.startActivity(
                Intent.createChooser(share, "Share approval")
            )
        }
    }
}
