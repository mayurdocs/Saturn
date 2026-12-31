package com.music.bitchord.data.lyrics

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

/**
 * High-speed, self-healing multi-factor lyrics provider decision engine.
 *
 * Capabilities:
 * 1. **Completion-order racing:** Never stalls behind a dead or slow high-priority source.
 * 2. **Multi-factor quality scoring (0..1000):**
 *    - Sync precision (Syllable > Word > Partial Word > Line > Plain)
 *    - Real duration coverage & stub rejection
 *    - Timestamp monotonicity & spread integrity
 *    - Spam/watermark & duplicate-line cleanliness filter
 *    - Symbol-only row filtering (no fake inflated line counts)
 *    - Word/syllable timing depth (`endMs > startMs`)
 * 3. **Multi-source consensus bonus (+40):** Rewards results whose start timing (±2.0s) and
 *    line count (±30%) agree with at least one other independent provider, preventing wrong-edit
 *    or cover mismatches!
 * 4. **Adaptive per-provider circuit breaker:** Temporarily cools down a host for 60s after
 *    3 consecutive failures/timeouts so dead mirrors stop wasting sockets, DNS & battery.
 * 5. **Empirical speed & quality reputation (EMA):** Continuously favors fast, clean hosts.
 * 6. **Lazy plain-text fallbacks (`Lyrics.ovh` + `Genius`):** Only invoked if every synced
 *    provider misses.
 */
object SmartLyricsSelector {

    /** Quality tier ordered from worst (plain) to peak (full syllable-synced TTML). */
    enum class SyncTier(val rank: Int, val basePoints: Int) {
        PLAIN(0, 40),
        LINE_SYNC(1, 150),
        WORD_PARTIAL(2, 240),
        WORD_FULL(3, 360),
        SYLLABLE_FULL(4, 460),
    }

    /** Full transparent breakdown of why a candidate earned its score. */
    data class QualityVerdict(
        val source: LyricsSource,
        val tier: SyncTier,
        val totalScore: Int,
        val coveragePercent: Int,
        val wordPercent: Int,
        val syllablePercent: Int,
        val hasDurationSanity: Boolean,
        val monotonicPercent: Int,
        val spamPenalty: Int,
        val consensusBonus: Int,
        val firstSungMs: Long,
        val lineCount: Int,
        val latencyMs: Long,
    ) : Comparable<QualityVerdict> {
        val isPeakSyllable: Boolean
            get() = tier == SyncTier.SYLLABLE_FULL && hasDurationSanity && totalScore >= 760

        val isHighWordSync: Boolean
            get() = tier == SyncTier.WORD_FULL && hasDurationSanity && totalScore >= 660

        val isUsableSynced: Boolean
            get() = tier.rank >= SyncTier.LINE_SYNC.rank && hasDurationSanity && totalScore >= 260

        override fun compareTo(other: QualityVerdict): Int {
            val byScore = totalScore.compareTo(other.totalScore)
            if (byScore != 0) return byScore
            val byTier = tier.rank.compareTo(other.tier.rank)
            if (byTier != 0) return byTier
            return other.latencyMs.compareTo(latencyMs)
        }
    }

    /** Rolling empirical reputation + circuit-breaker state per provider. */
    private data class ProviderStats(
        val attempts: Int = 0,
        val hits: Int = 0,
        val consecutiveMisses: Int = 0,
        val cooldownUntilMs: Long = 0L,
        val emaLatencyMs: Double = 1_100.0,
        val emaQuality: Double = 360.0,
    ) {
        val hitRate: Double get() = if (attempts == 0) 0.5 else hits.toDouble() / attempts.toDouble()

        val reputationBonus: Int
            get() {
                if (attempts < 2) return 20
                val speedScore = (1.0 - ((emaLatencyMs - 200.0) / 2_600.0)).coerceIn(0.0, 1.0) * 24.0
                val reliabilityScore = hitRate.coerceIn(0.0, 1.0) * 20.0
                val qualityScore = (emaQuality / 900.0).coerceIn(0.0, 1.0) * 16.0
                return (speedScore + reliabilityScore + qualityScore).toInt().coerceIn(0, 60)
            }
    }

