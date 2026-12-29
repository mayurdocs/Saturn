package com.music.saturn.backend

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class YouTubeHistoryReporterTest {

    @Test
    fun checkpointScheduleProgressesCleanly() {
        assertEquals(10L, PlaybackReportPolicy.nextWatchtimeCheckpoint(0L))
        assertEquals(30L, PlaybackReportPolicy.nextWatchtimeCheckpoint(10L))
        assertEquals(60L, PlaybackReportPolicy.nextWatchtimeCheckpoint(30L))
        assertEquals(120L, PlaybackReportPolicy.nextWatchtimeCheckpoint(60L))
        assertEquals(180L, PlaybackReportPolicy.nextWatchtimeCheckpoint(120L))
    }

    @Test
    fun meaningfulPlayDistinguishesSkipFromRealListenAndCompletion() {
        // Immediate skip does not trigger Home refresh.
        assertFalse(PlaybackReportPolicy.isMeaningfulPlay(listenedSeconds = 2L, durationSeconds = 180L, completed = false))
        assertFalse(PlaybackReportPolicy.isMeaningfulPlay(listenedSeconds = 8L, durationSeconds = 180L, completed = false))

        // Completed track counts even if brief (>= 3s).
        assertTrue(PlaybackReportPolicy.isMeaningfulPlay(listenedSeconds = 12L, durationSeconds = 12L, completed = true))
        assertFalse(PlaybackReportPolicy.isMeaningfulPlay(listenedSeconds = 1L, durationSeconds = 12L, completed = true))

        // Listening >= 25s counts as meaningful.
        assertTrue(PlaybackReportPolicy.isMeaningfulPlay(listenedSeconds = 30L, durationSeconds = 240L, completed = false))

        // Short track heard past 45% (min 10s) counts.
        assertTrue(PlaybackReportPolicy.isMeaningfulPlay(listenedSeconds = 10L, durationSeconds = 20L, completed = false))
    }

    @Test
    fun homeRefreshThrottlePreventsSpam() {
        assertTrue(PlaybackReportPolicy.shouldRefreshHome(lastRefreshMs = 0L, nowMs = 5_000L))
        assertFalse(PlaybackReportPolicy.shouldRefreshHome(lastRefreshMs = 10_000L, nowMs = 30_000L))
        assertTrue(PlaybackReportPolicy.shouldRefreshHome(lastRefreshMs = 10_000L, nowMs = 55_000L))
    }

    @Test
    fun acceptedHttpStatusChecks2xxOnly() {
        assertTrue(PlaybackReportPolicy.isAcceptedHttpStatus(200))
        assertTrue(PlaybackReportPolicy.isAcceptedHttpStatus(204))
        assertFalse(PlaybackReportPolicy.isAcceptedHttpStatus(401))
        assertFalse(PlaybackReportPolicy.isAcceptedHttpStatus(403))
        assertFalse(PlaybackReportPolicy.isAcceptedHttpStatus(-1))
    }
}
