package com.music.saturn.backend

import android.content.Context
import com.music.saturn.domain.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.min

/**
 * Multi-signal, persistent, on-device recommendation brain for Saturn.
 *
 * Analyzes far more than raw play counts:
 * - Play starts, completion ratios, replays, and fast skips (< 22 s)
 * - Likes / unlikes and playlist additions
 * - Search queries and clicked search results
 * - Mood chip selections and subscribed artists
 * - Time-of-day taste buckets (Morning / Afternoon / Evening / Late Night)
 * - Recent session momentum and repeat-fatigue cooldowns
 * - Artist diversity interleaving and refresh-epoch discovery rotation
 */
class SaturnRecommendationBrain(context: Context) {

    private val file = File(context.applicationContext.filesDir, "saturn_rec_brain.json")
    private val json = Json { ignoreUnknownKeys = true; isLenient = true; prettyPrint = false }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Any()

    @Volatile
    private var state: BrainState = loadFromDisk()

    @Volatile
    private var saveJob: Job? = null

    @Serializable
    data class SongSignal(
        val songId: String,
        val videoId: String? = null,
        val title: String = "",
        val artistName: String = "",
        val playCount: Int = 0,
        val completeCount: Int = 0,
        val replayCount: Int = 0,
        val skipCount: Int = 0,
        val totalListenMs: Long = 0L,
        val completionSum: Float = 0f,
        val completionSamples: Int = 0,
        val liked: Boolean = false,
        val playlistAdds: Int = 0,
        val searchClicks: Int = 0,
        val lastPlayedAt: Long = 0L,
        val lastSkippedAt: Long = 0L,
        val timeBucketCounts: List<Int> = listOf(0, 0, 0, 0),
    ) {
        val avgCompletion: Float
            get() = if (completionSamples > 0) (completionSum / completionSamples).coerceIn(0f, 1f) else 0.5f
    }

    @Serializable
    data class ArtistSignal(
        val key: String,
        val displayName: String,
        val plays: Int = 0,
        val completions: Int = 0,
        val skips: Int = 0,
        val likes: Int = 0,
        val playlistAdds: Int = 0,
        val searchHits: Int = 0,
        val subscribed: Boolean = false,
        val lastInteractedAt: Long = 0L,
        val timeBucketCounts: List<Int> = listOf(0, 0, 0, 0),
    )

    @Serializable
    data class SearchSignal(
        val query: String,
        val count: Int = 1,
        val lastSearchedAt: Long = 0L,
    )

    @Serializable
    data class MoodSignal(
        val mood: String,
        val count: Int = 1,
        val lastSelectedAt: Long = 0L,
    )

    @Serializable
    data class BrainState(
        val songs: Map<String, SongSignal> = emptyMap(),
        val artists: Map<String, ArtistSignal> = emptyMap(),
        val searches: List<SearchSignal> = emptyList(),
        val moods: Map<String, MoodSignal> = emptyMap(),
        val recentSessionIds: List<String> = emptyList(),
        val refreshEpoch: Int = 0,
    )

    data class DiscoveryProfile(
        val seedVideoIds: List<String>,
        val topArtists: List<String>,
        val discoveryQueries: List<String>,
        val preferredMood: String?,
        val timeBucketLabel: String,
        val refreshEpoch: Int,
        val signature: String,
    )

    // ------------------------------------------------------------------ time buckets

    /** 0 = Morning (5-11), 1 = Afternoon (11-17), 2 = Evening (17-22), 3 = Late Night (22-5). */
    fun currentTimeBucket(nowMs: Long = System.currentTimeMillis()): Int {
        val hour = Calendar.getInstance().apply { timeInMillis = nowMs }.get(Calendar.HOUR_OF_DAY)
        return when (hour) {
            in 5..10 -> 0
            in 11..16 -> 1
            in 17..21 -> 2
            else -> 3
        }
    }

    fun currentTimeBucketLabel(nowMs: Long = System.currentTimeMillis()): String = when (currentTimeBucket(nowMs)) {
        0 -> "Morning"
        1 -> "Afternoon"
        2 -> "Evening"
        else -> "Late Night"
    }

    private fun timeBucketVibeQuery(bucket: Int): String = when (bucket) {
        0 -> "fresh morning music hits"
        1 -> "feel good afternoon hits"
        2 -> "evening chill hits"
        else -> "late night vibes music"
    }

    // ------------------------------------------------------------------ signal ingestion