    private const val INSTANT_SYLLABLE_THRESHOLD = 760
    private const val WORD_UPGRADE_WINDOW_MS = 850L
    private const val LINE_UPGRADE_WINDOW_MS = 1_350L
    private const val HARD_RACE_TIMEOUT_MS = 4_800L
    private const val EMA_ALPHA = 0.25
    private const val CIRCUIT_FAIL_THRESHOLD = 3
    private const val CIRCUIT_COOLDOWN_MS = 60_000L
    private const val CONSENSUS_BONUS = 40

    private val LAZY_FALLBACKS = setOf(LyricsSource.LYRICS_OVH, LyricsSource.GENIUS)

    private val SPAM_MARKERS = listOf(
        "synced by",
        "lyrics by",
        "created by",
        "lrcmaker",
        "lrc editor",
        "musixmatch",
        "qq.com",
        "kugou",
        "netease",
        "www.",
        "http://",
        "https://",
        "transcribed by",
        "uploaded by",
    )

    private val providerStats = ConcurrentHashMap<LyricsSource, ProviderStats>()

    /** True if this provider recently failed repeatedly and is on temporary cooldown. */
    fun isCoolingDown(source: LyricsSource, nowMs: Long = System.currentTimeMillis()): Boolean {
        val until = providerStats[source]?.cooldownUntilMs ?: return false
        return nowMs < until
    }

    /** Records an observed provider attempt so future races favor fast, reliable sources. */
    fun recordOutcome(
        source: LyricsSource,
        latencyMs: Long,
        verdict: QualityVerdict?,
        nowMs: Long = System.currentTimeMillis(),
    ) {
        providerStats.compute(source) { _, prev ->
            val p = prev ?: ProviderStats()
            val safeLat = latencyMs.coerceIn(20L, 10_000L).toDouble()
            if (verdict == null) {
                val misses = p.consecutiveMisses + 1
                val cooldown = if (misses >= CIRCUIT_FAIL_THRESHOLD) nowMs + CIRCUIT_COOLDOWN_MS else p.cooldownUntilMs
                p.copy(
                    attempts = p.attempts + 1,
                    consecutiveMisses = misses,
                    cooldownUntilMs = cooldown,
                    emaLatencyMs = p.emaLatencyMs * (1.0 - EMA_ALPHA) + safeLat * EMA_ALPHA,
                )
            } else {
                p.copy(
                    attempts = p.attempts + 1,
                    hits = p.hits + 1,
                    consecutiveMisses = 0,
                    cooldownUntilMs = 0L,
                    emaLatencyMs = p.emaLatencyMs * (1.0 - EMA_ALPHA) + safeLat * EMA_ALPHA,
                    emaQuality = p.emaQuality * (1.0 - EMA_ALPHA) + verdict.totalScore * EMA_ALPHA,
                )
            }
        }
    }

    /** Clears learned provider telemetry & circuit breakers (used in tests). */
    internal fun resetTelemetry() {
        providerStats.clear()
    }

