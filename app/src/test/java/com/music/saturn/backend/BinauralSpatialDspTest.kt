package com.music.saturn.backend

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

class BinauralSpatialDspTest {

    private val sr = 48_000

    private fun db(ratio: Double): Double = 20.0 * log10(ratio.coerceAtLeast(1e-9))

    private fun rms(samples: DoubleArray): Double {
        var s = 0.0
        for (v in samples) s += v * v
        return sqrt(s / samples.size)
    }

    private fun corr(l: DoubleArray, r: DoubleArray): Double {
        var lr = 0.0; var ll = 0.0; var rr = 0.0
        for (i in l.indices) {
            lr += l[i] * r[i]
            ll += l[i] * l[i]
            rr += r[i] * r[i]
        }
        return lr / sqrt((ll * rr).coerceAtLeast(1e-12))
    }

    private fun runDsp(inL: DoubleArray, inR: DoubleArray, enabled: Boolean): Pair<DoubleArray, DoubleArray> {
        val dsp = BinauralSpatialDsp(sr)
        dsp.snapEnabled(enabled)
        val outL = DoubleArray(inL.size)
        val outR = DoubleArray(inR.size)
        val pair = FloatArray(2)
        for (i in inL.indices) {
            dsp.processFrame(inL[i].toFloat(), inR[i].toFloat(), pair)
            outL[i] = pair[0].toDouble()
            outR[i] = pair[1].toDouble()
        }
        return outL to outR
    }

    /** Generates a realistic music-like stereo signal: centered vocal + bass + panned instruments. */
    private fun generateMusicLikeStereo(n: Int = 48_000): Pair<DoubleArray, DoubleArray> {
        val l = DoubleArray(n)
        val r = DoubleArray(n)
        for (i in 0 until n) {
            val t = i.toDouble() / sr
            val bass = 0.30 * sin(2 * PI * 75.0 * t)
            val vocal = 0.25 * sin(2 * PI * 440.0 * t) + 0.14 * sin(2 * PI * 1_100.0 * t)
            val guitarL = 0.18 * sin(2 * PI * 660.0 * t) + 0.10 * sin(2 * PI * 2_600.0 * t)
            val synthR = 0.18 * sin(2 * PI * 880.0 * t + 0.7) + 0.10 * sin(2 * PI * 3_900.0 * t + 0.3)
            val airL = 0.06 * sin(2 * PI * 8_200.0 * t)
            val airR = 0.06 * sin(2 * PI * 9_100.0 * t + 1.1)
            l[i] = bass + vocal + guitarL + airL
            r[i] = bass + vocal + synthR + airR
        }
        return l to r
    }

    @Test
    fun bypassIsBitExact() {
        val (inL, inR) = generateMusicLikeStereo(4_096)
        val (outL, outR) = runDsp(inL, inR, enabled = false)
        var maxDiff = 0.0
        for (i in inL.indices) {
            maxDiff = maxOf(maxDiff, abs(outL[i] - inL[i].toFloat().toDouble()))
            maxDiff = maxOf(maxDiff, abs(outR[i] - inR[i].toFloat().toDouble()))
        }
        assertEquals("OFF bypass must be bit-exact", 0.0, maxDiff, 0.0)
    }

    @Test
    fun musicLikeStereo_loudnessMatchedAndWiderStage() {
        val (inL, inR) = generateMusicLikeStereo(96_000)
        val (onL, onR) = runDsp(inL, inR, enabled = true)

        // Skip initial transient (first 4,000 samples).
        val s = 4_000
        val iL = inL.copyOfRange(s, inL.size)
        val iR = inR.copyOfRange(s, inR.size)
        val oL = onL.copyOfRange(s, onL.size)
        val oR = onR.copyOfRange(s, onR.size)

        val inRms = sqrt(0.5 * (rms(iL) * rms(iL) + rms(iR) * rms(iR)))
        val outRms = sqrt(0.5 * (rms(oL) * rms(oL) + rms(oR) * rms(oR)))
        val rmsDeltaDb = db(outRms / inRms)

        val inMid = DoubleArray(iL.size) { 0.5 * (iL[it] + iR[it]) }
        val inSide = DoubleArray(iL.size) { 0.5 * (iL[it] - iR[it]) }
        val outMid = DoubleArray(oL.size) { 0.5 * (oL[it] + oR[it]) }
        val outSide = DoubleArray(oL.size) { 0.5 * (oL[it] - oR[it]) }

        val inSmDb = db(rms(inSide) / rms(inMid))
        val outSmDb = db(rms(outSide) / rms(outMid))
        val inCorr = corr(iL, iR)
        val outCorr = corr(oL, oR)

        val monoFoldDeltaDb = db(rms(outMid) / rms(inMid))

        println(
            "AB_MUSIC: rmsDeltaDb=${"%.2f".format(rmsDeltaDb)} " +
                "inSideMidDb=${"%.2f".format(inSmDb)} outSideMidDb=${"%.2f".format(outSmDb)} " +
                "inCorr=${"%.3f".format(inCorr)} outCorr=${"%.3f".format(outCorr)} " +
                "monoFoldDeltaDb=${"%.2f".format(monoFoldDeltaDb)}"
        )

        assertTrue("Loudness must match within ±0.8 dB (was $rmsDeltaDb dB)", abs(rmsDeltaDb) <= 0.8)
        assertTrue("Side/Mid ratio must increase for perceptible width", outSmDb > inSmDb + 1.5)
        assertTrue("Inter-channel correlation must drop (wider separation)", outCorr < inCorr - 0.08)
        assertTrue("Mono fold-down must remain balanced (was $monoFoldDeltaDb dB)", abs(monoFoldDeltaDb) <= 1.2)
    }