    fun recordPlayStart(song: Song) {
        if (song.id.isBlank()) return
        val now = System.currentTimeMillis()
        val bucket = currentTimeBucket(now)
        val artistKey = normalizeArtistKey(song.artistName)
        updateState { current ->
            val prev = current.songs[song.id]
            val isReplay = prev != null && prev.lastPlayedAt > 0L && (now - prev.lastPlayedAt) < DAY_MS
            val buckets = incrementBucket(prev?.timeBucketCounts, bucket)
            val updatedSong = (prev ?: SongSignal(songId = song.id)).copy(
                videoId = song.videoId ?: prev?.videoId,
                title = song.title.ifBlank { prev?.title.orEmpty() },
                artistName = song.artistName.ifBlank { prev?.artistName.orEmpty() },
                playCount = (prev?.playCount ?: 0) + 1,
                replayCount = (prev?.replayCount ?: 0) + if (isReplay) 1 else 0,
                lastPlayedAt = now,
                timeBucketCounts = buckets,
            )
            val updatedArtists = if (artistKey.isNotEmpty()) {
                val ap = current.artists[artistKey]
                current.artists + (artistKey to (ap ?: ArtistSignal(artistKey, primaryArtistName(song.artistName))).copy(
                    displayName = primaryArtistName(song.artistName),
                    plays = (ap?.plays ?: 0) + 1,
                    lastInteractedAt = now,
                    timeBucketCounts = incrementBucket(ap?.timeBucketCounts, bucket),
                ))
            } else current.artists

            val nextSession = (listOf(song.id) + current.recentSessionIds.filterNot { it == song.id }).take(MAX_SESSION_IDS)
            current.copy(
                songs = trimSongs(current.songs + (song.id to updatedSong)),
                artists = trimArtists(updatedArtists),
                recentSessionIds = nextSession,
            )
        }
    }