    /**
     * Multi-factor lyrics quality evaluator.
     * Returns `null` for empty, symbol-only, bogus, or unplayable stub responses.
     */
    fun evaluate(
        source: LyricsSource,
        lines: List<LyricLine>,
        durationMs: Long,
        latencyMs: Long = 0L,
    ): QualityVerdict? {
        val sung = lines.filter { !it.isGap && it.text.any { ch -> ch.isLetterOrDigit() } }
        if (sung.isEmpty()) return null
        if (durationMs > 60_000L && sung.size < 3) return null
        if (durationMs <= 60_000L && sung.size < 2 && sung.first().text.length < 6) return null

        val lastStartMs = sung.maxOf { it.timeMs }
        val firstStartMs = sung.minOf { it.timeMs }
        val spreadMs = (lastStartMs - firstStartMs).coerceAtLeast(0L)

        // 1) Sync precision metrics
        val timedCount = sung.count { it.timeMs > 0L || it.words.isNotEmpty() || it.sungUntilMs != null }
        val wordLines = sung.count { it.isWordSynced }
        val validWordEnds = sung.count { l -> l.words.isNotEmpty() && l.words.any { it.endMs > it.startMs } }
        val syllableLines = sung.count { line -> line.words.any { it.syllables.size >= 2 } }
        val lineEndsCount = sung.count { it.sungUntilMs != null && it.sungUntilMs > it.timeMs }

        val syllablePct = (syllableLines * 100) / sung.size
        val wordPct = (wordLines * 100) / sung.size
        val timedPct = (timedCount * 100) / sung.size

        val tier = when {
            syllablePct >= 35 && wordPct >= 70 -> SyncTier.SYLLABLE_FULL
            wordPct >= 60 -> SyncTier.WORD_FULL
            wordLines > 0 -> SyncTier.WORD_PARTIAL
            timedCount > 0 -> SyncTier.LINE_SYNC
            else -> SyncTier.PLAIN
        }

        // 2) Duration coverage & sanity check
        val coveragePct = if (durationMs > 0L && tier != SyncTier.PLAIN) {
            ((lastStartMs * 100L) / durationMs).toInt().coerceIn(0, 200)
        } else {
            if (tier == SyncTier.PLAIN) 0 else 75
        }
        val durationSanity = when {
            durationMs <= 0L || tier == SyncTier.PLAIN -> true
            lastStartMs > durationMs + 35_000L -> false
            durationMs > 60_000L && sung.size < 4 && coveragePct < 25 -> false
            else -> true
        }
        val coveragePoints = when {
            tier == SyncTier.PLAIN -> 0
            durationMs <= 0L -> 95
            coveragePct in 62..108 -> 180
            coveragePct in 45..61 -> 115
            coveragePct in 109..122 -> 90
            coveragePct in 28..44 -> 15
            coveragePct > 122 -> -140
            durationMs > 60_000L -> -240
            else -> 40
        }

        // 3) Timestamp monotonicity & spread integrity
        var orderedPairs = 0
        var totalPairs = 0
        if (tier != SyncTier.PLAIN && sung.size >= 2) {
            for (i in 1 until sung.size) {
                totalPairs++
                if (sung[i].timeMs >= sung[i - 1].timeMs) orderedPairs++
            }
        }
        val monotonicPct = if (totalPairs > 0) (orderedPairs * 100) / totalPairs else 100
        var integrityPoints = 0
        if (tier != SyncTier.PLAIN) {
            integrityPoints += when {
                monotonicPct >= 98 -> 60
                monotonicPct >= 90 -> 30
                monotonicPct >= 75 -> -20
                else -> -120
            }
            if (durationMs > 45_000L && spreadMs < 5_000L) {
                integrityPoints -= 110
            }
            if (lineEndsCount >= (sung.size / 3).coerceAtLeast(1) || validWordEnds >= (sung.size / 2).coerceAtLeast(1)) {
                integrityPoints += 45
            }
        }

        // 4) Word/syllable timing depth bonus
        val depthPoints = when (tier) {
            SyncTier.SYLLABLE_FULL -> ((syllablePct.coerceAtMost(100) * 55) / 100) + ((wordPct.coerceAtMost(100) * 25) / 100)
            SyncTier.WORD_FULL -> (wordPct.coerceAtMost(100) * 65) / 100
            SyncTier.WORD_PARTIAL -> (wordPct.coerceAtMost(100) * 45) / 100
            SyncTier.LINE_SYNC -> (timedPct.coerceAtMost(100) * 25) / 100
            SyncTier.PLAIN -> 0
        }

        // 5) Cleanliness & spam detection
        val spamHits = sung.count { line ->
            val lower = line.text.lowercase()
            SPAM_MARKERS.any { it in lower }
        }
        var dupConsecutive = 0
        for (i in 1 until sung.size) {
            if (sung[i].text.equals(sung[i - 1].text, ignoreCase = true) && abs(sung[i].timeMs - sung[i - 1].timeMs) < 120L) {
                dupConsecutive++
            }
        }
        val spamPenalty = (spamHits * 45) + (dupConsecutive * 22)
        val densityPoints = when {
            durationMs <= 0L -> if (sung.size >= 8) 65 else 30
            sung.size in 8..160 -> 80
            sung.size in 4..7 -> 35
            sung.size > 160 -> 20
            else -> -30
        }

        // 6) Empirical provider speed + reliability tiebreaker
        val repBonus = providerStats[source]?.reputationBonus ?: 20

        val totalScore = (
            tier.basePoints +
                coveragePoints +
                integrityPoints +
                depthPoints +
                densityPoints +
                repBonus -
                spamPenalty
            ).coerceIn(0, 1000)

        return QualityVerdict(
            source = source,
            tier = tier,
            totalScore = totalScore,
            coveragePercent = if (tier == SyncTier.PLAIN) 0 else coveragePct,
            wordPercent = wordPct,
            syllablePercent = syllablePct,
            hasDurationSanity = durationSanity,
            monotonicPercent = monotonicPct,
            spamPenalty = spamPenalty,
            consensusBonus = 0,
            firstSungMs = firstStartMs,
            lineCount = sung.size,
            latencyMs = latencyMs,
        )
    }

