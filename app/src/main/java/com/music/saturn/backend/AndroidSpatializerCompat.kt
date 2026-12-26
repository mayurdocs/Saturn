package com.music.saturn.backend

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.Spatializer
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.music.saturn.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SpatialOutputStatus(
    val isHeadphoneOutput: Boolean = false,
    val outputType: String = "speaker",
    val androidSpatializerAvailable: Boolean = false,
    val androidSpatializerEnabled: Boolean = false,
    val nativeHandlingCurrentTrack: Boolean = false,
)

/**
 * Monitors active audio output routing (Bluetooth A2DP/BLE, wired earphones, USB DAC, speakers)
 * and Android 12L+ native [Spatializer] state so SATURN's custom binaural DSP:
 * - Engages cleanly on headphones & earphones for ordinary stereo tracks.
 * - Never double-processes multichannel / native-spatialized audio.
 * - Gracefully bypasses on built-in speakers and mono outputs.
 */
class AndroidSpatializerCompat(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _status = MutableStateFlow(SpatialOutputStatus())
    val status: StateFlow<SpatialOutputStatus> = _status.asStateFlow()

    private var onStatusChanged: ((SpatialOutputStatus) -> Unit)? = null
    private var lastSampleRateHz = 48_000
    private var lastChannelCount = 2

    private val deviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) = refresh()
        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) = refresh()
    }

    private var spatializerStateListener: Any? = null

    fun start(listener: (SpatialOutputStatus) -> Unit) {
        onStatusChanged = listener
        runCatching {
            audioManager?.registerAudioDeviceCallback(deviceCallback, mainHandler)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
            runCatching {
                val sp = audioManager?.spatializer
                if (sp != null) {
                    val cb = object : Spatializer.OnSpatializerStateChangedListener {
                        override fun onSpatializerEnabledChanged(spat: Spatializer, enabled: Boolean) = refresh()
                        override fun onSpatializerAvailableChanged(spat: Spatializer, available: Boolean) = refresh()
                    }
                    sp.addOnSpatializerStateChangedListener(mainHandler::post, cb)
                    spatializerStateListener = cb
                }
            }
        }
        refresh()
    }

    fun updateTrackFormat(sampleRateHz: Int, channelCount: Int) {
        if (sampleRateHz == lastSampleRateHz && channelCount == lastChannelCount) return
        lastSampleRateHz = sampleRateHz.coerceAtLeast(8_000)
        lastChannelCount = channelCount.coerceAtLeast(1)
        mainHandler.post { refresh() }
    }

    fun refresh() {
        val am = audioManager ?: return
        val outputs = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull().orEmpty()
        var headphoneFound = false
        var typeLabel = "speaker"
        for (d in outputs) {
            if (!d.isSink) continue
            when (d.type) {
                AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> {
                    headphoneFound = true; typeLabel = "bluetooth_a2dp"; break
                }
                AudioDeviceInfo.TYPE_BLE_HEADSET -> {
                    headphoneFound = true; typeLabel = "ble_headset"; break
                }
                AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> {
                    headphoneFound = true; typeLabel = "wired_headphones"; break
                }
                AudioDeviceInfo.TYPE_WIRED_HEADSET -> {
                    headphoneFound = true; typeLabel = "wired_headset"; break
                }
                AudioDeviceInfo.TYPE_USB_HEADSET -> {
                    headphoneFound = true; typeLabel = "usb_headset"; break
                }
                AudioDeviceInfo.TYPE_HEARING_AID -> {
                    headphoneFound = true; typeLabel = "hearing_aid"; break
                }
            }
        }

        var spAvailable = false
        var spEnabled = false
        var nativeHandling = false

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
            runCatching {
                val sp = am.spatializer
                spAvailable = sp.isAvailable
                spEnabled = sp.isEnabled
                if (spAvailable && spEnabled && lastChannelCount > 2) {
                    val attrs = AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                    val mask = when {
                        lastChannelCount >= 8 -> AudioFormat.CHANNEL_OUT_7POINT1_SURROUND
                        lastChannelCount >= 6 -> AudioFormat.CHANNEL_OUT_5POINT1
                        else -> AudioFormat.CHANNEL_OUT_STEREO
                    }
                    val format = AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(lastSampleRateHz)
                        .setChannelMask(mask)
                        .build()
                    nativeHandling = sp.canBeSpatialized(attrs, format)
                }
            }
        } else if (lastChannelCount > 2) {
            nativeHandling = true
        }

        val next = SpatialOutputStatus(
            isHeadphoneOutput = headphoneFound,
            outputType = typeLabel,
            androidSpatializerAvailable = spAvailable,
            androidSpatializerEnabled = spEnabled,
            nativeHandlingCurrentTrack = nativeHandling,
        )
        if (next != _status.value) {
            _status.value = next
            if (BuildConfig.DEBUG) {
                Log.d(
                    "SaturnSpatial",
                    "output=${next.outputType} headphones=${next.isHeadphoneOutput} " +
                        "nativeSpAvail=${next.androidSpatializerAvailable} " +
                        "nativeSpOn=${next.androidSpatializerEnabled} " +
                        "nativeHandlesTrack=${next.nativeHandlingCurrentTrack} " +
                        "ch=$lastChannelCount sr=$lastSampleRateHz",
                )
            }
            onStatusChanged?.invoke(next)
        }
    }

    fun release() {
        onStatusChanged = null
        runCatching { audioManager?.unregisterAudioDeviceCallback(deviceCallback) }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S_V2) {
            val cb = spatializerStateListener as? Spatializer.OnSpatializerStateChangedListener
            if (cb != null) {
                runCatching { audioManager?.spatializer?.removeOnSpatializerStateChangedListener(cb) }
            }
        }
        spatializerStateListener = null
    }
}
