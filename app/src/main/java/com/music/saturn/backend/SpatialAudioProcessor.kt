package com.music.saturn.backend

import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.music.saturn.BuildConfig
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Real in-pipeline Media3 [BaseAudioProcessor] running [BinauralSpatialDsp] directly on
 * ExoPlayer's decoded stereo PCM audio (both 16-bit and float PCM).
 *
 * Guarantees:
 * - Zero double-processing: multichannel (> 2 ch) or native-spatialized tracks bypass bit-exact.
 * - Zero clicks on toggle: 35 ms crossfade envelope applies instantly mid-song without restart.
 * - Zero buffering/latency added: sample-for-sample synchronous processing with pre-allocated buffers.
 * - Graceful device fallback: only engages binaural DSP on headphones/BT/USB earphones.
 */
@UnstableApi
class SpatialAudioProcessor : BaseAudioProcessor() {

    private val dsp = BinauralSpatialDsp(48_000)
    private val outPair = FloatArray(2)

    @Volatile
    private var userEnabled = false

    @Volatile
    private var routeAllowsBinaural = false

    @Volatile
    private var nativeHandlingTrack = false

    @Volatile
    private var currentChannelCount = 0

    @Volatile
    private var currentSampleRateHz = 0

    private var onFormatObserved: ((sampleRateHz: Int, channelCount: Int) -> Unit)? = null
    private var onActiveChanged: (() -> Unit)? = null

    fun setFormatObserver(observer: ((sampleRateHz: Int, channelCount: Int) -> Unit)?) {
        onFormatObserved = observer
    }

    fun setActiveObserver(observer: (() -> Unit)?) {
        onActiveChanged = observer
    }

    fun setUserEnabled(enabled: Boolean) {
        if (userEnabled == enabled) return
        userEnabled = enabled
        updateDspState("user_toggle")
    }

    fun updateOutputRouting(isHeadphoneOutput: Boolean, nativeHandlingCurrentTrack: Boolean) {
        val changed = routeAllowsBinaural != isHeadphoneOutput ||
            nativeHandlingTrack != nativeHandlingCurrentTrack
        routeAllowsBinaural = isHeadphoneOutput
        nativeHandlingTrack = nativeHandlingCurrentTrack
        if (changed) updateDspState("routing_change")
    }

    /** True only when DSP is actively processing stereo headphone audio right now. */
    fun isActivelyProcessing(): Boolean =
        userEnabled && routeAllowsBinaural && !nativeHandlingTrack && currentChannelCount == 2

    private fun updateDspState(reason: String) {
        val active = isActivelyProcessing()
        dsp.setEnabled(active)
        onActiveChanged?.invoke()
        if (BuildConfig.DEBUG) {
            Log.d(
                "SaturnSpatial",
                "dsp_active=$active reason=$reason userOn=$userEnabled " +
                    "headphones=$routeAllowsBinaural nativeHandled=$nativeHandlingTrack " +
                    "ch=$currentChannelCount sr=$currentSampleRateHz",
            )
        }
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        currentChannelCount = inputAudioFormat.channelCount
        currentSampleRateHz = inputAudioFormat.sampleRate
        onFormatObserved?.invoke(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)

        if (inputAudioFormat.channelCount != 2) {
            updateDspState("non_stereo_${inputAudioFormat.channelCount}ch")
            return AudioFormat.NOT_SET
        }
        val supported = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT
        if (!supported) {
            return AudioFormat.NOT_SET
        }

        dsp.configure(inputAudioFormat.sampleRate)
        dsp.snapEnabled(isActivelyProcessing())
        onActiveChanged?.invoke()
        if (BuildConfig.DEBUG) {
            Log.d(
                "SaturnSpatial",
                "configured sr=${inputAudioFormat.sampleRate} ch=2 enc=${inputAudioFormat.encoding} " +
                    "active=${isActivelyProcessing()}",
            )
        }
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val outputBuffer = replaceOutputBuffer(remaining)
        outputBuffer.order(ByteOrder.nativeOrder())

        if (dsp.isFullyBypassed()) {
            outputBuffer.put(inputBuffer)
            outputBuffer.flip()
            return
        }

        val inOrder = inputBuffer.order()
        inputBuffer.order(ByteOrder.nativeOrder())

        when (inputAudioFormat.encoding) {
            C.ENCODING_PCM_16BIT -> {
                val frameCount = remaining / 4
                for (i in 0 until frameCount) {
                    val inL = inputBuffer.short * INV_PCM16
                    val inR = inputBuffer.short * INV_PCM16
                    dsp.processFrame(inL, inR, outPair)
                    outputBuffer.putShort(floatToPcm16(outPair[0]))
                    outputBuffer.putShort(floatToPcm16(outPair[1]))
                }
                while (inputBuffer.hasRemaining()) {
                    outputBuffer.put(inputBuffer.get())
                }
            }
            C.ENCODING_PCM_FLOAT -> {
                val frameCount = remaining / 8
                for (i in 0 until frameCount) {
                    val inL = inputBuffer.float
                    val inR = inputBuffer.float
                    dsp.processFrame(inL, inR, outPair)
                    outputBuffer.putFloat(outPair[0])
                    outputBuffer.putFloat(outPair[1])
                }
                while (inputBuffer.hasRemaining()) {
                    outputBuffer.put(inputBuffer.get())
                }
            }
            else -> outputBuffer.put(inputBuffer)
        }

        inputBuffer.order(inOrder)
        outputBuffer.flip()
    }

    @Deprecated("Deprecated in BaseAudioProcessor")
    override fun onFlush() {
        dsp.resetState()
        dsp.snapEnabled(isActivelyProcessing())
    }

    override fun onReset() {
        dsp.resetState()
        currentChannelCount = 0
        currentSampleRateHz = 0
    }

    private fun floatToPcm16(sample: Float): Short =
        (sample * 32767f).roundToInt().coerceIn(-32768, 32767).toShort()

    companion object {
        private const val INV_PCM16 = 1f / 32768f
    }
}
