package com.music.bitchord.data.lyrics

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SmartLyricsSelectorTest {

    @Before
    fun setUp() {
        SmartLyricsSelector.resetTelemetry()
    }

    private fun syllableLine(index: Int, startMs: Long): LyricLine {
        val w1 = LyricWord(
            startMs = startMs,
            endMs = startMs + 600L,
            text = "Hello",
            syllables = listOf(
                LyricSyllable(startMs, startMs + 250L, 0, 2),
                LyricSyllable(startMs + 250L, startMs + 600L, 2, 5),
            ),
        )
        val w2 = LyricWord(
            startMs = startMs + 650L,
            endMs = startMs + 1_300L,
            text = "world",
            syllables = listOf(
                LyricSyllable(startMs + 650L, startMs + 950L, 0, 3),
                LyricSyllable(startMs + 950L, startMs + 1_300L, 3, 5),
            ),
        )
        return LyricLine(timeMs = startMs, text = "Hello world $index", words = listOf(w1, w2))
    }

    private fun lineSynced(index: Int, startMs: Long, text: String = "Line number $index here"): LyricLine =
        LyricLine(timeMs = startMs, text = text, sungUntilMs = startMs + 3_000L)

    @Test
    fun rejectsTinyStubOnFullLengthSong() {
        val stub = listOf(LyricLine(timeMs = 1_000L, text = "Hi"), LyricLine(timeMs = 2_000L, text = "Bye"))
        assertNull(SmartLyricsSelector.evaluate(LyricsSource.LRCLIB, stub, durationMs = 180_000L))
    }

    @Test
    fun syllableFullBeatsLineSyncAndPlain() {
        val dur = 180_000L
        val syl = (0 until 12).map { syllableLine(it, 10_000L + it * 12_000L) }
        val line = (0 until 12).map { lineSynced(it, 10_000L + it * 12_000L) }
        val plain = (0 until 12).map { LyricLine(timeMs = 0L, text = "Untimed line $it") }

        val sSyl = SmartLyricsSelector.evaluate(LyricsSource.BINI_LYRICS, syl, dur)!!
        val sLine = SmartLyricsSelector.evaluate(LyricsSource.LRCLIB, line, dur)!!
        val sPlain = SmartLyricsSelector.evaluate(LyricsSource.GENIUS, plain, dur)!!

        assertEquals(SmartLyricsSelector.SyncTier.SYLLABLE_FULL, sSyl.tier)
        assertEquals(SmartLyricsSelector.SyncTier.LINE_SYNC, sLine.tier)
        assertEquals(SmartLyricsSelector.SyncTier.PLAIN, sPlain.tier)
        assertTrue(sSyl.totalScore > sLine.totalScore)
        assertTrue(sLine.totalScore > sPlain.totalScore)
    }

    @Test
    fun spamAndCorruptOrderArePenalized() {
        val dur = 120_000L
        val clean = (0 until 10).map { lineSynced(it, 5_000L + it * 10_000L) }
        val spammy = (0 until 10).map { i ->
            if (i < 4) lineSynced(i, 5_000L + (9 - i) * 10_000L, "Synced by www.spam-lyrics.com")
            else lineSynced(i, 5_000L + i * 10_000L)
        }

        val sClean = SmartLyricsSelector.evaluate(LyricsSource.LRCLIB, clean, dur)!!
        val sSpam = SmartLyricsSelector.evaluate(LyricsSource.KUGOU, spammy, dur)!!

        assertTrue(sSpam.spamPenalty > 0)
        assertTrue(sClean.totalScore > sSpam.totalScore)
    }

    @Test
    fun fastSyllableWinnerDoesNotWaitForSlowDeadProvider() = runBlocking {
        val dur = 180_000L
        val sylLines = (0 until 10).map { syllableLine(it, 5_000L + it * 15_000L) }

        val slowDead = async {
            delay(4_000L)
            null
        }
        val fastGood = async {
            delay(40L)
            LyricsRepository.Result(LyricsSource.UNISON, sylLines)
        }

        var geniusStarted = false
        val lazyGenius = async(start = CoroutineStart.LAZY) {
            geniusStarted = true
            LyricsRepository.Result(LyricsSource.GENIUS, listOf(LyricLine(0L, "Plain")))
        }

        val startMs = System.currentTimeMillis()
        val picked = SmartLyricsSelector.selectBest(
            racing = listOf(
                LyricsSource.LRC_RED to slowDead,
                LyricsSource.UNISON to fastGood,
                LyricsSource.GENIUS to lazyGenius,
            ),
            prioritizeSyllableSync = true,
            durationMs = dur,
        )
        val elapsedMs = System.currentTimeMillis() - startMs

        assertNotNull(picked)
        assertEquals(LyricsSource.UNISON, picked!!.first.source)
        assertTrue("Expected fast return (< 1200ms), got ${elapsedMs}ms", elapsedMs < 1_200L)
        assertFalse("Lazy Genius should NOT start when synced lyrics win!", geniusStarted)
        slowDead.cancel()
        lazyGenius.cancel()
    }

    @Test
    fun geniusRunsOnlyWhenAllSyncedProvidersMiss() = runBlocking {
        val dur = 120_000L
        val miss = CompletableDeferred<LyricsRepository.Result?>(null)
        val plain = (0 until 8).map { LyricLine(0L, "Fallback lyric line $it") }
        val lazyGenius = async(start = CoroutineStart.LAZY) {
            LyricsRepository.Result(LyricsSource.GENIUS, plain)
        }

        val picked = SmartLyricsSelector.selectBest(
            racing = listOf(
                LyricsSource.LRCLIB to miss,
                LyricsSource.GENIUS to lazyGenius,
            ),
            prioritizeSyllableSync = true,
            durationMs = dur,
        )

        assertNotNull(picked)
        assertEquals(LyricsSource.GENIUS, picked!!.first.source)
        assertEquals(SmartLyricsSelector.SyncTier.PLAIN, picked.second.tier)
    }

    @Test
    fun circuitBreakerCoolsDownAfterThreeMissesAndRecoversOnHit() {
        val now = 100_000L
        assertFalse(SmartLyricsSelector.isCoolingDown(LyricsSource.KUGOU, now))
        repeat(2) { SmartLyricsSelector.recordOutcome(LyricsSource.KUGOU, 500L, null, now) }
        assertFalse(SmartLyricsSelector.isCoolingDown(LyricsSource.KUGOU, now))
        SmartLyricsSelector.recordOutcome(LyricsSource.KUGOU, 500L, null, now)
        assertTrue(SmartLyricsSelector.isCoolingDown(LyricsSource.KUGOU, now + 5_000L))
        assertFalse(SmartLyricsSelector.isCoolingDown(LyricsSource.KUGOU, now + 65_000L))

        val lines = (0 until 8).map { lineSynced(it, 5_000L + it * 10_000L) }
        val verdict = SmartLyricsSelector.evaluate(LyricsSource.KUGOU, lines, 120_000L)!!
        SmartLyricsSelector.recordOutcome(LyricsSource.KUGOU, 220L, verdict, now + 10_000L)
        assertFalse(SmartLyricsSelector.isCoolingDown(LyricsSource.KUGOU, now + 10_000L))
    }

    @Test
    fun consensusBonusRewardsMatchingIndependentProviders() {
        val dur = 160_000L
        val aLines = (0 until 10).map { lineSynced(it, 8_000L + it * 12_000L) }
        val bLines = (0 until 10).map { lineSynced(it, 8_500L + it * 12_000L) }
        val va = SmartLyricsSelector.evaluate(LyricsSource.LRCLIB, aLines, dur)!!
        val vb = SmartLyricsSelector.evaluate(LyricsSource.YOUTUBE_MUSIC, bLines, dur)!!
        val boosted = SmartLyricsSelector.applyConsensus(va, listOf(va, vb))
        assertEquals(40, boosted.consensusBonus)
        assertTrue(boosted.totalScore > va.totalScore)
    }

    @Test
    fun symbolOnlyLinesAreRejected() {
        val noise = (0 until 10).map { LyricLine(timeMs = it * 4_000L, text = "♪ ... —") }
        assertNull(SmartLyricsSelector.evaluate(LyricsSource.YOUTUBE_MUSIC, noise, 120_000L))
    }
}
