package com.shalu.assistant.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.shalu.assistant.data.ShaluDatabase

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        val pending = goAsync()
        val appContext = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = ShaluDatabase.get(appContext).reminderDao()
                dao.upcoming(System.currentTimeMillis()).forEach { reminder ->
                    ReminderScheduler.schedule(
                        appContext, reminder.id, reminder.title, reminder.dueAtMillis, reminder.dailyRepeat
                    )
                }
            } catch (_: Exception) {
                // Keep boot startup resilient; reminders remain stored locally for a later retry.
            } finally {
                pending.finish()
            }
        }
    }
}