    @Test
    fun centerVocalRemainsDeadCenterAndClear() {
        val n = 48_000
        val vocal = DoubleArray(n) { i ->
            val t = i.toDouble() / sr
            0.35 * sin(2 * PI * 320.0 * t) + 0.25 * sin(2 * PI * 1_200.0 * t) + 0.15 * sin(2 * PI * 2_800.0 * t)
        }
        val (oL, oR) = runDsp(vocal, vocal, enabled = true)
        val s = 4_000
        val diff = DoubleArray(n - s) { oL[it + s] - oR[it + s] }
        val mid = DoubleArray(n - s) { 0.5 * (oL[it + s] + oR[it + s]) }
        val centerLeakDb = db(rms(diff) / rms(mid))
        val vocalLevelDeltaDb = db(rms(mid) / rms(vocal.copyOfRange(s, n)))

        println("AB_VOCAL: centerLeakDb=${"%.2f".format(centerLeakDb)} vocalLevelDeltaDb=${"%.2f".format(vocalLevelDeltaDb)}")

        assertTrue("Center vocal must stay centered (leak was $centerLeakDb dB)", centerLeakDb < -20.0)
        assertTrue("Center vocal loudness must stay natural ($vocalLevelDeltaDb dB)", abs(vocalLevelDeltaDb) <= 1.0)
    }

    @Test
    fun bassAnchorRemainsPhaseCoherentAndPunchy() {
        val n = 48_000
        val bassL = DoubleArray(n) { i -> 0.5 * sin(2 * PI * 80.0 * i / sr) }
        val bassR = DoubleArray(n) { i -> 0.5 * sin(2 * PI * 80.0 * i / sr) }
        val (oL, oR) = runDsp(bassL, bassR, enabled = true)
        val s = 4_000
        val iL = bassL.copyOfRange(s, n)
        val oSliceL = oL.copyOfRange(s, n)
        val oSliceR = oR.copyOfRange(s, n)
        val bassDeltaDb = db(rms(oSliceL) / rms(iL))
        val bassCorr = corr(oSliceL, oSliceR)

        println("AB_BASS: bassDeltaDb=${"%.2f".format(bassDeltaDb)} bassCorr=${"%.4f".format(bassCorr)}")

        assertTrue("80 Hz bass must remain phase-coherent (corr=$bassCorr)", bassCorr > 0.99)
        assertTrue("80 Hz bass level must stay punchy and balanced ($bassDeltaDb dB)", abs(bassDeltaDb) <= 1.2)
    }

    @Test
    fun impulseHasShortDepthWithZeroReverbTail() {
        val n = 4_800 // 100 ms @ 48 kHz
        val inL = DoubleArray(n).also { it[0] = 0.8 }
        val inR = DoubleArray(n)
        val (oL, oR) = runDsp(inL, inR, enabled = true)

        var tailPeak = 0.0
        // After 35 ms (sample 1680), there should be zero artificial Hall/Studio tail!
        for (i in 1_680 until n) {
            tailPeak = maxOf(tailPeak, abs(oL[i]), abs(oR[i]))
        }
        val tailDb = db(tailPeak / 0.8)
        println("AB_IMPULSE: tailAfter35msDb=${"%.2f".format(tailDb)}")
        assertTrue("No Hall/Studio reverb tail allowed after 35ms (was $tailDb dB)", tailDb < -35.0)
    }

    @Test
    fun softLimiterPreventsDigitalClipping() {
        val n = 24_000
        val inL = DoubleArray(n) { i -> 0.99 * sin(2 * PI * 1_000.0 * i / sr) }
        val inR = DoubleArray(n) { i -> -0.99 * sin(2 * PI * 1_000.0 * i / sr) }
        val (oL, oR) = runDsp(inL, inR, enabled = true)
        var peak = 0.0
        for (i in oL.indices) peak = maxOf(peak, abs(oL[i]), abs(oR[i]))
        println("AB_LIMITER: maxPeak=${"%.4f".format(peak)}")
        assertTrue("Soft limiter must keep output below 1.0 FS (peak=$peak)", peak <= 1.0)
    }

    @Test
    fun toggleRampHasNoClick() {
        val dsp = BinauralSpatialDsp(sr)
        dsp.snapEnabled(false)
        val pair = FloatArray(2)
        var prev = 0f
        var maxJump = 0f
        for (i in 0 until 4_000) {
            if (i == 1_000) dsp.setEnabled(true)
            if (i == 3_000) dsp.setEnabled(false)
            val x = (0.3 * sin(2 * PI * 440.0 * i / sr)).toFloat()
            dsp.processFrame(x, x * 0.6f, pair)
            if (i > 10) maxJump = maxOf(maxJump, abs(pair[0] - prev))
            prev = pair[0]
        }
        println("AB_TOGGLE: maxSampleJump=${"%.4f".format(maxJump)}")
        assertTrue("Toggle crossfade must be click-free (maxJump=$maxJump)", maxJump < 0.08f)
    }
}
