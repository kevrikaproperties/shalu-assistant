package com.shalu.assistant.reminders

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.shalu.assistant.data.ShaluDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Your SHALU reminder"
        val id = intent.getLongExtra(EXTRA_ID, System.currentTimeMillis())
        val dailyRepeat = intent.getBooleanExtra(EXTRA_DAILY_REPEAT, false)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "SHALU reminders", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("SHALU reminder")
            .setContentText(title)
            .setAutoCancel(true)
            .build()
        try { NotificationManagerCompat.from(context).notify(id.toInt(), notification) }
        catch (_: SecurityException) { /* Android 13+ notification permission was not granted. */ }

        if (dailyRepeat && id > 0L) {
            val pending = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val dao = ShaluDatabase.get(context).reminderDao()
                    val item = dao.findById(id)
                    if (item != null && !item.completed && item.dailyRepeat) {
                        val day = 24L * 60L * 60L * 1000L
                        var next = item.dueAtMillis
                        val now = System.currentTimeMillis()
                        do { next += day } while (next <= now)
                        dao.updateDueAt(id, next)
                        ReminderScheduler.schedule(context, id, item.title, next, true)
                    }
                } finally {
                    pending.finish()
                }
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "shalu_reminders"
        const val EXTRA_ID = "reminder_id"
        const val EXTRA_TITLE = "reminder_title"
        const val EXTRA_DAILY_REPEAT = "reminder_daily_repeat"
    }
}
