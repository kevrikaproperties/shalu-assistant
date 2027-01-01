package com.shalu.assistant.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.shalu.assistant.R

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Your SHALU reminder"
        val id = intent.getLongExtra(EXTRA_ID, System.currentTimeMillis())
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "SHALU reminders", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("SHALU reminder")
            .setContentText(title)
            .setAutoCancel(true)
            .build()
        try { NotificationManagerCompat.from(context).notify(id.toInt(), notification) }
        catch (_: SecurityException) { /* Android 13+ notification permission was not granted. */ }
    }

    companion object {
        const val CHANNEL_ID = "shalu_reminders"
        const val EXTRA_ID = "reminder_id"
        const val EXTRA_TITLE = "reminder_title"
    }
}
