package com.shalu.assistant.modules

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.session.MediaSession
import android.os.Build
import android.os.Handler
import android.os.Looper

/**
 * Best-effort, OS-compliant Bluetooth communication routing.
 * Android decides which Bluetooth profiles are available on each device.
 */
class BluetoothAudioRouter(
    context: Context,
    private val onHeadsetPlay: () -> Unit = {},
    private val onHeadsetPause: () -> Unit = {}
) {
    private val appContext = context.applicationContext
    private val audio = appContext.getSystemService(AudioManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())
    private var session: MediaSession? = null
    private var activeDevice: AudioDeviceInfo? = null

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) { refresh() }
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) { refresh() }
    }

    init {
        runCatching { audio.registerAudioDeviceCallback(deviceCallback, mainHandler) }
        session = runCatching {
            MediaSession(appContext, "SHALU Bluetooth controls").apply {
                setCallback(object : MediaSession.Callback() {
                    override fun onPlay() = onHeadsetPlay()
                    override fun onPause() = onHeadsetPause()
                    override fun onMediaButtonEvent(mediaButtonEvent: android.content.Intent): Boolean {
                        val event = mediaButtonEvent.getParcelableExtra<android.view.KeyEvent>(
                            android.content.Intent.EXTRA_KEY_EVENT
                        )
                        if (event?.action == android.view.KeyEvent.ACTION_DOWN) {
                            when (event.keyCode) {
                                android.view.KeyEvent.KEYCODE_HEADSETHOOK,
                                android.view.KeyEvent.KEYCODE_MEDIA_PLAY,
                                android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> onHeadsetPlay()
                                android.view.KeyEvent.KEYCODE_MEDIA_PAUSE,
                                android.view.KeyEvent.KEYCODE_MEDIA_STOP -> onHeadsetPause()
                                else -> return super.onMediaButtonEvent(mediaButtonEvent)
                            }
                        }
                        return true
                    }
                })
                isActive = true
            }
        }.getOrNull()
        refresh()
    }

    fun refresh(): String = runCatching {
        val outputs = audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val candidates = outputs.filter { it.type in bluetoothTypes() }
        val selected = candidates.firstOrNull()
        activeDevice = selected
        if (selected != null) "Bluetooth: ${selected.productName}"
        else "Bluetooth headset not connected • speaker/phone route"
    }.getOrElse { error ->
        activeDevice = null
        "Bluetooth routing unavailable: ${error.localizedMessage ?: "permission or device restriction"}"
    }

    fun connectForCommunication(): Boolean = runCatching {
        val device = activeDevice ?: audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .firstOrNull { it.type in bluetoothTypes() } ?: return@runCatching false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            audio.availableCommunicationDevices.firstOrNull { it.id == device.id }?.let {
                audio.setCommunicationDevice(it)
            } ?: false
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                audio.mode = AudioManager.MODE_IN_COMMUNICATION
                audio.startBluetoothSco()
                audio.isBluetoothScoOn = true
                true
            }.getOrDefault(false)
        }
    }.getOrDefault(false)

    fun restoreDefaultRoute() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audio.clearCommunicationDevice()
            } else {
                @Suppress("DEPRECATION")
                runCatching {
                    audio.isBluetoothScoOn = false
                    audio.stopBluetoothSco()
                    audio.mode = AudioManager.MODE_NORMAL
                }
            }
        }
    }

    fun release() {
        restoreDefaultRoute()
        runCatching { audio.unregisterAudioDeviceCallback(deviceCallback) }
        runCatching { session?.isActive = false }
        runCatching { session?.release() }
        session = null
    }

    private fun bluetoothTypes(): Set<Int> = buildSet {
        add(AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) add(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            add(AudioDeviceInfo.TYPE_BLE_HEADSET)
            add(AudioDeviceInfo.TYPE_BLE_SPEAKER)
        }
    }
}
