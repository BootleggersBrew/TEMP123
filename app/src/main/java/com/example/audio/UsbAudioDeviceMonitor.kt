package com.example.audio

import android.content.Context
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@Immutable
data class AudioEndpointInfo(
    val id: Int,
    val productName: String,
    val type: Int,
    val typeLabel: String,
    val isUsb: Boolean,
    val isFenderMustang: Boolean,
    val sampleRates: List<Int>
)

@Immutable
data class AudioHardwareState(
    val usbInputDevices: List<AudioEndpointInfo> = emptyList(),
    val allInputDevices: List<AudioEndpointInfo> = emptyList(),
    val outputDevices: List<AudioEndpointInfo> = emptyList(),
    val selectedInputId: Int? = null,
    val selectedOutputId: Int? = null
) {
    val activeInput: AudioEndpointInfo?
        get() = allInputDevices.firstOrNull { it.id == selectedInputId }
            ?: usbInputDevices.firstOrNull()
            ?: allInputDevices.firstOrNull()

    val activeOutput: AudioEndpointInfo?
        get() = outputDevices.firstOrNull { it.id == selectedOutputId }

    val hasMustangOrUsbInput: Boolean
        get() = usbInputDevices.isNotEmpty()
}

/**
 * Monitors USB-C and built-in audio interfaces via AudioManager.AudioDeviceCallback,
 * automatically prioritizing a connected Fender Mustang Micro Plus over USB-C.
 */
class UsbAudioDeviceMonitor(context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(AudioHardwareState())
    val state: StateFlow<AudioHardwareState> = _state.asStateFlow()

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices()
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            refreshDevices()
        }
    }

    init {
        refreshDevices()
        audioManager.registerAudioDeviceCallback(deviceCallback, mainHandler)
    }

    fun selectInputDevice(id: Int) {
        _state.value = _state.value.copy(selectedInputId = id)
    }

    fun selectOutputDevice(id: Int?) {
        _state.value = _state.value.copy(selectedOutputId = id)
    }

    fun findInputDeviceInfo(id: Int?): AudioDeviceInfo? {
        if (id == null) return null
        return audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS).firstOrNull { it.id == id }
    }

    fun findOutputDeviceInfo(id: Int?): AudioDeviceInfo? {
        if (id == null) return null
        return audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull { it.id == id }
    }

    fun refreshDevices() {
        val inputs = audioManager.getDevices(AudioManager.GET_DEVICES_INPUTS)
            .map { toEndpointInfo(it) }
            .sortedWith(
                compareByDescending<AudioEndpointInfo> { it.isFenderMustang }
                    .thenByDescending { it.isUsb }
            )

        val usbInputs = inputs.filter { it.isUsb }

        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
            .filter {
                it.type != AudioDeviceInfo.TYPE_TELEPHONY &&
                    it.type != AudioDeviceInfo.TYPE_BUILTIN_EARPIECE
            }
            .map { toEndpointInfo(it) }
            .sortedWith(
                compareByDescending<AudioEndpointInfo> {
                    it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET ||
                        it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES
                }.thenByDescending { it.isUsb }
            )

        val current = _state.value
        val validSelectedIn = current.selectedInputId?.takeIf { id -> inputs.any { it.id == id } }
        // Automatically switch to newly plugged Fender Mustang / USB-C interface
        val preferredIn = usbInputs.firstOrNull()?.id ?: validSelectedIn ?: inputs.firstOrNull()?.id

        val validSelectedOut = current.selectedOutputId?.takeIf { id -> outputs.any { it.id == id } }

        _state.value = AudioHardwareState(
            usbInputDevices = usbInputs,
            allInputDevices = inputs,
            outputDevices = outputs,
            selectedInputId = preferredIn,
            selectedOutputId = validSelectedOut
        )
    }

    fun release() {
        audioManager.unregisterAudioDeviceCallback(deviceCallback)
    }

    private fun toEndpointInfo(info: AudioDeviceInfo): AudioEndpointInfo {
        val rawName = info.productName?.toString()?.trim().orEmpty()
        val isUsb = info.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
            info.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
            info.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
        val isMustang = isUsb && (
            rawName.contains("mustang", ignoreCase = true) ||
                rawName.contains("fender", ignoreCase = true) ||
                rawName.contains("micro", ignoreCase = true)
            )
        val typeLabel = when (info.type) {
            AudioDeviceInfo.TYPE_USB_DEVICE -> "USB-C Audio"
            AudioDeviceInfo.TYPE_USB_HEADSET -> "USB-C Headset"
            AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB Accessory"
            AudioDeviceInfo.TYPE_BUILTIN_MIC -> "Built-in Mic"
            AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Device Speaker"
            AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired Headset"
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired Headphones"
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
            AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth SCO"
            else -> "Audio Device"
        }
        val displayName = when {
            rawName.isNotBlank() && isUsb -> rawName
            isMustang -> "Fender Mustang Micro Plus"
            isUsb -> "USB-C Audio Interface"
            else -> "$typeLabel${if (rawName.isNotBlank()) " ($rawName)" else ""}"
        }
        return AudioEndpointInfo(
            id = info.id,
            productName = displayName,
            type = info.type,
            typeLabel = typeLabel,
            isUsb = isUsb,
            isFenderMustang = isMustang,
            sampleRates = info.sampleRates.toList().sortedDescending()
        )
    }
}