    /** Records true playback outcome: strong completion vs neutral listen vs fast skip (< 22 s). */
    fun recordPlaybackOutcome(
        song: Song,
        listenedMs: Long,
        durationMs: Long,
        wasUserSkip: Boolean,
    ) {
        if (song.id.isBlank() || listenedMs < 1_500L) return
        val now = System.currentTimeMillis()
        val safeDuration = durationMs.coerceAtLeast(30_000L)
        val completion = (listenedMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
        val isComplete = completion >= 0.72f || listenedMs >= 150_000L
        val isFastSkip = wasUserSkip && listenedMs < 22_000L && completion < 0.25f
        val artistKey = normalizeArtistKey(song.artistName)

        updateState { current ->
            val prev = current.songs[song.id] ?: SongSignal(
                songId = song.id,
                videoId = song.videoId,
                title = song.title,
                artistName = song.artistName,
                lastPlayedAt = now,
            )
            val updatedSong = prev.copy(
                videoId = song.videoId ?: prev.videoId,
                title = song.title.ifBlank { prev.title },
                artistName = song.artistName.ifBlank { prev.artistName },
                completeCount = prev.completeCount + if (isComplete) 1 else 0,
                skipCount = prev.skipCount + if (isFastSkip) 1 else 0,
                totalListenMs = prev.totalListenMs + listenedMs,
                completionSum = prev.completionSum + completion,
                completionSamples = prev.completionSamples + 1,
                lastSkippedAt = if (isFastSkip) now else prev.lastSkippedAt,
            )
            val updatedArtists = if (artistKey.isNotEmpty() && (isComplete || isFastSkip)) {
                val ap = current.artists[artistKey] ?: ArtistSignal(artistKey, primaryArtistName(song.artistName))
                current.artists + (artistKey to ap.copy(
                    completions = ap.completions + if (isComplete) 1 else 0,
                    skips = ap.skips + if (isFastSkip) 1 else 0,
                    lastInteractedAt = now,
                ))
            } else current.artists

            current.copy(
                songs = trimSongs(current.songs + (song.id to updatedSong)),
                artists = trimArtists(updatedArtists),
            )
        }
    }

    fun recordLikeChange(song: Song, liked: Boolean) {
        if (song.id.isBlank()) return
        val now = System.currentTimeMillis()
        val bucket = currentTimeBucket(now)
        val artistKey = normalizeArtistKey(song.artistName)
        updateState { current ->
            val prev = current.songs[song.id] ?: SongSignal(
                songId = song.id,
                videoId = song.videoId,
                title = song.title,
                artistName = song.artistName,
            )
            val updatedSong = prev.copy(
                videoId = song.videoId ?: prev.videoId,
                title = song.title.ifBlank { prev.title },
                artistName = song.artistName.ifBlank { prev.artistName },
                liked = liked,
                timeBucketCounts = if (liked) incrementBucket(prev.timeBucketCounts, bucket) else prev.timeBucketCounts,
            )
            val updatedArtists = if (artistKey.isNotEmpty()) {
                val ap = current.artists[artistKey] ?: ArtistSignal(artistKey, primaryArtistName(song.artistName))
                val delta = if (liked) 1 else -1
                current.artists + (artistKey to ap.copy(
                    likes = (ap.likes + delta).coerceAtLeast(0),
                    lastInteractedAt = now,
                ))
            } else current.artists
            current.copy(
                songs = trimSongs(current.songs + (song.id to updatedSong)),
                artists = trimArtists(updatedArtists),
            )
        }
    }

    fun recordPlaylistAdd(song: Song) {
        if (song.id.isBlank()) return
        val now = System.currentTimeMillis()
        val artistKey = normalizeArtistKey(song.artistName)
        updateState { current ->
            val prev = current.songs[song.id] ?: SongSignal(
                songId = song.id,
                videoId = song.videoId,
                title = song.title,
                artistName = song.artistName,
            )
            val updatedSong = prev.copy(
                playlistAdds = prev.playlistAdds + 1,
                lastPlayedAt = maxOf(prev.lastPlayedAt, now),
            )
            val updatedArtists = if (artistKey.isNotEmpty()) {
                val ap = current.artists[artistKey] ?: ArtistSignal(artistKey, primaryArtistName(song.artistName))
                current.artists + (artistKey to ap.copy(
                    playlistAdds = ap.playlistAdds + 1,
                    lastInteractedAt = now,
                ))
            } else current.artists
            current.copy(
                songs = trimSongs(current.songs + (song.id to updatedSong)),
                artists = trimArtists(updatedArtists),
            )
        }
    }

    fun recordSearch(rawQuery: String) {
        val clean = rawQuery.trim().replace(Regex("\\s+"), " ")
        if (clean.length < 2) return
        val now = System.currentTimeMillis()
        updateState { current ->
            val key = clean.lowercase(Locale.ROOT)
            val existing = current.searches.firstOrNull { it.query.lowercase(Locale.ROOT) == key }
            val next = if (existing != null) {
                listOf(existing.copy(count = existing.count + 1, lastSearchedAt = now)) +
                    current.searches.filterNot { it.query.lowercase(Locale.ROOT) == key }
            } else {
                listOf(SearchSignal(query = clean, count = 1, lastSearchedAt = now)) + current.searches
            }
            current.copy(searches = next.take(MAX_SEARCHES))
        }
    }

    fun recordSearchSongClick(query: String, song: Song) {
        if (query.isNotBlank()) recordSearch(query)
        if (song.id.isBlank()) return
        val now = System.currentTimeMillis()
        val artistKey = normalizeArtistKey(song.artistName)
        updateState { current ->
            val prev = current.songs[song.id] ?: SongSignal(
                songId = song.id,
                videoId = song.videoId,
                title = song.title,
                artistName = song.artistName,
            )
            val updatedSong = prev.copy(
                videoId = song.videoId ?: prev.videoId,
                title = song.title.ifBlank { prev.title },
                artistName = song.artistName.ifBlank { prev.artistName },
                searchClicks = prev.searchClicks + 1,
            )
            val updatedArtists = if (artistKey.isNotEmpty()) {
                val ap = current.artists[artistKey] ?: ArtistSignal(artistKey, primaryArtistName(song.artistName))
                current.artists + (artistKey to ap.copy(
                    searchHits = ap.searchHits + 1,
                    lastInteractedAt = now,
                ))
            } else current.artists
            current.copy(
                songs = trimSongs(current.songs + (song.id to updatedSong)),
                artists = trimArtists(updatedArtists),
            )
        }
    }

    fun recordMoodSelected(mood: String) {
        val clean = mood.trim()
        if (clean.isEmpty() || clean.equals("All", ignoreCase = true)) return
        val now = System.currentTimeMillis()
        val key = clean.lowercase(Locale.ROOT)
        updateState { current ->
            val prev = current.moods[key]
            val next = prev?.copy(count = prev.count + 1, lastSelectedAt = now)
                ?: MoodSignal(mood = clean, count = 1, lastSelectedAt = now)
            current.copy(moods = current.moods + (key to next))
        }
    }

    fun recordArtistSubscription(artistName: String, subscribed: Boolean) {
        val key = normalizeArtistKey(artistName)
        if (key.isEmpty()) return
        val now = System.currentTimeMillis()
        updateState { current ->
            val ap = current.artists[key] ?: ArtistSignal(key, primaryArtistName(artistName))
            current.artists + (key to ap.copy(subscribed = subscribed, lastInteractedAt = now))
            current.copy(
                artists = trimArtists(
                    current.artists + (key to ap.copy(subscribed = subscribed, lastInteractedAt = now))
                )
            )
        }
    }

    /** Advances the refresh epoch so pull-to-refresh rotates discovery seeds & surfaces fresh music. */
    fun advanceRefreshEpoch(): Int {
        var nextEpoch = 0
        updateState { current ->
            nextEpoch = (current.refreshEpoch + 1) % 10_000
            current.copy(refreshEpoch = nextEpoch)
        }
        return nextEpoch
    }

    /**
     * Seeds the brain on first launch from the user's onboarding answers (moods, genres,
     * languages, and favorite artists) so Home, Radio, and Mix are tailored from second zero.
     */
    fun seedFromOnboarding(
        moods: List<String>,
        genres: List<String>,
        languages: List<String>,
        artistNames: List<String>,
    ) {
        val now = System.currentTimeMillis()
        updateState { current ->
            val nextMoods = current.moods.toMutableMap()
            moods.forEach { raw ->
                val clean = raw.trim()
                if (clean.isNotEmpty()) {
                    val key = clean.lowercase(Locale.ROOT)
                    val prev = nextMoods[key]
                    nextMoods[key] = prev?.copy(count = prev.count + 3, lastSelectedAt = now)
                        ?: MoodSignal(mood = clean, count = 3, lastSelectedAt = now)
                }
            }

            val nextArtists = current.artists.toMutableMap()
            artistNames.forEach { raw ->
                val key = normalizeArtistKey(raw)
                if (key.isNotEmpty()) {
                    val prev = nextArtists[key]
                    nextArtists[key] = (prev ?: ArtistSignal(key, primaryArtistName(raw))).copy(
                        displayName = primaryArtistName(raw),
                        subscribed = true,
                        likes = maxOf(prev?.likes ?: 0, 2),
                        lastInteractedAt = now,
                    )
                }
            }

            val newSearches = ArrayList<SearchSignal>()
            (languages.take(3) + genres.take(4)).forEach { term ->
                val clean = term.trim()
                if (clean.length >= 2) {
                    newSearches += SearchSignal(query = clean, count = 3, lastSearchedAt = now)
                }
            }
            val mergedSearches = (newSearches + current.searches)
                .distinctBy { it.query.lowercase(Locale.ROOT) }
                .take(MAX_SEARCHES)

            current.copy(
                moods = nextMoods,
                artists = trimArtists(nextArtists),
                searches = mergedSearches,
                refreshEpoch = current.refreshEpoch + 1,
            )
        }
    }

    /** Seeds the brain gently from a signed-in account's real listening history. */
    fun seedFromHistory(songs: List<Song>) {
        if (songs.isEmpty()) return
        val now = System.currentTimeMillis()
        updateState { current ->
            val nextSongs = current.songs.toMutableMap()
            val nextArtists = current.artists.toMutableMap()
            songs.take(40).forEachIndexed { idx, song ->
                if (song.id.isBlank()) return@forEachIndexed
                val ts = now - (idx * 600_000L)
                val prev = nextSongs[song.id]
                nextSongs[song.id] = (prev ?: SongSignal(songId = song.id)).copy(
                    videoId = song.videoId ?: prev?.videoId,
                    title = song.title.ifBlank { prev?.title.orEmpty() },
                    artistName = song.artistName.ifBlank { prev?.artistName.orEmpty() },
                    playCount = maxOf(prev?.playCount ?: 0, 1),
                    completeCount = maxOf(prev?.completeCount ?: 0, 1),
                    lastPlayedAt = maxOf(prev?.lastPlayedAt ?: 0L, ts),
                )
                val ak = normalizeArtistKey(song.artistName)
                if (ak.isNotEmpty()) {
                    val ap = nextArtists[ak]
                    nextArtists[ak] = (ap ?: ArtistSignal(ak, primaryArtistName(song.artistName))).copy(
                        displayName = primaryArtistName(song.artistName),
                        plays = (ap?.plays ?: 0) + 1,
                        completions = (ap?.completions ?: 0) + 1,
                        lastInteractedAt = maxOf(ap?.lastInteractedAt ?: 0L, ts),
                    )
                }
            }
            current.copy(
                songs = trimSongs(nextSongs),
                artists = trimArtists(nextArtists),
                refreshEpoch = current.refreshEpoch + 1,
            )
        }
    }

    fun currentRefreshEpoch(): Int = state.refreshEpoch

    /** Returns a compact taste signature used to auto-refresh Home when the user's taste shifts. */
    fun tasteSignature(): String {
        val snap = state
        val topSongs = snap.songs.values
            .sortedByDescending { it.lastPlayedAt }
            .take(5)
            .joinToString(",") { "${it.songId}:${it.liked}:${it.skipCount}" }
        val topSearch = snap.searches.take(3).joinToString(",") { it.query.lowercase(Locale.ROOT) }
        val topArtist = snap.artists.values
            .sortedByDescending { it.lastInteractedAt }
            .take(3)
            .joinToString(",") { "${it.key}:${it.subscribed}" }
        return "$topSongs|$topSearch|$topArtist|${snap.refreshEpoch}"
    }

    // ------------------------------------------------------------------ discovery profile

    fun buildDiscoveryProfile(
        fallbackRecent: List<Song> = emptyList(),
        fallbackLiked: List<Song> = emptyList(),
        refreshEpoch: Int = state.refreshEpoch,
    ): DiscoveryProfile {
        val snap = state
        val now = System.currentTimeMillis()
        val bucket = currentTimeBucket(now)

        // Score every tracked song with a videoId to choose diverse high-affinity radio seeds.
        val scoredSeeds = ArrayList<Pair<String, Double>>()
        val seedArtists = HashMap<String, String>()
        snap.songs.values.forEach { sig ->
            val vid = sig.videoId?.takeIf { it.isNotBlank() } ?: return@forEach
            val score = songSeedScore(sig, bucket, now)
            if (score > 0.2) {
                scoredSeeds += vid to score
                seedArtists[vid] = normalizeArtistKey(sig.artistName)
            }
        }
        // Include fallback local DB songs in case the user has older plays from before brain tracking.
        (fallbackLiked + fallbackRecent).forEach { song ->
            val vid = song.videoId?.takeIf { it.isNotBlank() } ?: return@forEach
            if (scoredSeeds.none { it.first == vid }) {
                val base = if (fallbackLiked.any { it.id == song.id }) 4.2 else 2.6
                scoredSeeds += vid to base
                seedArtists[vid] = normalizeArtistKey(song.artistName)
            }
        }
        scoredSeeds.sortByDescending { it.second }

        // Rotate window slightly on each pull-to-refresh while keeping top affinity intact.
        val poolSize = scoredSeeds.size.coerceAtLeast(1)
        val rotatedSeeds = if (refreshEpoch > 0 && poolSize > 3) {
            val offset = (refreshEpoch * 2) % min(poolSize, 10)
            scoredSeeds.drop(offset) + scoredSeeds.take(offset)
        } else {
            scoredSeeds
        }

        val chosenSeeds = ArrayList<String>(4)
        val usedSeedArtists = HashSet<String>()
        for ((vid, _) in rotatedSeeds) {
            if (chosenSeeds.size >= 4) break
            val ak = seedArtists[vid].orEmpty()
            if (ak.isEmpty() || usedSeedArtists.add(ak)) {
                chosenSeeds += vid
            }
        }
        for ((vid, _) in rotatedSeeds) {
            if (chosenSeeds.size >= 4) break
            if (vid !in chosenSeeds) chosenSeeds += vid
        }

        // Top artists ranked by decayed multi-signal affinity.
        val rankedArtists = snap.artists.values
            .map { it to artistAffinityScore(it, bucket, now) }
            .filter { it.second > 0.5 && it.first.displayName.isNotBlank() }
            .sortedByDescending { it.second }
            .map { it.first.displayName }

        val rotatedArtists = if (refreshEpoch > 0 && rankedArtists.size > 2) {
            val offset = refreshEpoch % min(rankedArtists.size, 8)
            (rankedArtists.drop(offset) + rankedArtists.take(offset)).take(4)
        } else {
            rankedArtists.take(4)
        }

        // Smart discovery queries: top search intent + time-of-day vibe + favorite mood!
        val topSearchTerms = snap.searches
            .map { it to (it.count * 1.4 + 2.5) * expDecay(now - it.lastSearchedAt, 120.0) }
            .sortedByDescending { it.second }
            .map { it.first.query }
            .take(3)

        val preferredMood = snap.moods.values
            .map { it to it.count * expDecay(now - it.lastSelectedAt, 96.0) }
            .maxByOrNull { it.second }
            ?.takeIf { it.second > 0.6 }
            ?.first?.mood

        val queries = LinkedHashSet<String>()
        if (refreshEpoch % 2 == 0) {
            topSearchTerms.take(2).forEach { queries += "$it official song" }
            preferredMood?.let { queries += "$it music hits" }
            queries += timeBucketVibeQuery(bucket)
        } else {
            preferredMood?.let { queries += "$it new music" }
            queries += timeBucketVibeQuery(bucket)
            topSearchTerms.forEach { queries += "$it songs" }
        }

        return DiscoveryProfile(
            seedVideoIds = chosenSeeds,
            topArtists = rotatedArtists,
            discoveryQueries = queries.toList().take(3),
            preferredMood = preferredMood,
            timeBucketLabel = currentTimeBucketLabel(now),
            refreshEpoch = refreshEpoch,
            signature = tasteSignature(),
        )
    }

    // ------------------------------------------------------------------ ranking engines

    /**
     * Ranks a candidate pool for Home shelves using the full multi-signal brain,
     * applying repeat fatigue, skip suppression, refresh-epoch jitter, and artist interleaving.
     */
    fun rankForHome(
        candidates: List<Song>,
        limit: Int = 25,
        refreshEpoch: Int = state.refreshEpoch,
        allowRecentFavorites: Boolean = false,
        maxPerArtistWindow: Int = 1,
    ): List<Song> {
        if (candidates.isEmpty()) return emptyList()
        val snap = state
        val now = System.currentTimeMillis()
        val bucket = currentTimeBucket(now)
        val searchKeywords = extractTopKeywords(snap.searches, now)

        val scored = candidates.distinctBy { it.id }.map { song ->
            val score = compositeScore(
                song = song,
                snap = snap,
                bucket = bucket,
                now = now,
                searchKeywords = searchKeywords,
                seedSong = null,
                graphBoost = 0.0,
                isMixMode = false,
                applyRepeatFatigue = !allowRecentFavorites,
                refreshEpoch = refreshEpoch,
            )
            song to score
        }.sortedByDescending { it.second }

        // Strongly filter out songs the user has skipped 2+ times recently unless the pool is tiny.
        val filtered = scored.filter { (song, _) -> !isHardSuppressed(song.id, snap, now) }
            .ifEmpty { scored }

        return interleaveByArtist(
            ranked = filtered.map { it.first },
            limit = limit,
            window = 3,
            maxInWindow = maxPerArtistWindow,
        )
    }

    /**
     * Ranks Queue Radio / Start Mix candidates by fusing the seed song's real radio graph
     * with personalized Brain candidates, suppressing fast-skipped tracks & preventing clustering.
     */
    fun rankForRadio(
        seedSong: Song,
        radioCandidates: List<Song>,
        personalCandidates: List<Song> = emptyList(),
        excludeIds: Set<String> = emptySet(),
        isMixMode: Boolean = false,
        limit: Int = 28,
    ): List<Song> {
        val snap = state
        val now = System.currentTimeMillis()
        val bucket = currentTimeBucket(now)
        val searchKeywords = extractTopKeywords(snap.searches, now)
        val graphRanks = HashMap<String, Int>()
        radioCandidates.forEachIndexed { idx, s -> graphRanks.putIfAbsent(s.id, idx) }

        val merged = LinkedHashMap<String, Song>()
        radioCandidates.forEach { if (it.id != seedSong.id && it.id !in excludeIds) merged.putIfAbsent(it.id, it) }
        personalCandidates.forEach { if (it.id != seedSong.id && it.id !in excludeIds) merged.putIfAbsent(it.id, it) }
        if (merged.isEmpty()) return emptyList()

        val scored = merged.values.map { song ->
            val rankIdx = graphRanks[song.id]
            val graphBoost = if (rankIdx != null) {
                val weight = if (isMixMode) 4.2 else 3.6
                weight * (1.0 - (rankIdx.coerceAtMost(24) / 36.0))
            } else {
                0.0
            }
            val score = compositeScore(
                song = song,
                snap = snap,
                bucket = bucket,
                now = now,
                searchKeywords = searchKeywords,
                seedSong = seedSong,
                graphBoost = graphBoost,
                isMixMode = isMixMode,
                applyRepeatFatigue = true,
                refreshEpoch = snap.refreshEpoch,
            )
            song to score
        }.sortedByDescending { it.second }

        val filtered = scored.filter { (song, _) -> !isHardSuppressed(song.id, snap, now) }
            .ifEmpty { scored }

        val seedArtistKey = normalizeArtistKey(seedSong.artistName)
        return interleaveByArtist(
            ranked = filtered.map { it.first },
            limit = limit,
            window = 3,
            maxInWindow = 1,
            initialArtistKey = seedArtistKey.takeIf { it.isNotEmpty() },
        )
    }

    data class ReplaySnapshot(
        val totalPlays: Int,
        val totalListenMinutes: Int,
        val topArtists: List<Pair<String, Int>>,
        val topSongs: List<SongSignal>,
        val topMoods: List<Pair<String, Int>>,
        val peakTimeLabel: String,
        val bucketDistribution: List<Int>,
        val avgCompletionPercent: Int,
    )

    /** Builds a live listening insights snapshot for the Replay screen. */
    fun getReplaySnapshot(): ReplaySnapshot {
        val snap = state
        val now = System.currentTimeMillis()
        val bucket = currentTimeBucket(now)
        val totalPlays = snap.songs.values.sumOf { it.playCount }
        val totalMinutes = (snap.songs.values.sumOf { it.totalListenMs } / 60_000L).toInt()
        val topSongs = snap.songs.values
            .filter { it.playCount > 0 || it.liked }
            .sortedByDescending { songSeedScore(it, bucket, now) + it.playCount * 0.6 }
            .take(10)
        val topArtists = snap.artists.values
            .filter { it.displayName.isNotBlank() && it.plays > 0 }
            .sortedByDescending { artistAffinityScore(it, bucket, now) + it.plays * 0.5 }
            .take(8)
            .map { it.displayName to it.plays }
        val topMoods = snap.moods.values
            .sortedByDescending { it.count }
            .take(6)
            .map { it.mood to it.count }

        val buckets = IntArray(4)
        snap.songs.values.forEach { sig ->
            for (i in 0..3) {
                buckets[i] += sig.timeBucketCounts.getOrNull(i) ?: 0
            }
        }
        val peakIdx = buckets.indices.maxByOrNull { buckets[it] } ?: bucket
        val peakLabel = when (peakIdx) {
            0 -> "Morning"
            1 -> "Afternoon"
            2 -> "Evening"
            else -> "Late Night"
        }
        val totalSamples = snap.songs.values.sumOf { it.completionSamples }
        val avgComp = if (totalSamples > 0) {
            val weightedSum = snap.songs.values.sumOf { (it.completionSum).toDouble() }
            ((weightedSum / totalSamples) * 100.0).toInt().coerceIn(0, 100)
        } else 0

        return ReplaySnapshot(
            totalPlays = totalPlays,
            totalListenMinutes = totalMinutes,
            topArtists = topArtists,
            topSongs = topSongs,
            topMoods = topMoods,
            peakTimeLabel = peakLabel,
            bucketDistribution = buckets.toList(),
            avgCompletionPercent = avgComp,
        )
    }

    /** Returns top personalized artists weighted by plays, completions, likes, subscriptions & skips. */
    fun rankArtists(names: List<String>): Map<String, Double> {
        val snap = state
        val now = System.currentTimeMillis()
        val bucket = currentTimeBucket(now)
        return names.associateWith { name ->
            val sig = snap.artists[normalizeArtistKey(name)]
            if (sig != null) artistAffinityScore(sig, bucket, now) else 0.0
        }
    }

    // ------------------------------------------------------------------ scoring internals

    private fun compositeScore(
        song: Song,
        snap: BrainState,
        bucket: Int,
        now: Long,
        searchKeywords: Set<String>,
        seedSong: Song?,
        graphBoost: Double,
        isMixMode: Boolean,
        applyRepeatFatigue: Boolean,
        refreshEpoch: Int,
    ): Double {
        var score = graphBoost
        val artistKey = normalizeArtistKey(song.artistName)
        val artistSig = snap.artists[artistKey]
        val songSig = snap.songs[song.id]

        // 1) Artist affinity (plays, completions, likes, playlists, search hits, subscriptions, skips).
        if (artistSig != null) {
            score += artistAffinityScore(artistSig, bucket, now) * (if (isMixMode) 0.55 else 0.85)
        }

        // 2) Song-level personal signals.
        if (songSig != null) {
            if (songSig.liked) score += if (isMixMode) 3.2 else 2.6
            score += min(songSig.playlistAdds, 3) * 1.4
            score += min(songSig.completeCount, 6) * 0.9
            score += songSig.avgCompletion * 1.4
            score += min(songSig.replayCount, 4) * 0.85
            score += min(songSig.searchClicks, 4) * 0.9
            if (songSig.skipCount > 0) {
                val skipDecay = expDecay(now - songSig.lastSkippedAt, 168.0)
                score -= songSig.skipCount * 2.3 * (0.45 + 0.55 * skipDecay)
            }
            // Time-of-day match boost.
            val totalBuckets = songSig.timeBucketCounts.sum()
            val currentBucketCount = songSig.timeBucketCounts.getOrNull(bucket) ?: 0
            if (totalBuckets >= 2 && currentBucketCount > 0) {
                score += (currentBucketCount.toDouble() / totalBuckets.toDouble()) * 1.6
            }
        } else {
            // Subtle novelty boost for fresh undiscovered songs so Home stays exciting.
            score += if (isMixMode) 0.6 else 1.15
        }

        // 3) Search intent keyword match.
        if (searchKeywords.isNotEmpty()) {
            val hay = "${song.title} ${song.artistName}".lowercase(Locale.ROOT)
            val hits = searchKeywords.count { it.length >= 3 && hay.contains(it) }
            score += min(hits, 2) * 0.95
        }

        // 4) Seed similarity for radio / mix mode.
        if (seedSong != null) {
            val seedArtist = normalizeArtistKey(seedSong.artistName)
            if (seedArtist.isNotEmpty() && artistKey == seedArtist) {
                score += if (isMixMode) 2.2 else 0.95
            }
            val seedTokens = tokenize(seedSong.title)
            val candTokens = tokenize(song.title)
            val overlap = seedTokens.intersect(candTokens).size
            if (overlap > 0 && overlap < seedTokens.size) {
                score += 0.45 * min(overlap, 2)
            }
        }

        // 5) Anti-fatigue / repeat cooldown.
        if (applyRepeatFatigue) {
            val sessionPos = snap.recentSessionIds.indexOf(song.id)
            if (sessionPos in 0..7) {
                score -= 5.0 - (sessionPos * 0.45)
            } else if (songSig != null && songSig.lastPlayedAt > 0L) {
                val hoursAgo = (now - songSig.lastPlayedAt) / HOUR_MS.toDouble()
                if (hoursAgo < 3.0) {
                    score -= (3.0 - hoursAgo) * 1.25
                }
            }
        }

        // 6) Deterministic discovery jitter tied to refreshEpoch so pull-to-refresh feels alive.
        val jitterSeed = (song.id.hashCode() * 31) xor (refreshEpoch * 7919)
        val jitter = ((abs(jitterSeed) % 1000) / 1000.0) * (if (isMixMode) 0.6 else 1.35)
        score += jitter

        return score
    }

    private fun songSeedScore(sig: SongSignal, bucket: Int, now: Long): Double {
        if (sig.skipCount >= 2 && !sig.liked && sig.completeCount == 0) return -1.0
        val recency = expDecay(now - sig.lastPlayedAt, 96.0)
        var score = 0.0
        if (sig.liked) score += 4.5
        score += min(sig.playlistAdds, 3) * 2.1
        score += min(sig.completeCount, 8) * 1.5
        score += sig.avgCompletion * 2.0
        score += min(sig.replayCount, 5) * 1.1
        score += min(sig.searchClicks, 4) * 1.2
        score += min(sig.playCount, 8) * 0.45
        score -= sig.skipCount * 1.9
        val totalBuckets = sig.timeBucketCounts.sum()
        val bucketHits = sig.timeBucketCounts.getOrNull(bucket) ?: 0
        if (totalBuckets >= 2 && bucketHits > 0) {
            score += (bucketHits.toDouble() / totalBuckets.toDouble()) * 1.8
        }
        return score * (0.45 + 0.55 * recency)
    }

    private fun artistAffinityScore(sig: ArtistSignal, bucket: Int, now: Long): Double {
        val recency = expDecay(now - sig.lastInteractedAt, 168.0)
        var raw = 0.0
        if (sig.subscribed) raw += 4.2
        raw += min(sig.likes, 10) * 1.8
        raw += min(sig.playlistAdds, 6) * 1.5
        raw += min(sig.completions, 12) * 1.15
        raw += min(sig.searchHits, 8) * 1.1
        raw += min(sig.plays, 15) * 0.4
        raw -= min(sig.skips, 12) * 1.45
        val totalBuckets = sig.timeBucketCounts.sum()
        val bucketHits = sig.timeBucketCounts.getOrNull(bucket) ?: 0
        if (totalBuckets >= 2 && bucketHits > 0) {
            raw += (bucketHits.toDouble() / totalBuckets.toDouble()) * 1.4
        }
        return raw * (0.40 + 0.60 * recency)
    }

    private fun isHardSuppressed(songId: String, snap: BrainState, now: Long): Boolean {
        val sig = snap.songs[songId] ?: return false
        if (sig.liked || sig.playlistAdds > 0) return false
        val skippedRecently = sig.lastSkippedAt > 0L && (now - sig.lastSkippedAt) < (24L * HOUR_MS)
        return (sig.skipCount >= 2 && sig.completeCount == 0) || (sig.skipCount >= 1 && sig.completeCount == 0 && skippedRecently)
    }

    /** Prevents the same artist from clustering consecutively while preserving top quality. */
    private fun interleaveByArtist(
        ranked: List<Song>,
        limit: Int,
        window: Int,
        maxInWindow: Int,
        initialArtistKey: String? = null,
    ): List<Song> {
        val remaining = ranked.toMutableList()
        val result = ArrayList<Song>(min(limit, remaining.size))
        val recentArtists = ArrayDeque<String>()
        if (initialArtistKey != null) recentArtists.addLast(initialArtistKey)

        while (result.size < limit && remaining.isNotEmpty()) {
            val pickIdx = remaining.indexOfFirst { song ->
                val ak = normalizeArtistKey(song.artistName)
                ak.isEmpty() || recentArtists.count { it == ak } < maxInWindow
            }.takeIf { it >= 0 } ?: 0

            val chosen = remaining.removeAt(pickIdx)
            result += chosen
            recentArtists.addLast(normalizeArtistKey(chosen.artistName))
            while (recentArtists.size > window) recentArtists.removeFirst()
        }
        return result
    }

    private fun extractTopKeywords(searches: List<SearchSignal>, now: Long): Set<String> {
        val weighted = searches
            .map { it to it.count * expDecay(now - it.lastSearchedAt, 120.0) }
            .sortedByDescending { it.second }
            .take(6)
        val out = LinkedHashSet<String>()
        weighted.forEach { (s, _) ->
            tokenize(s.query).forEach { out += it }
        }
        return out
    }

    private fun tokenize(text: String): Set<String> = text.lowercase(Locale.ROOT)
        .split(Regex("[^a-z0-9]+"))
        .filter { it.length >= 3 && it !in STOP_WORDS }
        .toSet()

    private fun normalizeArtistKey(name: String): String =
        primaryArtistName(name).lowercase(Locale.ROOT).trim()

    private fun primaryArtistName(name: String): String =
        name.substringBefore(",")
            .substringBefore(" & ")
            .substringBefore(" feat.")
            .substringBefore(" ft.")
            .substringBefore(" x ")
            .trim()

    private fun incrementBucket(existing: List<Int>?, bucket: Int): List<Int> {
        val arr = IntArray(4) { existing?.getOrNull(it) ?: 0 }
        arr[bucket.coerceIn(0, 3)]++
        return arr.toList()
    }

    private fun expDecay(ageMs: Long, halfLifeHours: Double): Double {
        if (ageMs <= 0L) return 1.0
        val ageHours = ageMs / HOUR_MS.toDouble()
        return exp(-LN2 * ageHours / halfLifeHours)
    }

    // ------------------------------------------------------------------ persistence

    private fun updateState(transform: (BrainState) -> BrainState) {
        synchronized(lock) {
            state = transform(state)
        }
        scheduleSave()
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = scope.launch {
            delay(350)
            persistNow()
        }
    }

    private fun persistNow() {
        val snapshot = synchronized(lock) { state }
        runCatching {
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(json.encodeToString(snapshot))
            tmp.renameTo(file)
        }
    }

    private fun loadFromDisk(): BrainState {
        if (!file.exists()) return BrainState()
        return runCatching {
            json.decodeFromString<BrainState>(file.readText())
        }.getOrDefault(BrainState())
    }

    private fun trimSongs(map: Map<String, SongSignal>): Map<String, SongSignal> {
        if (map.size <= MAX_SONGS) return map
        return map.entries
            .sortedByDescending { (_, s) ->
                if (s.liked || s.playlistAdds > 0) Long.MAX_VALUE else s.lastPlayedAt
            }
            .take(MAX_SONGS)
            .associate { it.toPair() }
    }

    private fun trimArtists(map: Map<String, ArtistSignal>): Map<String, ArtistSignal> {
        if (map.size <= MAX_ARTISTS) return map
        return map.entries
            .sortedByDescending { (_, a) -> if (a.subscribed) Long.MAX_VALUE else a.lastInteractedAt }
            .take(MAX_ARTISTS)
            .associate { it.toPair() }
    }

    companion object {
        private const val HOUR_MS = 3_600_000L
        private const val DAY_MS = 24L * HOUR_MS
        private const val LN2 = 0.6931471805599453
        private const val MAX_SONGS = 350
        private const val MAX_ARTISTS = 160
        private const val MAX_SEARCHES = 40
        private const val MAX_SESSION_IDS = 14
        private val STOP_WORDS = setOf(
            "the", "and", "for", "with", "from", "song", "songs", "music",
            "audio", "official", "full", "new", "best", "top", "hits", "playlist", "mix",
        )
    }
}
