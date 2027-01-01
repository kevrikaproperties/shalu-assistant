package com.shalu.assistant.modules

class VoiceLockGate {
    private var locked = false

    fun lock() { locked = true }
    fun unlock() { locked = false }
    fun isLocked(): Boolean = locked
    fun canExecute(): Boolean = !locked
}
