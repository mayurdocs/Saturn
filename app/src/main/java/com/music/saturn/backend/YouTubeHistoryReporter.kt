package com.music.saturn.backend

import android.os.SystemClock
import android.util.Log
import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.innertube.Innertube
import com.music.bitchord.data.innertube.StreamResolver
import com.music.saturn.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.min

/**
 * Pure, testable decision logic for YouTube Music playback-history reporting.
 * Ensures skips, pauses, rapid seeks, and duplicate callbacks are handled accurately.
 */
object PlaybackReportPolicy {
    /** Minimum real audible seconds before we send a watchtime ping on early stop/skip. */
    const val MIN_WATCHTIME_SECONDS = 3L

    /** Minimum real audible seconds for a play to count as meaningful for Home refresh. */
    const val MEANINGFUL_LISTEN_SECONDS = 25L

    /** Fraction of a track that counts as a meaningful listen even for short tracks. */
    const val MEANINGFUL_LISTEN_RATIO = 0.45f

    /** Minimum gap between automatic background Home recommendation refreshes. */
    const val HOME_REFRESH_MIN_INTERVAL_MS = 45_000L

    /** Periodic watchtime checkpoint schedule (in real listened seconds). */
    fun nextWatchtimeCheckpoint(lastReportedSec: Long): Long = when {
        lastReportedSec < 10L -> 10L
        lastReportedSec < 30L -> 30L
        else -> ((lastReportedSec / 60L) + 1L) * 60L
    }

    /** True if the track was heard enough to warrant refreshing signed-in Home recommendations. */
    fun isMeaningfulPlay(
        listenedSeconds: Long,
        durationSeconds: Long,
        completed: Boolean,
    ): Boolean {
        if (completed && listenedSeconds >= MIN_WATCHTIME_SECONDS) return true
        if (listenedSeconds >= MEANINGFUL_LISTEN_SECONDS) return true
        if (durationSeconds > 0L) {
            return listenedSeconds >= (durationSeconds * MEANINGFUL_LISTEN_RATIO).toLong().coerceAtLeast(10L)
        }
        return false
    }

    /** True if enough time passed since the last background Home refresh. */
    fun shouldRefreshHome(
        lastRefreshMs: Long,
        nowMs: Long,
        minIntervalMs: Long = HOME_REFRESH_MIN_INTERVAL_MS,
    ): Boolean = lastRefreshMs <= 0L || (nowMs - lastRefreshMs) >= minIntervalMs

    /** True when the HTTP status code indicates the stats ping was accepted by YouTube. */
    fun isAcceptedHttpStatus(code: Int): Boolean = code in 200..299
}

/**
 * Reports authentic playback start, `atr`, periodic `watchtime`, and final completion events
 * to YouTube Music using the existing authenticated `Innertube` tracking endpoints.
 *
 * Strictly safe & honest:
 * - No-op for guest users (`Innertube.cookie == null`).
 * - Never fakes history updates if `playbackTracking` returns null or HTTP fails.
 * - Never logs cookies, auth headers, or signed tracking URLs.
 * - Accumulates only *real audible playback seconds* (paused time & seeks do not inflate stats).
 * - Deduplicates repeated `onPlaying` callbacks for the same active play session.
 */
