package com.shalu.assistant.services

import android.service.notification.NotificationListenerService

class ShaluNotificationListenerService : NotificationListenerService() {
    // Intentionally does not read, store, or forward notification contents.
    // The user can grant/revoke Notification Access from Android Settings.
}