    /**
     * Cross-checks valid synced candidates against each other:
     * if another independent provider agrees on line count (±30%) and start time (±2.0s),
     * returns [CONSENSUS_BONUS] so authentic tracks beat wrong-edit/cover mismatches.
     */
    internal fun applyConsensus(
        target: QualityVerdict,
        allCandidates: List<QualityVerdict>,
    ): QualityVerdict {
        if (target.tier == SyncTier.PLAIN) return target
        val agreed = allCandidates.any { other ->
            if (other.source == target.source || other.tier == SyncTier.PLAIN) return@any false
            val lineRatio = minOf(other.lineCount, target.lineCount).toFloat() /
                maxOf(other.lineCount, target.lineCount).coerceAtLeast(1).toFloat()
            val startDiff = abs(other.firstSungMs - target.firstSungMs)
            lineRatio >= 0.70f && startDiff <= 2_000L
        }
        if (!agreed || target.consensusBonus >= CONSENSUS_BONUS) return target
        return target.copy(
            consensusBonus = CONSENSUS_BONUS,
            totalScore = (target.totalScore + CONSENSUS_BONUS).coerceAtMost(1000),
        )
    }

    private data class CandidateOutcome(
        val source: LyricsSource,
        val result: LyricsRepository.Result?,
        val verdict: QualityVerdict?,
        val latencyMs: Long,
    )

