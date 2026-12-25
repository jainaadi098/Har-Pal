package com.jainaadi098.harpal.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.jainaadi098.harpal.data.model.AudioOutputRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Manages Android audio focus, Bluetooth headset detection, and in-call audio route switching
 * (Bluetooth / Speaker / Earpiece) so Har Pal calls pause background media cleanly and adapt
 * live as Bluetooth earbuds connect or disconnect.
 */
class AudioFocusManager(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private var previousMode: Int = AudioManager.MODE_NORMAL
    private var hasFocus: Boolean = false
    private var callbackRegistered: Boolean = false

    private val _availableRoutes = MutableStateFlow(detectAvailableRoutes())
    val availableRoutes: StateFlow<List<AudioOutputRoute>> = _availableRoutes.asStateFlow()

    private val _currentRoute = MutableStateFlow(initialPreferredRoute())
    val currentRoute: StateFlow<AudioOutputRoute> = _currentRoute.asStateFlow()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshRoutes()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshRoutes()
        }
    }

    fun requestCallAudioFocus(): Boolean {
        if (!callbackRegistered) {
            runCatching {
                audioManager.registerAudioDeviceCallback(
                    deviceCallback,
                    Handler(Looper.getMainLooper()),
                )
                callbackRegistered = true
            }
        }
        refreshRoutes()
        if (hasFocus) return true
        previousMode = audioManager.mode

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(attributes)
            .setAcceptsDelayedFocusGain(false)
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener { /* handled by call lifecycle */ }
            .build()

        val result = audioManager.requestAudioFocus(req)
        focusRequest = req
        hasFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        if (hasFocus) {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            setAudioRoute(initialPreferredRoute())
        }
        return hasFocus
    }

    fun detectAvailableRoutes(): List<AudioOutputRoute> {
        val routes = mutableListOf<AudioOutputRoute>()
        if (isBluetoothOutputConnected()) {
            routes.add(AudioOutputRoute.BLUETOOTH)
        }
        routes.add(AudioOutputRoute.SPEAKER)
        routes.add(AudioOutputRoute.EARPIECE)
        return routes
    }

    private fun initialPreferredRoute(): AudioOutputRoute {
        return if (isBluetoothOutputConnected()) AudioOutputRoute.BLUETOOTH else AudioOutputRoute.SPEAKER
    }

    private fun isBluetoothOutputConnected(): Boolean {
        return runCatching {
            val devices = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                audioManager.availableCommunicationDevices
            } else {
                audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).toList()
            }
            devices.any { device ->
                when (device.type) {
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                    -> true
                    else -> Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                        (device.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                            device.type == AudioDeviceInfo.TYPE_BLE_SPEAKER)
                }
            }
        }.getOrDefault(false)
    }

    private fun refreshRoutes() {
        val routes = detectAvailableRoutes()
        _availableRoutes.value = routes
        if (_currentRoute.value !in routes) {
            val fallback = if (AudioOutputRoute.SPEAKER in routes) {
                AudioOutputRoute.SPEAKER
            } else {
                routes.firstOrNull() ?: AudioOutputRoute.EARPIECE
            }
            if (hasFocus) setAudioRoute(fallback) else _currentRoute.value = fallback
        }
    }

    fun setAudioRoute(route: AudioOutputRoute) {
        val target = if (route == AudioOutputRoute.BLUETOOTH && !isBluetoothOutputConnected()) {
            AudioOutputRoute.SPEAKER
        } else {
            route
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val devices = audioManager.availableCommunicationDevices
            val matching = when (target) {
                AudioOutputRoute.BLUETOOTH -> devices.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                        it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                        it.type == AudioDeviceInfo.TYPE_BLE_SPEAKER
                }
                AudioOutputRoute.SPEAKER -> devices.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                }
                AudioOutputRoute.EARPIECE -> devices.firstOrNull {
                    it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
                }
            }
            if (matching != null) {
                runCatching { audioManager.setCommunicationDevice(matching) }
            } else if (target == AudioOutputRoute.EARPIECE) {
                runCatching { audioManager.clearCommunicationDevice() }
            }
        } else {
            @Suppress("DEPRECATION")
            when (target) {
                AudioOutputRoute.BLUETOOTH -> {
                    audioManager.isSpeakerphoneOn = false
                    runCatching {
                        audioManager.startBluetoothSco()
                        audioManager.isBluetoothScoOn = true
                    }
                }
                AudioOutputRoute.SPEAKER -> {
                    runCatching {
                        audioManager.isBluetoothScoOn = false
                        audioManager.stopBluetoothSco()
                    }
                    audioManager.isSpeakerphoneOn = true
                }
                AudioOutputRoute.EARPIECE -> {
                    runCatching {
                        audioManager.isBluetoothScoOn = false
                        audioManager.stopBluetoothSco()
                    }
                    audioManager.isSpeakerphoneOn = false
                }
            }
        }
        _currentRoute.value = target
    }

    fun setSpeakerphoneEnabled(enabled: Boolean) {
        setAudioRoute(if (enabled) AudioOutputRoute.SPEAKER else AudioOutputRoute.EARPIECE)
    }

    fun releaseCallAudioFocus() {
        if (callbackRegistered) {
            runCatching { audioManager.unregisterAudioDeviceCallback(deviceCallback) }
            callbackRegistered = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { audioManager.clearCommunicationDevice() }
        } else {
            @Suppress("DEPRECATION")
            runCatching {
                audioManager.isBluetoothScoOn = false
                audioManager.stopBluetoothSco()
                audioManager.isSpeakerphoneOn = false
            }
        }
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
        audioManager.mode = previousMode
        hasFocus = false
    }
}
