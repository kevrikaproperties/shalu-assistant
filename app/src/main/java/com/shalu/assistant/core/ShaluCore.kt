package com.shalu.assistant.core

import android.content.Context

object ShaluCore {
    private const val PREFS = "shalu_settings"

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("enabled", enabled).apply()
    }

    fun isEnabled(context: Context): Boolean =
        prefs(context).getBoolean("enabled", true)

    fun setVoiceLock(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("voice_lock", enabled).apply()
    }

    fun isVoiceLockEnabled(context: Context): Boolean =
        prefs(context).getBoolean("voice_lock", false)

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