class YouTubeHistoryReporter(
    private val scope: CoroutineScope,
    private val onMeaningfulPlayReported: suspend () -> Unit,
) {
    private class ActiveSession(
        val sessionId: Long,
        val videoId: String,
        val durationSeconds: Long,
        val cpn: String,
        var tracking: Innertube.PlaybackTracking? = null,
        var playbackPingSent: Boolean = false,
        var atrPingSent: Boolean = false,
        var finalPingSent: Boolean = false,
        var isPlaying: Boolean = true,
        var playingSinceElapsedMs: Long = 0L,
        var accumulatedMs: Long = 0L,
        var lastWatchtimeReportedSec: Long = 0L,
        var initJob: Job? = null,
        var tickerJob: Job? = null,
    ) {
        fun snapshotListenedSeconds(nowElapsedMs: Long): Long {
            val liveExtra = if (isPlaying && playingSinceElapsedMs > 0L) {
                (nowElapsedMs - playingSinceElapsedMs).coerceAtLeast(0L)
            } else 0L
            val totalSec = (accumulatedMs + liveExtra) / 1000L
            return if (durationSeconds > 0L) min(totalSec, durationSeconds) else totalSec
        }

        fun freezeElapsed(nowElapsedMs: Long) {
            if (isPlaying && playingSinceElapsedMs > 0L) {
                accumulatedMs += (nowElapsedMs - playingSinceElapsedMs).coerceAtLeast(0L)
                playingSinceElapsedMs = 0L
            }
            isPlaying = false
        }

        fun resumeElapsed(nowElapsedMs: Long) {
            if (!isPlaying) {
                isPlaying = true
                playingSinceElapsedMs = nowElapsedMs
            }
        }
    }

    private val mutex = Mutex()
    private var nextSessionId = 1L
    private var current: ActiveSession? = null
    private var lastHomeRefreshElapsedMs = 0L

    /**
     * Call when a track is genuinely audible (`player.isPlaying == true`).
     * Duplicate calls for the same active `videoId` resume elapsed timing instead of creating
     * a duplicate YouTube history entry.
     */
    fun onTrackPlaying(videoId: String?, durationMs: Long) {
        val vid = videoId?.trim().takeIf { !it.isNullOrBlank() } ?: return
        if (Innertube.cookie.isNullOrBlank()) return
        val now = SystemClock.elapsedRealtime()
        val durationSec = (durationMs / 1000L).coerceAtLeast(0L)

        scope.launch {
            var toFinalize: ActiveSession? = null
            var toStart: ActiveSession? = null
            mutex.withLock {
                val active = current
                if (active != null && active.videoId == vid && !active.finalPingSent) {
                    active.resumeElapsed(now)
                    return@withLock
                }
                if (active != null && !active.finalPingSent) {
                    active.freezeElapsed(now)
                    active.finalPingSent = true
                    active.tickerJob?.cancel()
                    active.initJob?.cancel()
                    toFinalize = active
                }
                val fresh = ActiveSession(
                    sessionId = nextSessionId++,
                    videoId = vid,
                    durationSeconds = durationSec,
                    cpn = Innertube.newCpn(),
                    isPlaying = true,
                    playingSinceElapsedMs = now,
                )
                current = fresh
                toStart = fresh
            }
            toFinalize?.let { finalizeSession(it, completed = false, nowElapsedMs = now) }
            toStart?.let { startSession(it) }
        }
    }

    /** Call when playback pauses or enters a non-audible state without changing tracks. */
    fun onTrackPaused() {
        val now = SystemClock.elapsedRealtime()
        scope.launch {
            val pending = mutex.withLock {
                val active = current ?: return@withLock null
                if (active.finalPingSent || !active.isPlaying) return@withLock null
                active.freezeElapsed(now)
                val listenedSec = active.snapshotListenedSeconds(now)
                val shouldSend = active.playbackPingSent &&
                    active.tracking?.watchtimeUrl != null &&
                    listenedSec >= PlaybackReportPolicy.MIN_WATCHTIME_SECONDS &&
                    listenedSec >= active.lastWatchtimeReportedSec + 5L
                if (!shouldSend) return@withLock null
                active.lastWatchtimeReportedSec = listenedSec
                Triple(active.videoId, active.cpn, (active.tracking!!.watchtimeUrl!! to listenedSec))
            } ?: return@launch
            val (videoId, cpn, urlAndSec) = pending
            safePing("watchtime(pause)", videoId) {
                Innertube.pingWatchtime(urlAndSec.first, cpn, urlAndSec.second, final = false)
            }
        }
    }

    /**
     * Call when the active track ends naturally, is skipped, or playback is cleared.
     * Flushes the final `watchtime` ping (`final = 1`) and triggers a debounced signed-in
     * Home refresh if the play was meaningful and actually accepted by YouTube.
     */
    fun onTrackEndedOrChanged(videoId: String? = null, completed: Boolean) {
        val now = SystemClock.elapsedRealtime()
        scope.launch {
            val toFinalize: ActiveSession? = mutex.withLock {
                val active = current ?: return@withLock null
                if (videoId != null && active.videoId != videoId) return@withLock null
                if (active.finalPingSent) return@withLock null
                active.freezeElapsed(now)
                active.finalPingSent = true
                active.tickerJob?.cancel()
                active.initJob?.cancel()
                current = null
                active
            }
            toFinalize?.let { finalizeSession(it, completed = completed, nowElapsedMs = now) }
        }
    }

    /** Cancels in-flight tracking cleanly when signing out or switching Google accounts. */
    fun onSessionChanged() {
        scope.launch {
            mutex.withLock {
                current?.let {
                    it.finalPingSent = true
                    it.tickerJob?.cancel()
                    it.initJob?.cancel()
                }
                current = null
                lastHomeRefreshElapsedMs = 0L
            }
        }
    }

    private fun startSession(session: ActiveSession) {
        session.initJob = scope.launch {
            try {
                if (Innertube.cookie.isNullOrBlank()) return@launch
                var sts = runCatching { StreamResolver.signatureTimestamp(session.videoId) }.getOrNull()
                var tracking = runCatching { Innertube.playbackTracking(session.videoId, sts) }
                    .onFailure {
                        if (it is CancellationException) throw it
                        logW("playbackTracking failed for ${session.videoId}: ${it.javaClass.simpleName}")
                    }
                    .getOrNull()
                if (tracking == null) {
                    // YouTube may have rolled base.js; retry once with a fresh signatureTimestamp.
                    StreamResolver.invalidateSignatureTimestamp()
                    sts = runCatching { StreamResolver.signatureTimestamp(session.videoId, forceRefresh = true) }.getOrNull()
                    if (sts != null) {
                        tracking = runCatching { Innertube.playbackTracking(session.videoId, sts) }.getOrNull()
                    }
                }
                if (tracking == null) {
                    logW("no playbackTracking returned for ${session.videoId} (sts=${sts ?: "none"})")
                    return@launch
                }

                // Abort if track switched or signed out while fetching tracking block.
                val stillActive = mutex.withLock {
                    if (current?.sessionId != session.sessionId || session.finalPingSent) {
                        false
                    } else {
                        session.tracking = tracking
                        true
                    }
                }
                if (!stillActive) return@launch

                val status = safePing("playback", session.videoId) {
                    Innertube.pingPlayback(tracking.playbackUrl, session.cpn)
                }
                if (PlaybackReportPolicy.isAcceptedHttpStatus(status)) {
                    session.playbackPingSent = true
                    logD("history start accepted ($status) for ${session.videoId}")
                    startTicker(session, tracking)
                } else {
                    logW("history start rejected (HTTP $status) for ${session.videoId}")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                logW("startSession error for ${session.videoId}: ${t.javaClass.simpleName}")
            }
        }
    }

    private fun startTicker(session: ActiveSession, tracking: Innertube.PlaybackTracking) {
        session.tickerJob = scope.launch {
            while (currentCoroutineContext().isActive && !session.finalPingSent) {
                delay(2_000L)
                val now = SystemClock.elapsedRealtime()
                val isStillCurrent = mutex.withLock { current?.sessionId == session.sessionId && !session.finalPingSent }
                if (!isStillCurrent) return@launch
                val listenedSec = session.snapshotListenedSeconds(now)

                // Leg 2: `atr` ping a few seconds into real audible playback.
                val atrUrl = tracking.atrUrl
                if (!session.atrPingSent && atrUrl != null && listenedSec >= tracking.atrAfterSeconds) {
                    session.atrPingSent = true
                    val code = safePing("atr", session.videoId) { Innertube.pingAtr(atrUrl, session.cpn) }
                    logD("history atr ($code) at ${listenedSec}s for ${session.videoId}")
                }

                // Leg 3: periodic `watchtime` checkpoint while playing.
                val watchUrl = tracking.watchtimeUrl
                val nextCheckpoint = PlaybackReportPolicy.nextWatchtimeCheckpoint(session.lastWatchtimeReportedSec)
                if (watchUrl != null && listenedSec >= nextCheckpoint && session.isPlaying) {
                    session.lastWatchtimeReportedSec = listenedSec
                    val code = safePing("watchtime", session.videoId) {
                        Innertube.pingWatchtime(watchUrl, session.cpn, listenedSec, final = false)
                    }
                    logD("history watchtime ($code) at ${listenedSec}s for ${session.videoId}")
                }
            }
        }
    }

    private suspend fun finalizeSession(
        session: ActiveSession,
        completed: Boolean,
        nowElapsedMs: Long,
    ) {
        val tracking = session.tracking
        if (!session.playbackPingSent || tracking == null) return

        val finalSec = session.snapshotListenedSeconds(nowElapsedMs)
        var finalAccepted = session.playbackPingSent
        val watchUrl = tracking.watchtimeUrl
        if (watchUrl != null && finalSec >= PlaybackReportPolicy.MIN_WATCHTIME_SECONDS) {
            val code = safePing("watchtime(final)", session.videoId) {
                Innertube.pingWatchtime(watchUrl, session.cpn, finalSec, final = true)
            }
            finalAccepted = PlaybackReportPolicy.isAcceptedHttpStatus(code)
            logD("history final ($code) at ${finalSec}s completed=$completed for ${session.videoId}")
        }

        val meaningful = finalAccepted && PlaybackReportPolicy.isMeaningfulPlay(
            listenedSeconds = finalSec,
            durationSeconds = session.durationSeconds,
            completed = completed,
        )
        if (meaningful && !Innertube.cookie.isNullOrBlank()) {
            YtMusicRepository.invalidateHistoryCache()
            val shouldRefresh = mutex.withLock {
                if (PlaybackReportPolicy.shouldRefreshHome(lastHomeRefreshElapsedMs, nowElapsedMs)) {
                    lastHomeRefreshElapsedMs = nowElapsedMs
                    true
                } else false
            }
            if (shouldRefresh) {
                runCatching { onMeaningfulPlayReported() }
                    .onFailure {
                        if (it is CancellationException) throw it
                        logW("background Home refresh failed: ${it.javaClass.simpleName}")
                    }
            }
        }
    }

    private suspend fun safePing(kind: String, videoId: String, block: suspend () -> Int): Int {
        return try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            logW("$kind ping failed for $videoId: ${t.javaClass.simpleName}")
            -1
        }
    }

    private fun logD(msg: String) {
        if (BuildConfig.DEBUG) Log.d(TAG, msg)
    }

    private fun logW(msg: String) {
        if (BuildConfig.DEBUG) Log.w(TAG, msg)
    }

    companion object {
        private const val TAG = "YtHistoryReporter"
    }
}
