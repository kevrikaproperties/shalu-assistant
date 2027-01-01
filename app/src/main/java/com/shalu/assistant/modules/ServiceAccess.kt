package com.shalu.assistant.modules

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.telecom.TelecomManager
import com.shalu.assistant.services.ShaluCallScreeningService
import com.shalu.assistant.services.ShaluNotificationListenerService

object ServiceAccess {
    fun hasCallScreeningRole(context: Context): Boolean {
        val telecom = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
        return telecom.defaultDialerPackage == context.packageName ||
            (android.os.Build.VERSION.SDK_INT >= 29 &&
                telecom.callCapablePhoneAccounts.isNotEmpty() &&
                context.packageManager.getComponentEnabledSetting(
                    ComponentName(context, ShaluCallScreeningService::class.java)
                ) != android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
    }

    fun hasNotificationAccess(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver, "enabled_notification_listeners"
        ).orEmpty()
        return enabled.split(':').any {
            ComponentName.unflattenFromString(it)?.packageName == context.packageName &&
                ComponentName.unflattenFromString(it)?.className == ShaluNotificationListenerService::class.java.name
        }
    }
}
