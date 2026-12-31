package com.music.bitchord.data.lyrics

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class LyricsSyncScoringTest {

    private fun syllableLine(startMs: Long, text: String = "Forevermore"): LyricLine {
        val word = LyricWord(
            startMs = startMs,
            endMs = startMs + 1_200L,
            text = text,
            syllables = listOf(
                LyricSyllable(startMs, startMs + 400L, 0, 4),
                LyricSyllable(startMs + 400L, startMs + 1_200L, 4, text.length),
            ),
        )
        return LyricLine(timeMs = startMs, text = text, words = listOf(word))
    }

    private fun wordLine(startMs: Long, text: String = "Hello world"): LyricLine =
        LyricLine(
            timeMs = startMs,
            text = text,
            words = listOf(
                LyricWord(startMs, startMs + 400L, "Hello"),
                LyricWord(startMs + 400L, startMs + 900L, "world"),
            ),
        )

    private fun timedLine(startMs: Long, text: String = "Line lyric"): LyricLine =
        LyricLine(timeMs = startMs, text = text)

    @Test
    fun `pick prefers full syllable sync over partial word sync from higher priority provider`() = runBlocking {
        val partial = LyricsRepository.Result(
            source = LyricsSource.LRC_RED,
            lines = listOf(
                wordLine(1_000L),
                timedLine(4_000L),
                timedLine(8_000L),
                timedLine(12_000L),
                timedLine(16_000L),
            ),
        )
        val fullSyllable = LyricsRepository.Result(
            source = LyricsSource.BETTER_LYRICS,
            lines = listOf(
                syllableLine(1_000L),
                syllableLine(4_000L),
                syllableLine(8_000L),
                syllableLine(12_000L),
                syllableLine(16_000L),
            ),
        )

        val picked = LyricsRepository.pick(
            racing = listOf(
                LyricsSource.LRC_RED to suspend { partial },
                LyricsSource.BETTER_LYRICS to suspend { fullSyllable },
            ),
            prioritizeSyllableSync = true,
            durationMs = 180_000L,
        )

        assertNotNull(picked)
        assertEquals(LyricsSource.BETTER_LYRICS, picked?.source)
    }

    @Test
    fun `pick skips lazy Genius when a line-synced result already won`() = runBlocking {
        var geniusCalled = false
        val lineSynced = LyricsRepository.Result(
            source = LyricsSource.LRCLIB,
            lines = listOf(timedLine(1_000L), timedLine(5_000L), timedLine(9_000L)),
        )
        val picked = LyricsRepository.pick(
            racing = listOf(
                LyricsSource.LRCLIB to suspend { lineSynced },
                LyricsSource.GENIUS to suspend {
                    geniusCalled = true
                    LyricsRepository.Result(LyricsSource.GENIUS, listOf(LyricLine(0L, "plain")))
                },
            ),
            prioritizeSyllableSync = true,
            durationMs = 180_000L,
        )

        assertEquals(LyricsSource.LRCLIB, picked?.source)
        assertEquals(false, geniusCalled)
    }

    @Test
    fun `scoreLines rejects single bogus line on full-length track`() {
        val score = LyricsRepository.scoreLines(
            lines = listOf(timedLine(1_000L, "Only one line")),
            durationMs = 200_000L,
        )
        assertNull(score)
    }
}