    /**
     * Completion-order smart race across all launched providers with consensus cross-checking,
     * adaptive upgrade windows, circuit-breaker recording, and lazy plain-text fallbacks.
     */
    suspend fun selectBest(
        racing: List<Pair<LyricsSource, Deferred<LyricsRepository.Result?>>>,
        prioritizeSyllableSync: Boolean,
        durationMs: Long,
        onFastWinner: ((LyricsRepository.Result, QualityVerdict) -> Unit)? = null,
    ): Pair<LyricsRepository.Result, QualityVerdict>? = coroutineScope {
        if (racing.isEmpty()) return@coroutineScope null

        val primary = racing.filter { it.first !in LAZY_FALLBACKS }
        val fallbacks = racing.filter { it.first in LAZY_FALLBACKS }

        val channel = Channel<CandidateOutcome>(capacity = primary.size.coerceAtLeast(1))
        val startedAtMs = System.currentTimeMillis()

        val collectors = primary.map { (source, deferred) ->
            launch {
                val res = try {
                    deferred.await()
                } catch (c: CancellationException) {
                    throw c
                } catch (_: Throwable) {
                    null
                }
                val lat = (System.currentTimeMillis() - startedAtMs).coerceAtLeast(1L)
                val verdict = res?.let { evaluate(source, it.lines, durationMs, lat) }
                recordOutcome(source, lat, verdict)
                channel.trySend(CandidateOutcome(source, res, verdict, lat))
            }
        }

        val accepted = mutableListOf<Pair<LyricsRepository.Result, QualityVerdict>>()
        var bestResult: LyricsRepository.Result? = null
        var bestVerdict: QualityVerdict? = null
        var emittedPreliminary = false
        var remaining = primary.size
        var deadlineMs = startedAtMs + HARD_RACE_TIMEOUT_MS

        try {
            while (remaining > 0) {
                val waitMs = (deadlineMs - System.currentTimeMillis()).coerceAtLeast(0L)
                if (waitMs == 0L && bestResult != null) break

                val incoming = withTimeoutOrNull(waitMs.coerceAtLeast(1L)) {
                    channel.receive()
                } ?: break
                remaining--

                val res = incoming.result ?: continue
                val rawVerdict = incoming.verdict ?: continue
                accepted += res to rawVerdict

                // Recompute best using cross-provider consensus across everything received so far!
                val verdicts = accepted.map { it.second }
                val scored = accepted.map { (r, v) -> r to applyConsensus(v, verdicts) }
                val (winnerRes, winnerVerdict) = scored.maxBy { it.second.totalScore }

                if (bestVerdict == null || winnerVerdict > bestVerdict) {
                    bestResult = winnerRes
                    bestVerdict = winnerVerdict

                    if (!prioritizeSyllableSync && winnerVerdict.isUsableSynced) {
                        return@coroutineScope winnerRes to winnerVerdict
                    }

                    // Peak Apple-grade syllable-synced result → return IMMEDIATELY (zero wait!)
                    if (winnerVerdict.isPeakSyllable && winnerVerdict.totalScore >= INSTANT_SYLLABLE_THRESHOLD) {
                        return@coroutineScope winnerRes to winnerVerdict
                    }

                    val now = System.currentTimeMillis()
                    if (winnerVerdict.isHighWordSync) {
                        deadlineMs = minOf(deadlineMs, now + WORD_UPGRADE_WINDOW_MS)
                        if (!emittedPreliminary) {
                            emittedPreliminary = true
                            onFastWinner?.invoke(winnerRes, winnerVerdict)
                        }
                    } else if (winnerVerdict.isUsableSynced) {
                        deadlineMs = minOf(deadlineMs, now + LINE_UPGRADE_WINDOW_MS)
                        if (!emittedPreliminary) {
                            emittedPreliminary = true
                            onFastWinner?.invoke(winnerRes, winnerVerdict)
                        }
                    }
                }
            }
        } finally {
            collectors.forEach { it.cancel() }
            channel.close()
        }

        if (bestResult != null && bestVerdict != null) {
            return@coroutineScope bestResult to bestVerdict
        }

        // Last-resort lazy plain-text fallbacks (Lyrics.ovh → Genius) ONLY if all synced sources missed.
        for ((source, deferred) in fallbacks) {
            val fStart = System.currentTimeMillis()
            val fRes = runCatching { deferred.await() }.getOrNull()
            val fLat = (System.currentTimeMillis() - fStart).coerceAtLeast(1L)
            val fVerdict = fRes?.let { evaluate(source, it.lines, durationMs, fLat) }
            recordOutcome(source, fLat, fVerdict)
            if (fRes != null && fVerdict != null) {
                return@coroutineScope fRes to fVerdict
            }
        }

        null
    }

    /** Human-readable diagnostic summary of provider decisions for Logcat. */
    fun formatTelemetry(verdict: QualityVerdict): String =
        "Winner=${verdict.source.label} score=${verdict.totalScore} tier=${verdict.tier} " +
            "cov=${verdict.coveragePercent}% word=${verdict.wordPercent}% syl=${verdict.syllablePercent}% " +
            "mono=${verdict.monotonicPercent}% cons=+${verdict.consensusBonus} spam=-${verdict.spamPenalty} " +
            "lat=${verdict.latencyMs}ms lines=${verdict.lineCount}"
}
