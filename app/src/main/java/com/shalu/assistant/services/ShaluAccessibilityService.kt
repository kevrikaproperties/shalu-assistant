package com.shalu.assistant.services

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.view.accessibility.AccessibilityEvent

/**
 * Optional user-enabled accessibility integration. It performs only Android's
 * explicit lock-screen global action; it never unlocks or bypasses device security.
 */
class ShaluAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onServiceConnected() {
        super.onServiceConnected()
        active = this
    }

    override fun onDestroy() {
        if (active === this) active = null
        super.onDestroy()
    }

    companion object {
        @Volatile private var active: ShaluAccessibilityService? = null

        fun lockScreen(): Boolean {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
            return active?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) == true
        }

        fun isEnabled(): Boolean = active != null
    }
}
