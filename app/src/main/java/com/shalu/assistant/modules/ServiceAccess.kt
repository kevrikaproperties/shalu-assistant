package com.shalu.assistant.modules

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.provider.Settings
import com.shalu.assistant.services.ShaluNotificationListenerService

object ServiceAccess {
    fun hasCallScreeningRole(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 29) return false
        val roles = context.getSystemService(RoleManager::class.java)
        return roles.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) && roles.isRoleHeld(RoleManager.ROLE_CALL_SCREENING)
    }
    fun hasNotificationAccess(context: Context): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners").orEmpty()
        return enabled.split(':').any { flat ->
            ComponentName.unflattenFromString(flat)?.let { it.packageName == context.packageName && it.className == ShaluNotificationListenerService::class.java.name } == true
        }
    }
}
