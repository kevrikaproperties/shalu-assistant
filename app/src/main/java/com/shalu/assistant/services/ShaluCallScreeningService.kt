package com.shalu.assistant.services

import android.telecom.Call
import android.telecom.CallScreeningService

class ShaluCallScreeningService : CallScreeningService() {
    override fun onScreenCall(details: Call.Details) {
        // Safe default: allow calls. No blocking or caller-data upload is performed.
        val response = CallResponse.Builder()
            .setDisallowCall(false)
            .setRejectCall(false)
            .setSkipCallLog(false)
            .setSkipNotification(false)
            .build()
        respondToCall(details, response)
    }
}
