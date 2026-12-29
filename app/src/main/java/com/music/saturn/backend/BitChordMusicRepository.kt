package com.music.saturn.backend

import com.music.bitchord.data.YtMusicRepository
import com.music.bitchord.data.lyrics.LyricAlignment
import com.music.bitchord.data.lyrics.LyricLine as BcLyricLine
import com.music.bitchord.data.lyrics.LyricSyllable
import com.music.bitchord.data.lyrics.LyricWord
import com.music.bitchord.data.lyrics.LyricsRepository
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.SearchFilter
import com.music.bitchord.data.model.SearchResult
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.ShelfLayout
import com.music.bitchord.data.model.Song as BcSong
import com.music.saturn.data.integration.HomeFeed
import com.music.saturn.data.integration.Lyrics
import com.music.saturn.data.integration.MetadataSearchResult
import com.music.saturn.data.integration.MusicException
import com.music.saturn.data.integration.RecommendationSource
import com.music.saturn.data.integration.SyncedLyricLine
import com.music.saturn.data.sample.SampleCatalog
import com.music.saturn.domain.model.Album
import com.music.saturn.domain.model.Artist
import com.music.saturn.domain.model.ArtistDetail
import com.music.saturn.domain.model.Collection
import com.music.saturn.domain.model.Playlist
import com.music.saturn.domain.model.Song
import com.music.saturn.domain.repository.ContinueListening
import com.music.saturn.domain.repository.MusicRepository
import com.music.saturn.domain.repository.PersistedPlayerState
import com.music.saturn.domain.repository.RadioQueuePage
import com.music.saturn.player.RepeatMode
import com.music.saturn.provider.AccountSyncSummary
import com.music.saturn.provider.ProviderKind
import com.music.bitchord.data.innertube.Innertube
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * Full [MusicRepository] implementation powered directly by BitChord's backend:
 * - [YtMusicRepository] for Home, Search, Suggestions, Albums, Artists, Playlists, and Radio
 * - [LyricsRepository] for parallel racing across 10+ word-synced lyrics providers
 * - [BitChordDatabase] for instant offline persistence of likes, history, library, lyrics, and queue
 */
class BitChordMusicRepository(
    private val database: BitChordDatabase,
    private val playlistStore: UserPlaylistStore? = null,
    private val subscribedArtistsStore: SubscribedArtistsStore? = null,
    private val brain: SaturnRecommendationBrain? = null,
    private val cacheDir: File? = null,
) : MusicRepository {

    private val likedDao = database.likedSongsDao()
    private val recentDao = database.recentSongsDao()
    private val searchDao = database.recentSearchesDao()
    private val cachedDao = database.cachedSongsDao()
    private val libraryDao = database.libraryDao()
    private val playerStateDao = database.playerStateDao()
    private val lyricsDao = database.cachedLyricsDao()

    private val sampleSongById = SampleCatalog.songs.associateBy { it.id }
    private val sampleAlbumById = SampleCatalog.albums.associateBy { it.id }
    private val sampleArtistById = SampleCatalog.artists.associateBy { it.id }
    private val samplePlaylistById = SampleCatalog.playlists.associateBy { it.id }

    private val songCache = ConcurrentHashMap<String, Song>()
    private val lyricsMemory = ConcurrentHashMap<String, Lyrics>()
    private val homeMutex = Mutex()
    private val persistMutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    private val homeCacheFile: File? = cacheDir?.let { File(it, "saturn_home_feed_cache.json") }
    private val _cachedHomeFeed = MutableStateFlow<HomeFeed?>(null)
    val cachedHomeFeedFlow: StateFlow<HomeFeed?> = _cachedHomeFeed.asStateFlow()

    @Volatile
    private var homeCache: HomeFeed? = null

    @Volatile
    private var homeCacheSignedIn: Boolean = false

    @Volatile
    private var homeCacheAtMs: Long = 0L

    @Volatile
    private var signedInRefreshEpoch: Int = 0

    @Volatile
    private var lastSignedInContinuation: String? = null

    @Volatile
    private var homeTasteSignature: String = ""

    private val moodCache = ConcurrentHashMap<String, HomeFeed>()
    private val homeChipParams = ConcurrentHashMap<String, String>()

    fun isSignedInNow(): Boolean = !Innertube.cookie.isNullOrBlank()

    /**
     * Immediately clears mode-specific Home caches when the YouTube Music account connects or
     * disconnects so Guest and signed-in recommendations can never mix.
     */
    fun onAccountSessionChanged() {
        homeCache = null
        homeCacheSignedIn = isSignedInNow()
        homeCacheAtMs = 0L
        homeTasteSignature = ""
        moodCache.clear()
        homeChipParams.clear()
        _cachedHomeFeed.value = null
        signedInRefreshEpoch = 0
        lastSignedInContinuation = null
        YtMusicRepository.invalidateHistoryCache()
        runCatching { homeCacheFile?.delete() }
    }

    override val catalog: List<Song> = SampleCatalog.songs
    override val albums: List<Album> = SampleCatalog.albums
    override val artists: List<Artist> = SampleCatalog.artists
    override val playlists: List<Playlist> = SampleCatalog.playlists

    suspend fun warmUp() {
        runCatching { cachedDao.getAll() }.getOrNull()?.forEach { entity ->
            songCache[entity.id] = BitChordMappers.fromCachedEntity(entity)
        }
        // Load last good HomeFeed snapshot from disk ONLY if it matches the current account mode.
        val signedIn = isSignedInNow()
        if (homeCache == null) {
            loadHomeFeedSnapshot(expectedSignedIn = signedIn)?.let { (snapshot, cachedAt) ->
                rememberSongsInMemory(snapshot.heroSongs + snapshot.quickPicks)
                homeCache = snapshot
                homeCacheSignedIn = signedIn
                homeCacheAtMs = cachedAt
                moodCache[moodCacheKey("all", signedIn)] = snapshot
                _cachedHomeFeed.value = snapshot
            }
        }
    }

    private fun rememberSongsInMemory(songs: List<Song>) {
        songs.forEach { songCache[it.id] = it }
    }

    @Serializable
    private data class CachedHomeSnapshot(
        val isSignedIn: Boolean = false,
        val cachedAtMs: Long = 0L,
        val source: String = RecommendationSource.SATURN_GUEST.name,
        val heroSongs: List<CachedSongDto> = emptyList(),
        val quickPicks: List<CachedSongDto> = emptyList(),
        val playlists: List<CachedPlaylistDto> = emptyList(),
        val albums: List<CachedAlbumDto> = emptyList(),
        val artists: List<CachedArtistDto> = emptyList(),
    )

    @Serializable
    private data class CachedSongDto(
        val id: String,
        val title: String,
        val artistId: String,
        val artistName: String,
        val albumId: String,
        val albumTitle: String,
        val durationSeconds: Int,
        val year: Int = 0,
        val genre: String = "",
        val videoId: String? = null,
        val artworkUrl: String? = null,
    )

    @Serializable
    private data class CachedPlaylistDto(
        val id: String,
        val title: String,
        val description: String = "",
        val curator: String = "",
        val artworkUrl: String? = null,
        val trackCount: Int = 0,
    )

    @Serializable
    private data class CachedAlbumDto(
        val id: String,
        val title: String,
        val artistId: String = "",
        val artistName: String = "",
        val year: Int = 0,
        val artworkUrl: String? = null,
        val description: String = "",
    )

    @Serializable
    private data class CachedArtistDto(
        val id: String,
        val name: String,
        val genre: String = "",
        val tagline: String = "",
        val artworkUrl: String? = null,
    )

    private fun saveHomeFeedSnapshot(feed: HomeFeed, isSignedIn: Boolean, cachedAtMs: Long) {
        val file = homeCacheFile ?: return
        runCatching {
            val dto = CachedHomeSnapshot(
                isSignedIn = isSignedIn,
                cachedAtMs = cachedAtMs,
                source = feed.source.name,
                heroSongs = feed.heroSongs.take(20).map { s ->
                    CachedSongDto(
                        id = s.id, title = s.title, artistId = s.artistId, artistName = s.artistName,
                        albumId = s.albumId, albumTitle = s.albumTitle, durationSeconds = s.durationSeconds,
                        year = s.year, genre = s.genre, videoId = s.videoId, artworkUrl = s.artworkUrl,
                    )
                },
                quickPicks = feed.quickPicks.take(25).map { s ->
                    CachedSongDto(
                        id = s.id, title = s.title, artistId = s.artistId, artistName = s.artistName,
                        albumId = s.albumId, albumTitle = s.albumTitle, durationSeconds = s.durationSeconds,
                        year = s.year, genre = s.genre, videoId = s.videoId, artworkUrl = s.artworkUrl,
                    )
                },
                playlists = feed.playlists.take(12).map { p ->
                    CachedPlaylistDto(
                        id = p.id, title = p.title, description = p.description,
                        curator = p.curator, artworkUrl = p.artworkUrl, trackCount = p.trackCount,
                    )
                },
                albums = feed.albums.take(12).map { a ->
                    CachedAlbumDto(
                        id = a.id, title = a.title, artistId = a.artistId, artistName = a.artistName,
                        year = a.year, artworkUrl = a.artworkUrl, description = a.description,
                    )
                },
                artists = feed.artists.take(12).map { ar ->
                    CachedArtistDto(
                        id = ar.id, name = ar.name, genre = ar.genre,
                        tagline = ar.tagline, artworkUrl = ar.artworkUrl,
                    )
                },
            )
            val tmp = File(file.parentFile, "${file.name}.tmp")
            tmp.writeText(json.encodeToString(dto))
            tmp.renameTo(file)
        }
    }

    private fun loadHomeFeedSnapshot(expectedSignedIn: Boolean): Pair<HomeFeed, Long>? {
        val file = homeCacheFile ?: return null
        if (!file.exists()) return null
        return runCatching {
            val dto = json.decodeFromString<CachedHomeSnapshot>(file.readText())
            if (!HomeSourcePolicy.shouldLoadSnapshotForMode(dto.isSignedIn, expectedSignedIn)) return null
            if (dto.heroSongs.isEmpty() && dto.quickPicks.isEmpty()) return null
            val restoredSource = if (expectedSignedIn) {
                RecommendationSource.YOUTUBE_MUSIC
            } else {
                RecommendationSource.SATURN_GUEST
            }
            val feed = HomeFeed(
                heroSongs = dto.heroSongs.map { s ->
                    Song(
                        id = s.id, title = s.title, artistId = s.artistId, artistName = s.artistName,
                        albumId = s.albumId, albumTitle = s.albumTitle,
                        artworkRes = BitChordMappers.FALLBACK_ART, durationSeconds = s.durationSeconds,
                        trackNumber = 1, year = s.year, genre = s.genre,
                        videoId = s.videoId, artworkUrl = s.artworkUrl,
                    )
                },
                quickPicks = dto.quickPicks.map { s ->
                    Song(
                        id = s.id, title = s.title, artistId = s.artistId, artistName = s.artistName,
                        albumId = s.albumId, albumTitle = s.albumTitle,
                        artworkRes = BitChordMappers.FALLBACK_ART, durationSeconds = s.durationSeconds,
                        trackNumber = 1, year = s.year, genre = s.genre,
                        videoId = s.videoId, artworkUrl = s.artworkUrl,
                    )
                },
                playlists = dto.playlists.map { p ->
                    Playlist(
                        id = p.id, title = p.title, description = p.description,
                        artworkRes = BitChordMappers.FALLBACK_ART, songIds = emptyList(),
                        curator = p.curator, artworkUrl = p.artworkUrl, trackCount = p.trackCount,
                    )
                },
                albums = dto.albums.map { a ->
                    Album(
                        id = a.id, title = a.title, artistId = a.artistId, artistName = a.artistName,
                        artworkRes = BitChordMappers.FALLBACK_ART, year = a.year, genre = "",
                        songIds = emptyList(), description = a.description, artworkUrl = a.artworkUrl,
                    )
                },
                artists = dto.artists.map { ar ->
                    Artist(
                        id = ar.id, name = ar.name,
                        artworkRes = BitChordMappers.FALLBACK_ART,
                        genre = ar.genre, tagline = ar.tagline,
                        songIds = emptyList(), artworkUrl = ar.artworkUrl,
                    )
                },
                source = restoredSource,
            )
            feed to dto.cachedAtMs
        }.getOrNull()
    }

    private fun moodCacheKey(moodKey: String, isSignedIn: Boolean): String =
        if (isSignedIn) "yt:$moodKey" else "guest:$moodKey"

    // ---------------------------------------------------------------- local flows

    override fun likedSongs(): Flow<List<Song>> = combine(
        likedDao.observeAll(),
        cachedDao.observeAll(),
    ) { rows, cached ->
        val map = lookupMap(cached)
        rows.mapNotNull { map[it.songId] }
    }

    override fun recentlyPlayed(): Flow<List<Song>> = combine(
        recentDao.observeAll(),
        cachedDao.observeAll(),
    ) { rows, cached ->
        val map = lookupMap(cached)
        rows.mapNotNull { map[it.songId] }
    }

    override fun continueListening(): Flow<List<ContinueListening>> = combine(
        recentDao.observeAll(),
        cachedDao.observeAll(),
    ) { rows, cached ->
        val map = lookupMap(cached)
        rows.mapNotNull { row ->
            val song = map[row.songId] ?: return@mapNotNull null
            val durationMs = song.durationSeconds * 1000L
            if (durationMs <= 0L || row.progressMs <= 3_000L) return@mapNotNull null
            val fraction = row.progressMs.toFloat() / durationMs
            if (fraction >= 0.97f) null else ContinueListening(song, fraction.coerceIn(0f, 1f), row.progressMs)
        }.take(8)
    }

    override fun recentSearches(): Flow<List<String>> =
        searchDao.observeAll().map { rows -> rows.map { it.query } }

    override fun savedPlaylists(): Flow<List<Playlist>> {
        val remoteSaved = libraryDao.observeAll().map { rows ->
            rows.filter { it.type == "playlist" }.map { row ->
                Playlist(
                    id = row.itemId,
                    title = row.title,
                    description = row.subtitle,
                    artworkRes = BitChordMappers.FALLBACK_ART,
                    songIds = emptyList(),
                    curator = row.description,
                    artworkUrl = row.artworkUrl,
                )
            }
        }
        val localStore = playlistStore ?: return remoteSaved
        return combine(localStore.playlists, remoteSaved) { userLists, saved ->
            val mappedUser = userLists.map { up ->
                Playlist(
                    id = up.id,
                    title = up.title,
                    description = if (up.songIds.size == 1) "1 song" else "${up.songIds.size} songs",
                    artworkRes = BitChordMappers.FALLBACK_ART,
                    songIds = up.songIds,
                    curator = "Your playlist",
                    artworkUrl = up.artworkUrl,
                    trackCount = up.songIds.size,
                )
            }
            mappedUser + saved
        }
    }

    override fun savedAlbums(): Flow<List<Album>> = libraryDao.observeAll().map { rows ->
        rows.filter { it.type == "album" }.map { row ->
            Album(
                id = row.itemId,
                title = row.title,
                artistId = "lib:${row.itemId}",
                artistName = row.description,
                artworkRes = BitChordMappers.FALLBACK_ART,
                year = 0,
                genre = "",
                songIds = emptyList(),
                description = row.subtitle,
                artworkUrl = row.artworkUrl,
            )
        }
    }

    override fun savedArtists(): Flow<List<Artist>> {
        val remoteSaved = libraryDao.observeAll().map { rows ->
            rows.filter { it.type == "artist" }.map { row ->
                Artist(
                    id = row.itemId,
                    name = row.title,
                    artworkRes = BitChordMappers.FALLBACK_ART,
                    genre = row.subtitle,
                    tagline = row.description,
                    songIds = emptyList(),
                    artworkUrl = row.artworkUrl,
                )
            }
        }
        val subStore = subscribedArtistsStore ?: return remoteSaved
        return combine(subStore.artists, remoteSaved) { subs, saved ->
            val mappedSubs = subs.map { sa ->
                Artist(
                    id = sa.id,
                    name = sa.name,
                    artworkRes = BitChordMappers.FALLBACK_ART,
                    genre = sa.subtitle,
                    tagline = "Subscribed",
                    songIds = emptyList(),
                    artworkUrl = sa.artworkUrl,
                )
            }
            (mappedSubs + saved).distinctBy { it.name.lowercase() }
        }
    }

    override suspend fun toggleLike(songId: String) {
        val target = song(songId) ?: return
        if (likedDao.exists(songId)) {
            likedDao.delete(songId)
            brain?.recordLikeChange(target, liked = false)
        } else {
            likedDao.insert(LikedSongEntity(songId, System.currentTimeMillis()))
            brain?.recordLikeChange(target, liked = true)
        }
    }

    override suspend fun recordPlayed(song: Song, positionMs: Long) {
        rememberSongs(listOf(song))
        recentDao.upsert(RecentSongEntity(song.id, System.currentTimeMillis(), positionMs))
        brain?.recordPlayStart(song)
    }

    override suspend fun updatePlaybackProgress(songId: String, positionMs: Long) {
        runCatching { recentDao.updateProgress(songId, positionMs) }
    }

    override suspend fun addSearch(query: String) {
        val trimmed = query.trim()
        if (trimmed.isNotEmpty()) {
            searchDao.upsert(RecentSearchEntity(trimmed, System.currentTimeMillis()))
            brain?.recordSearch(trimmed)
        }
    }

    override suspend fun removeSearch(query: String) = searchDao.delete(query)

    override suspend fun clearSearches() = searchDao.clear()

    // ---------------------------------------------------------------- live BitChord metadata

    override suspend fun homeFeed(forceRefresh: Boolean): HomeFeed {
        val signedIn = isSignedInNow()
        if (forceRefresh) {
            if (!signedIn) brain?.advanceRefreshEpoch() else signedInRefreshEpoch++
            YtMusicRepository.invalidateHistoryCache()
        }
        val now = System.currentTimeMillis()
        val currentSignature = if (signedIn) "yt" else computeListeningSignature()
        val cached = homeCache
        if (HomeSourcePolicy.shouldUseCachedHome(
                hasCachedFeed = cached != null,
                cachedIsSignedIn = homeCacheSignedIn,
                currentlySignedIn = signedIn,
                cachedSignature = homeTasteSignature,
                currentSignature = currentSignature,
                cachedAtMs = homeCacheAtMs,
                nowMs = now,
                forceRefresh = forceRefresh,
                cachedIsFallback = cached?.source == RecommendationSource.YOUTUBE_MUSIC_CACHED,
            )
        ) {
            return cached!!
        }
        return homeMutex.withLock {
            val lockedSignedIn = isSignedInNow()
            val lockedNow = System.currentTimeMillis()
            val sig = if (lockedSignedIn) "yt" else computeListeningSignature()
            val lockedCached = homeCache
            if (HomeSourcePolicy.shouldUseCachedHome(
                    hasCachedFeed = lockedCached != null,
                    cachedIsSignedIn = homeCacheSignedIn,
                    currentlySignedIn = lockedSignedIn,
                    cachedSignature = homeTasteSignature,
                    currentSignature = sig,
                    cachedAtMs = homeCacheAtMs,
                    nowMs = lockedNow,
                    forceRefresh = forceRefresh,
                    cachedIsFallback = lockedCached?.source == RecommendationSource.YOUTUBE_MUSIC_CACHED,
                )
            ) {
                return@withLock lockedCached!!
            }
            val feed = if (lockedSignedIn) {
                loadConnectedYouTubeMusicHomeFeed(forceRefresh = forceRefresh)
            } else {
                loadGuestHomeFeed(epoch = brain?.currentRefreshEpoch() ?: 0)
            }
            rememberSongs(feed.heroSongs + feed.quickPicks)
            homeTasteSignature = sig
            homeCache = feed
            homeCacheSignedIn = lockedSignedIn
            homeCacheAtMs = System.currentTimeMillis()
            moodCache[moodCacheKey("all", lockedSignedIn)] = feed
            _cachedHomeFeed.value = feed
            if (feed.source != RecommendationSource.YOUTUBE_MUSIC_CACHED) {
                saveHomeFeedSnapshot(feed, isSignedIn = lockedSignedIn, cachedAtMs = homeCacheAtMs)
            }
            feed
        }
    }

    /**
     * Syncs the signed-in YouTube Music account's liked songs, accessible playlists, and listening
     * history into local caches without overwriting or deleting user-created playlists/history.
     * Gracefully falls back to Guest mode if not signed in or if any account API call fails.
     */
    suspend fun syncAccountLibrary(): AccountSyncSummary = coroutineScope {
        if (Innertube.cookie.isNullOrBlank()) {
            return@coroutineScope AccountSyncSummary(
                provider = ProviderKind.GUEST,
                usedFallbackToGuest = true,
                message = "Not signed in — using Guest recommendations.",
            )
        }
        try {
            val libJob = async { withTimeoutOrNull(10_000) { YtMusicRepository.library().getOrNull() } }
            val plJob = async { withTimeoutOrNull(10_000) { YtMusicRepository.libraryPlaylists().getOrNull() } }
            val histJob = async { withTimeoutOrNull(9_000) { YtMusicRepository.history().getOrNull() } }

            val libPage = libJob.await()
            val ytPlaylists = plJob.await().orEmpty()
            val ytHistory = histJob.await().orEmpty()

            if (libPage == null && ytPlaylists.isEmpty() && ytHistory.isEmpty()) {
                return@coroutineScope AccountSyncSummary(
                    provider = ProviderKind.YOUTUBE_MUSIC,
                    usedFallbackToGuest = true,
                    message = "Account sync unavailable right now — showing Guest discovery.",
                )
            }

            // 1) Merge liked songs without deleting local likes.
            val likedMapped = libPage?.likedSongs.orEmpty()
                .mapNotNull { BitChordMappers.toSaturnSong(it) }
            if (likedMapped.isNotEmpty()) {
                rememberSongs(likedMapped)
                val now = System.currentTimeMillis()
                likedMapped.forEachIndexed { idx, s ->
                    if (!likedDao.exists(s.id)) {
                        runCatching { likedDao.insert(LikedSongEntity(s.id, now - idx)) }
                    }
                }
            }

            // 2) Merge accessible YouTube Music playlists into saved library (never touching local uplay:* playlists).
            val nowPl = System.currentTimeMillis()
            val playlistEntities = ytPlaylists.mapIndexedNotNull { idx, item ->
                val bid = item.browseId?.takeIf { it.isNotBlank() && !it.startsWith("uplay:") } ?: return@mapIndexedNotNull null
                val title = item.title.trim().takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
                LibraryItemEntity(
                    itemKey = "playlist:$bid",
                    type = "playlist",
                    itemId = bid,
                    title = title,
                    subtitle = item.subtitle.ifBlank { "YouTube Music playlist" },
                    description = "YouTube Music",
                    artworkUrl = item.thumbnailUrl,
                    addedAt = nowPl - idx,
                )
            }
            if (playlistEntities.isNotEmpty()) {
                runCatching { libraryDao.upsertAll(playlistEntities) }
            }
            val plCount = playlistEntities.size

            // 2b) Also merge accessible saved albums & artists from the account library page.
            val shelfEntities = libPage?.shelves.orEmpty().flatMap { shelf ->
                shelf.items.mapIndexedNotNull { idx, item ->
                    val bid = item.browseId?.takeIf { it.isNotBlank() && !it.startsWith("FE") }
                        ?: return@mapIndexedNotNull null
                    val title = item.title.trim().takeIf { it.isNotBlank() } ?: return@mapIndexedNotNull null
                    when {
                        bid.startsWith("UC") -> LibraryItemEntity(
                            itemKey = "artist:$bid",
                            type = "artist",
                            itemId = bid,
                            title = title,
                            subtitle = item.subtitle.ifBlank { "Artist" },
                            description = "YouTube Music",
                            artworkUrl = item.thumbnailUrl,
                            addedAt = nowPl - idx,
                        )
                        bid.startsWith("MPRE") -> LibraryItemEntity(
                            itemKey = "album:$bid",
                            type = "album",
                            itemId = bid,
                            title = title,
                            subtitle = item.subtitle.ifBlank { "Album" },
                            description = "YouTube Music",
                            artworkUrl = item.thumbnailUrl,
                            addedAt = nowPl - idx,
                        )
                        else -> null
                    }
                }
            }.distinctBy { it.itemKey }
            if (shelfEntities.isNotEmpty()) {
                runCatching { libraryDao.upsertAll(shelfEntities) }
            }

            // 3) Seed listening history into local recommendation brain.
            val histMapped = ytHistory.mapNotNull { BitChordMappers.toSaturnSong(it) }
            if (histMapped.isNotEmpty()) {
                rememberSongs(histMapped)
                brain?.seedFromHistory(histMapped)
            }

            AccountSyncSummary(
                provider = ProviderKind.YOUTUBE_MUSIC,
                likedSongsSynced = likedMapped.size,
                playlistsSynced = plCount,
                historySynced = histMapped.size,
                usedFallbackToGuest = false,
                message = "Synced ${likedMapped.size} likes, $plCount playlists",
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            AccountSyncSummary(
                provider = ProviderKind.YOUTUBE_MUSIC,
                usedFallbackToGuest = true,
                message = "Sync failed — continuing with local & Guest library.",
            )
        }
    }

    override suspend fun homeFeedForMood(mood: String, forceRefresh: Boolean): HomeFeed {
        val key = mood.trim().lowercase()
        if (key.isEmpty() || key == "all") return homeFeed(forceRefresh)
        val signedIn = isSignedInNow()
        val cacheKey = moodCacheKey(key, signedIn)
        if (!signedIn) {
            brain?.recordMoodSelected(mood)
            if (forceRefresh) brain?.advanceRefreshEpoch()
        } else if (forceRefresh) {
            YtMusicRepository.invalidateHistoryCache()
        }
        if (!forceRefresh) {
            moodCache[cacheKey]?.let { return it }
        }
        val feed = coroutineScope {
            // 1) Try YouTube Music's real Home mood chip params first!
            val matchedChipParam = homeChipParams.entries.firstOrNull { (title, _) ->
                title.equals(key, ignoreCase = true) ||
                    title.contains(key, ignoreCase = true) ||
                    key.contains(title, ignoreCase = true)
            }?.value
            val chipFeed = matchedChipParam?.let { params ->
                withTimeoutOrNull(8_000) { YtMusicRepository.home(params).getOrNull() }
            }

            val heroSongs = LinkedHashMap<String, Song>()
            val quickPicks = LinkedHashMap<String, Song>()
            val playlists = LinkedHashMap<String, Playlist>()
            val albums = LinkedHashMap<String, Album>()
            val artists = LinkedHashMap<String, Artist>()

            chipFeed?.shelves.orEmpty().forEach { shelf ->
                val titleLower = shelf.title.lowercase()
                if (shelf.layout == ShelfLayout.VIDEO || isVideoShelfTitle(titleLower)) return@forEach
                val isQuick = shelf.layout == ShelfLayout.LIST || titleLower.contains("quick pick")
                shelf.items.forEach { item ->
                    if (item.isVideo || (!signedIn && (hasVideoMarker(item.title) || isVideoSubtitle(item.subtitle)))) return@forEach
                    when {
                        item.videoId != null && (signedIn || isOfficialAudioShelfItem(item)) -> {
                            BitChordMappers.shelfItemToSong(item)
                                ?.takeIf { signedIn || isOfficialAudioSong(it) }
                                ?.let { s ->
                                    if (isQuick) quickPicks.putIfAbsent(s.id, s) else heroSongs.putIfAbsent(s.id, s)
                                }
                        }
                        item.browseId?.startsWith("UC") == true && (signedIn || isOfficialAudioHost(item.thumbnailUrl)) -> {
                            BitChordMappers.shelfItemToArtist(item)?.let { artists.putIfAbsent(it.id, it) }
                        }
                        item.browseId?.startsWith("MPRE") == true || titleLower.contains("album") -> {
                            if (signedIn || isOfficialAudioHost(item.thumbnailUrl)) {
                                BitChordMappers.shelfItemToAlbum(item)?.let { albums.putIfAbsent(it.id, it) }
                            }
                        }
                        item.browseId != null && !item.browseId.startsWith("FE") && !item.browseId.startsWith("MPSP") -> {
                            if (signedIn || isOfficialAudioHost(item.thumbnailUrl)) {
                                BitChordMappers.shelfItemToPlaylist(item)?.let { playlists.putIfAbsent(it.id, it) }
                            }
                        }
                    }
                }
            }

            if (signedIn) {
                // Connected mode: preserve YouTube Music's exact mood chip ordering (no Saturn brain mixing).
                val result = HomeFeed(
                    heroSongs = heroSongs.values.toList(),
                    quickPicks = quickPicks.values.toList().ifEmpty { heroSongs.values.toList() },
                    playlists = playlists.values.toList(),
                    albums = albums.values.toList(),
                    artists = artists.values.toList().ifEmpty {
                        if (homeCacheSignedIn) homeCache?.artists.orEmpty() else emptyList()
                    },
                    source = if (chipFeed != null) RecommendationSource.YOUTUBE_MUSIC else RecommendationSource.YOUTUBE_MUSIC_CACHED,
                    notice = if (chipFeed == null) {
                        "This mood filter isn't available from YouTube Music right now."
                    } else null,
                )
                rememberSongs(result.heroSongs + result.quickPicks)
                return@coroutineScope result
            }

            // 2) Guest mode: ensure rich mood-matched official audio songs + playlists even when chip params are absent.
            if (heroSongs.size < 10 || quickPicks.size < 8 || playlists.size < 4) {
                val query = "$mood music hits"
                val songsJob = async {
                    withTimeoutOrNull(7_000) {
                        YtMusicRepository.search(query, SearchFilter.SONGS).getOrDefault(emptyList())
                    }.orEmpty()
                }
                val plJob = async {
                    withTimeoutOrNull(7_000) {
                        YtMusicRepository.search("$mood playlist", SearchFilter.PLAYLISTS).getOrDefault(emptyList())
                    }.orEmpty()
                }
                val albJob = async {
                    withTimeoutOrNull(7_000) {
                        YtMusicRepository.search("$mood album", SearchFilter.ALBUMS).getOrDefault(emptyList())
                    }.orEmpty()
                }
                val officialTracks = extractOfficialSongs(songsJob.await())
                officialTracks.forEachIndexed { idx, s ->
                    if (idx < 12) heroSongs.putIfAbsent(s.id, s) else quickPicks.putIfAbsent(s.id, s)
                }
                if (quickPicks.size < 8) {
                    officialTracks.forEach { quickPicks.putIfAbsent(it.id, it) }
                }
                plJob.await().filterIsInstance<SearchResult.Browse>().forEach { res ->
                    BitChordMappers.browseItemToPlaylist(res.item)?.let { playlists.putIfAbsent(it.id, it) }
                }
                albJob.await().filterIsInstance<SearchResult.Browse>().forEach { res ->
                    if (!hasVideoMarker(res.item.title)) {
                        BitChordMappers.browseItemToAlbum(res.item)?.let { albums.putIfAbsent(it.id, it) }
                    }
                }
            }

            val epoch = brain?.currentRefreshEpoch() ?: 0
            val rankedHero = brain?.rankForHome(
                candidates = heroSongs.values.toList(),
                limit = 20,
                refreshEpoch = epoch,
                allowRecentFavorites = false,
            ) ?: heroSongs.values.toList()
            val rankedQuick = brain?.rankForHome(
                candidates = (quickPicks.values + heroSongs.values).distinctBy { it.id },
                limit = 25,
                refreshEpoch = epoch + 1,
                allowRecentFavorites = false,
            ) ?: quickPicks.values.toList()

            val result = HomeFeed(
                heroSongs = rankedHero,
                quickPicks = rankedQuick,
                playlists = playlists.values.toList(),
                albums = albums.values.toList(),
                artists = artists.values.toList().ifEmpty {
                    if (!homeCacheSignedIn) homeCache?.artists.orEmpty() else emptyList()
                },
                source = RecommendationSource.SATURN_GUEST,
            )
            rememberSongs(result.heroSongs + result.quickPicks)
            result
        }
        if (feed.heroSongs.isNotEmpty() || feed.quickPicks.isNotEmpty()) {
            moodCache[cacheKey] = feed
        }
        return feed
    }

    private suspend fun computeListeningSignature(): String {
        brain?.let { return it.tasteSignature() }
        val recentIds = runCatching { recentDao.getRecent() }.getOrDefault(emptyList())
            .take(5).map { it.songId }
        val likedIds = runCatching { likedDao.getRecent() }.getOrDefault(emptyList())
            .take(5).map { it.songId }
        return (recentIds + "|" + likedIds).joinToString(",")
    }

    /**
     * Connected YouTube Music engine: populates every recommendation-driven Home section directly
     * from the authenticated account's YouTube Music feed without mixing or re-ranking with
     * [SaturnRecommendationBrain].
     */
    private suspend fun loadConnectedYouTubeMusicHomeFeed(forceRefresh: Boolean = false): HomeFeed = coroutineScope {
        val homeJob = async { withTimeoutOrNull(10_000) { YtMusicRepository.home().getOrNull() } }
        val prevContinuation = if (forceRefresh) lastSignedInContinuation else null
        val savedContinuationJob = prevContinuation?.let { token ->
            async { withTimeoutOrNull(8_000) { YtMusicRepository.moreHome(token).getOrNull() } }
        }
        val recentJob = async { withTimeoutOrNull(8_000) { YtMusicRepository.homeRecentlyPlayed().getOrNull() } }
        val newReleasesJob = async {
            withTimeoutOrNull(8_000) { YtMusicRepository.homeSupplement("FEmusic_new_releases").getOrNull().orEmpty() }
                .orEmpty()
        }
        val exploreJob = async {
            withTimeoutOrNull(8_000) { YtMusicRepository.homeSupplement("FEmusic_explore").getOrNull().orEmpty() }
                .orEmpty()
        }

        val home = homeJob.await()
        val savedContinuationFeed = savedContinuationJob?.await()
        val recentShelf = recentJob.await()
        val supplementShelves = newReleasesJob.await() + exploreJob.await()

        // If the primary personalized Home endpoint failed, keep cached signed-in recommendations
        // with an honest notice — never silently substitute Guest recommendations.
        if (home == null) {
            val cachedSignedIn = homeCache?.takeIf { homeCacheSignedIn }
                ?: loadHomeFeedSnapshot(expectedSignedIn = true)?.first
            if (cachedSignedIn != null) {
                return@coroutineScope cachedSignedIn.copy(
                    source = RecommendationSource.YOUTUBE_MUSIC_CACHED,
                    notice = "YouTube Music is temporarily unavailable. Showing your saved recommendations.",
                )
            }
            if (recentShelf != null) {
                val recentSongs = recentShelf.items.mapNotNull { BitChordMappers.shelfItemToSong(it) }
                if (recentSongs.isNotEmpty()) {
                    return@coroutineScope HomeFeed(
                        heroSongs = recentSongs.take(20),
                        quickPicks = recentSongs.take(25),
                        source = RecommendationSource.YOUTUBE_MUSIC_CACHED,
                        notice = "YouTube Music recommendations are temporarily unavailable. Showing your recent listening.",
                    )
                }
            }
            throw MusicException("Couldn't reach YouTube Music recommendations right now. Check your connection or reconnect your account.")
        }

        home.chips.forEach { chip ->
            if (chip.title.isNotBlank() && chip.params.isNotBlank()) {
                homeChipParams[chip.title.lowercase()] = chip.params
            }
        }

        // On pull-to-refresh, pull the next real YouTube Music continuation page so recommendations
        // visibly advance into fresh account shelves rather than repeating the same first page.
        val continuationFeed = savedContinuationFeed?.takeIf { it.shelves.isNotEmpty() }
            ?: home.continuation?.takeIf { it.isNotBlank() }?.let { token ->
                withTimeoutOrNull(7_000) { YtMusicRepository.moreHome(token).getOrNull() }
            }
        lastSignedInContinuation = continuationFeed?.continuation?.takeIf { it.isNotBlank() }
            ?: home.continuation?.takeIf { it.isNotBlank() }

        val moreShelves = continuationFeed?.shelves.orEmpty()
        val accountShelves = if (forceRefresh && moreShelves.isNotEmpty()) {
            moreShelves + home.shelves
        } else {
            home.shelves + moreShelves
        }
        val allShelves = listOfNotNull(recentShelf) + accountShelves + supplementShelves

        // Quick Picks directly from YouTube Music's own helper & order (no Saturn brain).
        val quickPickSongs = LinkedHashMap<String, Song>()
        YtMusicRepository.quickPicksFromHome(accountShelves, excludeSongIds = emptySet())
            .mapNotNull { BitChordMappers.toSaturnSong(it) }
            .forEach { quickPickSongs.putIfAbsent(it.id, it) }

        val heroSongs = LinkedHashMap<String, Song>()
        val playlists = LinkedHashMap<String, Playlist>()
        val albums = LinkedHashMap<String, Album>()
        val artists = LinkedHashMap<String, Artist>()

        allShelves.forEach { shelf ->
            val titleLower = shelf.title.lowercase()
            if (shelf.layout == ShelfLayout.VIDEO || isVideoShelfTitle(titleLower)) return@forEach
            val isQuickShelf = shelf.layout == ShelfLayout.LIST || titleLower.contains("quick pick")
            shelf.items.forEach { item ->
                if (item.isVideo) return@forEach
                when {
                    item.videoId != null -> {
                        val s = BitChordMappers.shelfItemToSong(item) ?: return@forEach
                        if (isQuickShelf) {
                            quickPickSongs.putIfAbsent(s.id, s)
                        } else {
                            heroSongs.putIfAbsent(s.id, s)
                        }
                    }
                    item.browseId?.startsWith("UC") == true -> {
                        BitChordMappers.shelfItemToArtist(item)?.let { artists.putIfAbsent(it.id, it) }
                    }
                    item.browseId?.startsWith("MPRE") == true || titleLower.contains("album") || titleLower.contains("release") -> {
                        BitChordMappers.shelfItemToAlbum(item)?.let { albums.putIfAbsent(it.id, it) }
                    }
                    item.browseId != null && !item.browseId.startsWith("MPSP") && !item.browseId.startsWith("FE") -> {
                        BitChordMappers.shelfItemToPlaylist(item)?.let { playlists.putIfAbsent(it.id, it) }
                    }
                }
            }
        }

        val rawHero = heroSongs.values.toList().ifEmpty { quickPickSongs.values.toList() }
        val rawQuick = quickPickSongs.values.toList().ifEmpty { rawHero }
        // Rotate across the genuine YouTube Music pool on pull-to-refresh so Top Picks & Quick Picks
        // visibly refresh every time (still 100% pure YouTube Music, never Guest brain).
        val epoch = signedInRefreshEpoch
        fun <T> rotateSlice(list: List<T>, limit: Int, step: Int): List<T> {
            if (list.size <= 1 || epoch <= 0) return list.take(limit)
            val offset = (epoch * step) % list.size
            val rotated = list.drop(offset) + list.take(offset)
            return rotated.take(limit)
        }
        val finalHero = rotateSlice(rawHero, limit = 20, step = 4)
        val finalQuick = rotateSlice(rawQuick, limit = 25, step = 6)

        if (finalHero.isEmpty() && finalQuick.isEmpty() && playlists.isEmpty() && albums.isEmpty() && artists.isEmpty()) {
            val cachedSignedIn = homeCache?.takeIf { homeCacheSignedIn }
                ?: loadHomeFeedSnapshot(expectedSignedIn = true)?.first
            if (cachedSignedIn != null) {
                return@coroutineScope cachedSignedIn.copy(
                    source = RecommendationSource.YOUTUBE_MUSIC_CACHED,
                    notice = "YouTube Music returned no recommendations right now. Showing your saved feed.",
                )
            }
            throw MusicException("No recommendations returned by YouTube Music yet. Pull to refresh or listen to a few tracks.")
        }

        HomeFeed(
            heroSongs = finalHero,
            quickPicks = finalQuick,
            playlists = playlists.values.take(12),
            albums = albums.values.take(12),
            artists = artists.values.take(12),
            source = RecommendationSource.YOUTUBE_MUSIC,
            notice = null,
        )
    }

    /** Guest engine: SATURN's own [SaturnRecommendationBrain] discovery feed (unchanged). */
    private suspend fun loadGuestHomeFeed(epoch: Int = 0): HomeFeed = coroutineScope {
        // 1) Read user listening history + multi-signal brain profile (completions, skips, likes,
        //    playlist adds, searches, subscriptions, mood taps, time-of-day bucket & refresh epoch).
        val recentRows = runCatching { recentDao.getRecent() }.getOrDefault(emptyList())
        val likedRows = runCatching { likedDao.getRecent() }.getOrDefault(emptyList())
        val cachedMap = runCatching { cachedDao.getAll() }.getOrDefault(emptyList())
            .associate { it.id to BitChordMappers.fromCachedEntity(it) }
        val recentSongs = recentRows.mapNotNull { cachedMap[it.songId] ?: songCache[it.songId] }
        val likedSongs = likedRows.mapNotNull { cachedMap[it.songId] ?: songCache[it.songId] }
        val recentIds = recentSongs.map { it.id }.toSet()

        val profile = brain?.buildDiscoveryProfile(
            fallbackRecent = recentSongs,
            fallbackLiked = likedSongs,
            refreshEpoch = epoch,
        )

        val seedVideoIds = profile?.seedVideoIds?.takeIf { it.isNotEmpty() } ?: run {
            val seedCandidates = (recentSongs.take(8) + likedSongs.take(8) + recentSongs.drop(8) + likedSongs.drop(8))
                .filter { !it.videoId.isNullOrBlank() }
                .distinctBy { it.id }
            val officialSeeds = seedCandidates.filter { isOfficialAudioSong(it) }
            (officialSeeds + seedCandidates).distinctBy { it.id }.mapNotNull { it.videoId }.take(3)
        }

        val topArtistNames = profile?.topArtists?.takeIf { it.isNotEmpty() } ?: run {
            val artistCounts = LinkedHashMap<String, Int>()
            (likedSongs + recentSongs).forEach { song ->
                val name = song.artistName.trim()
                if (name.isNotBlank() && !name.equals("Unknown artist", true) && !name.equals("YouTube Music", true)) {
                    artistCounts[name] = (artistCounts[name] ?: 0) + 1
                }
            }
            artistCounts.entries.sortedByDescending { it.value }.map { it.key }.take(2)
        }

        val discoveryQueries = profile?.discoveryQueries.orEmpty()

        // 2) Fetch personalized radios, top-artist releases, search-intent/time-of-day discovery,
        //    and Home/New Releases in parallel — strictly official audio releases!
        val radioJobs = seedVideoIds.take(3).map { vid ->
            async { withTimeoutOrNull(8_000) { YtMusicRepository.radio(vid).getOrDefault(emptyList()) }.orEmpty() }
        }
        val artistSongJobs = topArtistNames.take(3).map { name ->
            async { withTimeoutOrNull(7_000) { YtMusicRepository.search(name, SearchFilter.SONGS).getOrDefault(emptyList()) }.orEmpty() }
        }
        val artistAlbumJobs = topArtistNames.take(2).map { name ->
            async { withTimeoutOrNull(7_000) { YtMusicRepository.search(name, SearchFilter.ALBUMS).getOrDefault(emptyList()) }.orEmpty() }
        }
        val discoveryQueryJobs = discoveryQueries.take(2).map { q ->
            async { withTimeoutOrNull(7_000) { YtMusicRepository.search(q, SearchFilter.SONGS).getOrDefault(emptyList()) }.orEmpty() }
        }
        val homeJob = async { withTimeoutOrNull(9_000) { YtMusicRepository.home().getOrNull() } }
        val newReleasesJob = async { withTimeoutOrNull(8_000) { YtMusicRepository.homeSupplement("FEmusic_new_releases").getOrNull().orEmpty() }.orEmpty() }
        val exploreJob = async { withTimeoutOrNull(8_000) { YtMusicRepository.homeSupplement("FEmusic_explore").getOrNull().orEmpty() }.orEmpty() }

        val personalizedRadioLists = radioJobs.map { job ->
            job.await()
                .filter { isOfficialAudioTrack(it) }
                .mapNotNull { BitChordMappers.toSaturnSong(it) }
                .filter { isOfficialAudioSong(it) }
        }
        val personalizedSongs = LinkedHashMap<String, Song>()
        val maxRadioLen = personalizedRadioLists.maxOfOrNull { it.size } ?: 0
        for (i in 0 until maxRadioLen) {
            for (list in personalizedRadioLists) {
                val song = list.getOrNull(i) ?: continue
                if (song.id !in recentIds) {
                    personalizedSongs.putIfAbsent(song.id, song)
                }
            }
        }
        val discoverySongs = LinkedHashMap<String, Song>()
        discoveryQueryJobs.forEach { job ->
            extractOfficialSongs(job.await()).forEach { s ->
                discoverySongs.putIfAbsent(s.id, s)
            }
        }
        val artistOfficialSongs = LinkedHashMap<String, Song>()
        artistSongJobs.forEach { job ->
            extractOfficialSongs(job.await()).forEach { s ->
                artistOfficialSongs.putIfAbsent(s.id, s)
            }
        }

        val personalAlbums = LinkedHashMap<String, Album>()
        artistAlbumJobs.forEach { job ->
            job.await().filterIsInstance<SearchResult.Browse>().forEach { res ->
                if (!hasVideoMarker(res.item.title) && isOfficialAudioHost(res.item.thumbnailUrl)) {
                    BitChordMappers.browseItemToAlbum(res.item)?.let { personalAlbums.putIfAbsent(it.id, it) }
                }
            }
        }

        val home = homeJob.await()
        home?.chips?.forEach { chip ->
            if (chip.title.isNotBlank() && chip.params.isNotBlank()) {
                homeChipParams[chip.title.lowercase()] = chip.params
            }
        }
        val extraShelves = newReleasesJob.await() + exploreJob.await()
        val allShelves = home?.shelves.orEmpty() + extraShelves

        val homeHeroSongs = LinkedHashMap<String, Song>()
        val homeQuickPicks = LinkedHashMap<String, Song>()
        val playlists = LinkedHashMap<String, Playlist>()
        val albums = LinkedHashMap<String, Album>()
        val artists = LinkedHashMap<String, Artist>()

        allShelves.forEach { shelf ->
            val titleLower = shelf.title.lowercase()
            // Strictly skip video, live, shorts, and podcast shelves.
            if (shelf.layout == ShelfLayout.VIDEO || isVideoShelfTitle(titleLower)) return@forEach
            val isQuickShelf = shelf.layout == ShelfLayout.LIST || titleLower.contains("quick pick")
            shelf.items.forEach { item ->
                if (item.isVideo || hasVideoMarker(item.title) || isVideoSubtitle(item.subtitle)) return@forEach
                when {
                    item.videoId != null -> {
                        if (!isOfficialAudioShelfItem(item)) return@forEach
                        val s = BitChordMappers.shelfItemToSong(item)
                        if (s != null && isOfficialAudioSong(s)) {
                            if (isQuickShelf) homeQuickPicks.putIfAbsent(s.id, s)
                            else homeHeroSongs.putIfAbsent(s.id, s)
                        }
                    }
                    item.browseId?.startsWith("UC") == true -> {
                        if (isOfficialAudioHost(item.thumbnailUrl)) {
                            BitChordMappers.shelfItemToArtist(item)?.let { artists.putIfAbsent(it.id, it) }
                        }
                    }
                    item.browseId?.startsWith("MPRE") == true || titleLower.contains("album") || titleLower.contains("release") -> {
                        if (isOfficialAudioHost(item.thumbnailUrl)) {
                            BitChordMappers.shelfItemToAlbum(item)?.let { albums.putIfAbsent(it.id, it) }
                        }
                    }
                    item.browseId != null -> {
                        if (!item.browseId.startsWith("MPSP") && !item.browseId.startsWith("FE") && isOfficialAudioHost(item.thumbnailUrl)) {
                            BitChordMappers.shelfItemToPlaylist(item)?.let { playlists.putIfAbsent(it.id, it) }
                        }
                    }
                }
            }
        }

        // Fill any empty slots strictly with official audio releases (SearchFilter.SONGS / ALBUMS / etc.).
        if ((personalizedSongs.isEmpty() && homeHeroSongs.isEmpty() && homeQuickPicks.isEmpty()) ||
            artists.isEmpty() || (personalAlbums.isEmpty() && albums.isEmpty()) || playlists.isEmpty()
        ) {
            val sJob = if (personalizedSongs.isEmpty() && homeHeroSongs.isEmpty() && homeQuickPicks.isEmpty()) {
                async { YtMusicRepository.search("Top songs", SearchFilter.SONGS).getOrNull().orEmpty() }
            } else null
            val aJob = if (artists.isEmpty()) {
                async { YtMusicRepository.search("Popular artists", SearchFilter.ARTISTS).getOrNull().orEmpty() }
            } else null
            val alJob = if (personalAlbums.isEmpty() && albums.isEmpty()) {
                async { YtMusicRepository.search("New albums", SearchFilter.ALBUMS).getOrNull().orEmpty() }
            } else null
            val plJob = if (playlists.isEmpty()) {
                async { YtMusicRepository.search("Top playlists", SearchFilter.PLAYLISTS).getOrNull().orEmpty() }
            } else null

            sJob?.await()?.forEach { res ->
                val raw = (res as? SearchResult.Track)?.song ?: (res as? SearchResult.TopTrack)?.song
                if (raw != null && isOfficialAudioTrack(raw)) {
                    BitChordMappers.toSaturnSong(raw)
                        ?.takeIf { isOfficialAudioSong(it) }
                        ?.let { homeHeroSongs.putIfAbsent(it.id, it) }
                }
            }
            aJob?.await()?.filterIsInstance<SearchResult.Browse>()?.forEach {
                BitChordMappers.browseItemToArtist(it.item)?.let { a -> artists.putIfAbsent(a.id, a) }
            }
            alJob?.await()?.filterIsInstance<SearchResult.Browse>()?.forEach {
                if (!hasVideoMarker(it.item.title) && isOfficialAudioHost(it.item.thumbnailUrl)) {
                    BitChordMappers.browseItemToAlbum(it.item)?.let { a -> albums.putIfAbsent(a.id, a) }
                }
            }
            plJob?.await()?.filterIsInstance<SearchResult.Browse>()?.forEach {
                if (!hasVideoMarker(it.item.title) && isOfficialAudioHost(it.item.thumbnailUrl)) {
                    BitChordMappers.browseItemToPlaylist(it.item)?.let { p -> playlists.putIfAbsent(p.id, p) }
                }
            }
        }

        // Score and diversify EVERY shelf using SaturnRecommendationBrain (anti-fatigue,
        // skip suppression, time-of-day match, search intent, likes/completions, refresh jitter).
        val allOfficialPool = (personalizedSongs.values + discoverySongs.values + artistOfficialSongs.values + homeHeroSongs.values + homeQuickPicks.values)
            .filter { isOfficialAudioSong(it) }
            .distinctBy { it.id }

        val finalHero = brain?.rankForHome(
            candidates = allOfficialPool,
            limit = 20,
            refreshEpoch = epoch,
            allowRecentFavorites = false,
            maxPerArtistWindow = 1,
        ) ?: allOfficialPool.take(20)

        val heroTopIds = finalHero.take(6).mapTo(HashSet()) { it.id }
        val quickPool = allOfficialPool.filterNot { it.id in heroTopIds }.ifEmpty { allOfficialPool }
        val finalQuick = brain?.rankForHome(
            candidates = quickPool,
            limit = 25,
            refreshEpoch = epoch + 1,
            allowRecentFavorites = false,
            maxPerArtistWindow = 1,
        ) ?: quickPool.take(25)

        // Official albums: blend user's favorite artists' albums first, then new releases.
        val artistRankScores = brain?.rankArtists(
            (personalAlbums.values + albums.values).map { it.artistName }.distinct()
        ).orEmpty()
        val finalAlbums = (personalAlbums.values + albums.values)
            .distinctBy { it.id }
            .sortedByDescending { artistRankScores[it.artistName] ?: 0.0 }
            .take(12)

        val finalArtists = artists.values
            .distinctBy { it.id }
            .sortedByDescending { brain?.rankArtists(listOf(it.name))?.get(it.name) ?: 0.0 }
            .take(12)

        if (finalHero.isEmpty() && finalQuick.isEmpty() && playlists.isEmpty() && finalAlbums.isEmpty() && finalArtists.isEmpty()) {
            throw MusicException("Couldn't load Home right now. Check your connection and try again.")
        }

        HomeFeed(
            heroSongs = finalHero,
            quickPicks = finalQuick,
            playlists = playlists.values.take(12),
            albums = finalAlbums,
            artists = finalArtists,
            source = RecommendationSource.SATURN_GUEST,
        )
    }

    override suspend fun search(query: String): MetadataSearchResult {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return MetadataSearchResult()
        // Official songs ONLY via YouTube Music's SONGS filter + strict official-audio filtering.
        val firstPage = YtMusicRepository.searchPage(trimmed, SearchFilter.SONGS).getOrElse {
            throw MusicException("Search failed. Check your connection and try again.", it)
        }
        val collected = LinkedHashMap<String, Song>()
        extractOfficialSongs(firstPage.rows).forEach { collected.putIfAbsent(it.id, it) }
        var continuation = firstPage.continuation

        // If the first page returned very few official songs, fetch one more page immediately.
        if (collected.size < 8 && continuation != null) {
            val next = attempt { YtMusicRepository.searchContinuation(continuation!!, SearchFilter.SONGS).getOrNull() }
            if (next != null) {
                extractOfficialSongs(next.rows).forEach { collected.putIfAbsent(it.id, it) }
                continuation = next.continuation?.takeIf { it != continuation }
            }
        }

        val songs = collected.values.toList()
        rememberSongs(songs)
        return MetadataSearchResult(
            songs = songs,
            songsContinuation = continuation,
        )
    }

    override suspend fun searchByFilter(query: String, filterName: String): MetadataSearchResult {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return MetadataSearchResult()
        return when (filterName.uppercase()) {
            "SONGS" -> search(trimmed)
            "ALBUMS" -> {
                val page = YtMusicRepository.searchPage(trimmed, SearchFilter.ALBUMS).getOrElse {
                    throw MusicException("Search failed. Check your connection and try again.", it)
                }
                MetadataSearchResult(
                    albums = page.rows.filterIsInstance<SearchResult.Browse>()
                        .mapNotNull { BitChordMappers.browseItemToAlbum(it.item) }
                        .distinctBy { it.id },
                )
            }
            "PLAYLISTS" -> {
                val page = YtMusicRepository.searchPage(trimmed, SearchFilter.PLAYLISTS).getOrElse {
                    throw MusicException("Search failed. Check your connection and try again.", it)
                }
                MetadataSearchResult(
                    playlists = page.rows.filterIsInstance<SearchResult.Browse>()
                        .mapNotNull { BitChordMappers.browseItemToPlaylist(it.item) }
                        .distinctBy { it.id },
                )
            }
            "ARTISTS" -> {
                val page = YtMusicRepository.searchPage(trimmed, SearchFilter.ARTISTS).getOrElse {
                    throw MusicException("Search failed. Check your connection and try again.", it)
                }
                MetadataSearchResult(
                    artists = page.rows.filterIsInstance<SearchResult.Browse>()
                        .mapNotNull { BitChordMappers.browseItemToArtist(it.item) }
                        .distinctBy { it.id },
                )
            }
            "VIDEOS" -> {
                val page = YtMusicRepository.searchPage(trimmed, SearchFilter.VIDEOS).getOrElse {
                    throw MusicException("Search failed. Check your connection and try again.", it)
                }
                val videos = page.rows.mapNotNull { res ->
                    val raw = (res as? SearchResult.TopTrack)?.song ?: (res as? SearchResult.Track)?.song
                    raw?.let { BitChordMappers.toSaturnSong(it) }
                }.distinctBy { it.id }
                rememberSongs(videos)
                MetadataSearchResult(videos = videos)
            }
            else -> search(trimmed)
        }
    }

    override suspend fun searchSongsPage(token: String): RadioQueuePage {
        val trimmed = token.trim()
        if (trimmed.isEmpty()) return RadioQueuePage(emptyList(), null)
        val page = YtMusicRepository.searchContinuation(trimmed, SearchFilter.SONGS).getOrElse {
            throw MusicException("Couldn't load more songs right now.", it)
        }
        val songs = extractOfficialSongs(page.rows)
        rememberSongs(songs)
        val nextToken = page.continuation?.takeIf { it.isNotBlank() && it != trimmed }
        return RadioQueuePage(songs = songs, continuation = nextToken)
    }

    private fun extractOfficialSongs(rows: List<SearchResult>): List<Song> =
        rows.mapNotNull { res ->
            val raw = when (res) {
                is SearchResult.TopTrack -> res.song
                is SearchResult.Track -> res.song
                is SearchResult.Browse -> null
            } ?: return@mapNotNull null
            if (!isOfficialAudioTrack(raw)) return@mapNotNull null
            BitChordMappers.toSaturnSong(raw)?.takeIf { isOfficialAudioSong(it) }
        }.distinctBy { it.id }

    override suspend fun suggestions(query: String): List<String> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        return YtMusicRepository.searchSuggestions(trimmed).getOrDefault(emptyList())
    }

    override suspend fun collection(type: String, id: String): Collection = when {
        id.startsWith("uplay:") -> loadUserPlaylistCollection(id)
        type == "album" || type == "playlist" || type == "mix" || type == "radio" -> loadBrowseCollection(type, id)
        type == "artist" -> loadArtistCollection(id)
        else -> throw MusicException("This collection isn't available right now.")
    }

    private suspend fun loadUserPlaylistCollection(id: String): Collection {
        val playlist = playlistStore?.get(id)
            ?: throw MusicException("Playlist not found.")
        val songs = songsByIds(playlist.songIds)
        return Collection(
            id = playlist.id,
            title = playlist.title,
            subtitle = if (songs.size == 1) "Your playlist · 1 song" else "Your playlist · ${songs.size} songs",
            description = "Saved on this device",
            artworkRes = BitChordMappers.FALLBACK_ART,
            artworkUrl = playlist.artworkUrl ?: songs.firstOrNull()?.artworkUrl,
            songs = songs,
        )
    }

    private suspend fun loadBrowseCollection(type: String, id: String): Collection {
        val rawId = id.removePrefix("ytpl:").trim()
        val browseId = when {
            rawId.startsWith("VL") || rawId.startsWith("MPRE") || rawId.startsWith("FE") || rawId.startsWith("UC") -> rawId
            rawId.startsWith("PL") || rawId.startsWith("RD") || rawId.startsWith("OLAK") -> "VL$rawId"
            else -> rawId
        }
        val page = YtMusicRepository.browseSongs(browseId).getOrElse {
            throw MusicException("Couldn't load this collection right now.", it)
        }
        val allSongs = page.songs.toMutableList()
        var cont = page.continuation
        var pages = 0
        while (cont != null && pages < 5) {
            val next = YtMusicRepository.moreSongs(cont).getOrNull() ?: break
            if (next.songs.isEmpty()) break
            allSongs += next.songs
            cont = next.continuation?.takeIf { it != cont }
            pages++
        }
        val songs = allSongs.mapIndexedNotNull { idx, s ->
            BitChordMappers.toSaturnSong(s, trackNumber = idx + 1)
        }.distinctBy { it.id }
        if (songs.isEmpty()) throw MusicException("No playable songs were found in this collection.")

        rememberSongs(songs)
        val first = songs.first()
        val isAlbum = type == "album"
        val title = if (isAlbum) first.albumTitle.ifBlank { "Album" } else "Playlist"
        val subtitle = if (isAlbum) "Album · ${songs.size} songs" else "Playlist · ${songs.size} songs"
        val art = first.artworkUrl?.let { BitChordMappers.highResArt(it) }

        saveLibrary(
            type = if (isAlbum) "album" else "playlist",
            id = id,
            title = title,
            subtitle = subtitle,
            description = first.artistName,
            artworkUrl = art,
        )
        return Collection(
            id = id,
            title = title,
            subtitle = subtitle,
            description = first.artistName,
            artworkRes = BitChordMappers.FALLBACK_ART,
            artworkUrl = art,
            songs = songs,
        )
    }

    override suspend fun artistDetail(id: String): ArtistDetail {
        val rawId = resolveArtistBrowseId(id)
        // Use single-request artistLanding() so the Artist page renders in <1s instead of
        // hanging on unbounded multi-shelf pagination inside artistPage().
        val page = if (rawId.startsWith("UC")) {
            withTimeoutOrNull(9_000) {
                YtMusicRepository.artistLanding(rawId).getOrNull()
            }
        } else null

        if (page == null) {
            // Graceful fast fallback when channel lookup fails or returns null: search artist songs.
            val fallbackName = id.removePrefix("ytart:").removePrefix("ytch:").trim()
                .ifBlank { "Artist" }
            val rows = withTimeoutOrNull(7_000) {
                YtMusicRepository.search(fallbackName, SearchFilter.SONGS).getOrDefault(emptyList())
            }.orEmpty()
            val songs = extractOfficialSongs(rows).ifEmpty {
                rows.mapNotNull { res ->
                    val raw = (res as? SearchResult.TopTrack)?.song ?: (res as? SearchResult.Track)?.song
                    raw?.let { BitChordMappers.toSaturnSong(it) }
                }.distinctBy { it.id }
            }
            if (songs.isEmpty()) throw MusicException("Couldn't load this artist right now.")
            rememberSongs(songs)
            return ArtistDetail(
                id = id,
                name = fallbackName.replaceFirstChar { it.uppercase() },
                bannerUrl = songs.firstOrNull()?.artworkUrl?.let { BitChordMappers.highResArt(it) },
                topSongs = songs,
            )
        }

        // Optionally expand top songs with a short timeout so we never block rendering.
        val expandedSongs = if (page.songs.size < 10 && page.moreSongsBrowseId != null) {
            withTimeoutOrNull(3_000) {
                YtMusicRepository.browseSongs(page.moreSongsBrowseId).getOrNull()?.songs
            }?.takeIf { it.isNotEmpty() } ?: page.songs
        } else {
            page.songs
        }

        val topSongs = expandedSongs.mapIndexedNotNull { idx, s ->
            BitChordMappers.toSaturnSong(s, trackNumber = idx + 1)
        }.distinctBy { it.id }
        rememberSongs(topSongs)

        val albums = LinkedHashMap<String, Album>()
        val singles = LinkedHashMap<String, Album>()
        val related = LinkedHashMap<String, Artist>()
        page.sections.forEach { section ->
            val t = section.title.lowercase()
            section.items.forEach { item ->
                when {
                    t.contains("single") || t.contains("ep") -> {
                        if (item.browseId != null) {
                            BitChordMappers.shelfItemToAlbum(item)?.let { singles.putIfAbsent(it.id, it) }
                        }
                    }
                    t.contains("album") || item.browseId?.startsWith("MPRE") == true -> {
                        if (item.browseId != null) {
                            BitChordMappers.shelfItemToAlbum(item)?.let { albums.putIfAbsent(it.id, it) }
                        }
                    }
                    t.contains("fan") || t.contains("related") || t.contains("similar") || item.browseId?.startsWith("UC") == true -> {
                        if (item.browseId != null) {
                            BitChordMappers.shelfItemToArtist(item)?.let { related.putIfAbsent(it.id, it) }
                        }
                    }
                }
            }
        }
        val name = page.name?.takeIf { it.isNotBlank() }
            ?: topSongs.firstOrNull()?.artistName
            ?: id.removePrefix("ytart:").removePrefix("ytch:").replaceFirstChar { it.uppercase() }
        val banner = page.thumbnailUrl?.let { BitChordMappers.highResArt(it) }
        return ArtistDetail(
            id = if (rawId.startsWith("yt")) rawId else "ytch:$rawId",
            name = name,
            bannerUrl = banner,
            description = page.description?.takeIf { it.isNotBlank() },
            monthlyListeners = page.monthlyListenerCount?.takeIf { it.isNotBlank() },
            subscriberCount = page.subscriberCountText?.takeIf { it.isNotBlank() },
            topSongs = topSongs,
            albums = albums.values.toList(),
            singles = singles.values.toList(),
            relatedArtists = related.values.toList(),
        )
    }

    private suspend fun resolveArtistBrowseId(id: String): String {
        val cleaned = id.removePrefix("ytch:").trim()
        if (!cleaned.startsWith("ytart:") && cleaned.startsWith("UC")) return cleaned
        val query = cleaned.removePrefix("ytart:").trim()
        if (query.isBlank()) return cleaned
        val hit = withTimeoutOrNull(5_000) {
            YtMusicRepository.search(query, SearchFilter.ARTISTS)
                .getOrNull()
                ?.filterIsInstance<SearchResult.Browse>()
                ?.firstOrNull()
        }
        return hit?.item?.browseId?.takeIf { it.startsWith("UC") } ?: query
    }

    private suspend fun loadArtistCollection(id: String): Collection {
        val rawId = id.removePrefix("ytch:").removePrefix("ytart:").trim()
        val page = YtMusicRepository.artistPage(rawId).getOrElse {
            throw MusicException("Couldn't load this artist right now.", it)
        }
        val songs = page.songs.mapIndexedNotNull { idx, s ->
            BitChordMappers.toSaturnSong(s, trackNumber = idx + 1)
        }.distinctBy { it.id }
        if (songs.isEmpty()) throw MusicException("No songs were found for this artist right now.")
        rememberSongs(songs)

        val artistName = page.name?.takeIf { it.isNotBlank() } ?: songs.first().artistName
        val art = page.thumbnailUrl?.let { BitChordMappers.highResArt(it) }
        val tagline = page.description?.lineSequence()?.firstOrNull { it.isNotBlank() }?.take(140)
            ?: page.monthlyListenerCount?.takeIf { it.isNotBlank() }
            ?: "Artist on YouTube Music"

        saveLibrary(
            type = "artist",
            id = id,
            title = artistName,
            subtitle = "Artist",
            description = tagline,
            artworkUrl = art,
        )
        return Collection(
            id = id,
            title = artistName,
            subtitle = "Artist · Top songs",
            description = tagline,
            artworkRes = BitChordMappers.FALLBACK_ART,
            artworkUrl = art,
            songs = songs,
        )
    }

    override suspend fun radioCandidates(seed: Song): List<Song> = radioPage(seed).songs

    override suspend fun radioPage(seed: Song): RadioQueuePage {
        val vid = seed.videoId?.takeIf { it.isNotBlank() } ?: return RadioQueuePage(emptyList())
        val items = withTimeoutOrNull(9_000) {
            YtMusicRepository.radio(vid).getOrDefault(emptyList())
        }.orEmpty()
        val officialOnly = items.filter { isOfficialAudioTrack(it) }
        val chosen = officialOnly.ifEmpty { items }
        val mapped = chosen.mapNotNull { BitChordMappers.toSaturnSong(it) }
            .filter { it.id != seed.id && !it.videoId.isNullOrBlank() }
            .distinctBy { it.id }
        rememberSongs(mapped)
        return RadioQueuePage(songs = mapped, continuation = null)
    }

    /** Pure BitChord radio queue (no recommendation brain mixing — brain is strictly for Home). */
    suspend fun buildSmartRadioQueue(
        seed: Song,
        isMixMode: Boolean = false,
        excludeIds: Set<String> = emptySet(),
        limit: Int = 26,
    ): List<Song> {
        val page = radioPage(seed)
        return page.songs
            .filter { it.id != seed.id && it.id !in excludeIds && !it.videoId.isNullOrBlank() }
            .distinctBy { it.id }
            .take(limit)
    }

    override suspend fun radioContinuation(token: String): RadioQueuePage = RadioQueuePage(emptyList())

    override suspend fun recommendations(seed: Song, limit: Int): List<Song> =
        radioPage(seed).songs.filter { it.id != seed.id }.take(limit)

    override suspend fun lyrics(song: Song): Lyrics {
        lyricsMemory[song.id]?.let { return it }

        // Check Room cache first for instant display (preserving full word/syllable sync!).
        runCatching { lyricsDao.get(song.id) }.getOrNull()?.let { row ->
            val hasNewFormat = row.syncedJson?.contains("\"w\"") == true
            val isWordSyncSource = row.source.contains("Better", true) ||
                row.source.contains("Plus", true) ||
                row.source.contains("Bini", true) ||
                row.source.contains("Simp", true) ||
                row.source.contains("Apple", true)
            if (hasNewFormat || !isWordSyncSource || row.syncedJson.isNullOrBlank()) {
                val rawRows = row.syncedJson?.let {
                    runCatching { json.decodeFromString<List<CachedLine>>(it) }.getOrNull()
                }.orEmpty()
                val synced = rawRows.filter { it.s.isNotBlank() }.map { SyncedLyricLine(it.t, it.s) }
                val rich = rawRows.map { it.toBcLine() }
                val hasTiming = rich.any { it.timeMs > 0L || it.words.isNotEmpty() }
                val cached = Lyrics(
                    plain = row.plain,
                    synced = synced,
                    source = row.source,
                    richLines = if (hasTiming) rich else emptyList(),
                )
                lyricsMemory[song.id] = cached
                return cached
            }
        }

        val videoId = song.videoId?.takeIf { it.isNotBlank() } ?: song.id
        // BitChord's LyricsRepository races ALL 10+ word-synced providers in parallel!
        val result = try {
            LyricsRepository.lyrics(
                videoId = videoId,
                title = song.title,
                artist = song.artistName,
                durationMs = song.durationSeconds * 1000L,
                album = song.albumTitle.takeIf { it.isNotBlank() && !it.equals("YouTube Music", ignoreCase = true) },
                prioritizeSyllableSync = true,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            null
        }

        val mapped = result?.let {
            BitChordMappers.toSaturnLyrics(it.lines, it.source.label)
        } ?: song.lyrics?.takeIf { it.isNotBlank() }?.let {
            Lyrics(plain = it, source = "Bundled")
        } ?: return Lyrics(plain = null)

        lyricsMemory[song.id] = mapped
        runCatching {
            val syncedJson = when {
                mapped.richLines.isNotEmpty() -> json.encodeToString(mapped.richLines.map { CachedLine.fromBc(it) })
                mapped.synced.isNotEmpty() -> json.encodeToString(mapped.synced.map { CachedLine(it.timeMs, it.text) })
                else -> null
            }
            lyricsDao.upsert(
                CachedLyricsEntity(
                    songId = song.id,
                    plain = mapped.plain,
                    syncedJson = syncedJson,
                    source = mapped.source,
                )
            )
        }
        return mapped
    }

    suspend fun clearLyricsCache() {
        lyricsMemory.clear()
        runCatching { lyricsDao.clear() }
    }

    // ---------------------------------------------------------------- player persistence

    override suspend fun savePlayerState(state: PersistedPlayerState) {
        persistMutex.withLock {
            playerStateDao.upsert(
                PlayerStateEntity(
                    id = 0,
                    queueIds = state.queueIds.joinToString("\n"),
                    currentIndex = state.currentIndex,
                    positionMs = state.positionMs,
                    shuffle = state.shuffle,
                    repeatMode = state.repeatMode.name,
                    radioActive = state.radioEnabled,
                    radioSeedId = state.radioSeedId,
                    updatedAt = System.currentTimeMillis(),
                )
            )
        }
    }

    override suspend fun loadPlayerState(): PersistedPlayerState? {
        val row = playerStateDao.get() ?: return null
        val ids = row.queueIds.split("\n").filter { it.isNotBlank() }
        if (ids.isEmpty()) return null
        return PersistedPlayerState(
            queueIds = ids,
            currentIndex = row.currentIndex,
            positionMs = row.positionMs,
            shuffle = row.shuffle,
            repeatMode = enumValues<RepeatMode>().firstOrNull { it.name == row.repeatMode } ?: RepeatMode.OFF,
            radioEnabled = row.radioActive,
            radioSeedId = row.radioSeedId,
        )
    }

    override suspend fun songsByIds(ids: List<String>): List<Song> {
        if (ids.isEmpty()) return emptyList()
        val cached = runCatching { cachedDao.getAll() }.getOrDefault(emptyList())
            .associate { it.id to BitChordMappers.fromCachedEntity(it) }
        return ids.mapNotNull { id -> cached[id] ?: sampleSongById[id] ?: songCache[id] }
    }

    // ---------------------------------------------------------------- sync lookups

    override fun song(id: String): Song? =
        songCache[id] ?: sampleSongById[id]?.also { songCache[id] = it }

    override fun album(id: String): Album? = sampleAlbumById[id]
    override fun artist(id: String): Artist? = sampleArtistById[id]
    override fun playlist(id: String): Playlist? = samplePlaylistById[id]
    override fun albumSongs(albumId: String): List<Song> =
        sampleAlbumById[albumId]?.songIds?.mapNotNull { song(it) }.orEmpty()
    override fun artistSongs(artistId: String): List<Song> =
        sampleArtistById[artistId]?.songIds?.mapNotNull { song(it) }.orEmpty()
    override fun playlistSongs(playlistId: String): List<Song> =
        samplePlaylistById[playlistId]?.songIds?.mapNotNull { song(it) }.orEmpty()

    // ---------------------------------------------------------------- helpers

    private suspend fun rememberSongs(songs: List<Song>) {
        val valid = songs.filter { it.id.isNotBlank() }.distinctBy { it.id }
        if (valid.isEmpty()) return
        valid.forEach { songCache[it.id] = it }
        runCatching { cachedDao.upsertAll(valid.map { BitChordMappers.toCachedEntity(it) }) }
    }

    private suspend fun saveLibrary(
        type: String,
        id: String,
        title: String,
        subtitle: String,
        description: String,
        artworkUrl: String?,
    ) {
        runCatching {
            libraryDao.upsertAll(
                listOf(
                    LibraryItemEntity(
                        itemKey = "$type:$id",
                        type = type,
                        itemId = id,
                        title = title,
                        subtitle = subtitle,
                        description = description,
                        artworkUrl = artworkUrl,
                        addedAt = System.currentTimeMillis(),
                    )
                )
            )
        }
    }

    private fun lookupMap(cached: List<CachedSongEntity>): Map<String, Song> {
        val byId = HashMap<String, Song>(cached.size + sampleSongById.size)
        sampleSongById.forEach { (id, s) -> byId[id] = s }
        cached.forEach { entity ->
            val s = BitChordMappers.fromCachedEntity(entity)
            songCache[entity.id] = s
            byId[entity.id] = s
        }
        return byId
    }

    private suspend fun <T> attempt(block: suspend () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Throwable) {
        null
    }

    @Serializable
    private data class CachedSyllable(val a: Long, val b: Long, val c: Int, val d: Int) {
        fun toBc(): LyricSyllable = LyricSyllable(a, b, c, d)
        companion object {
            fun fromBc(s: LyricSyllable) = CachedSyllable(s.startMs, s.endMs, s.startChar, s.endChar)
        }
    }

    @Serializable
    private data class CachedWord(
        val a: Long,
        val b: Long,
        val x: String,
        val y: List<CachedSyllable> = emptyList(),
    ) {
        fun toBc(): LyricWord = LyricWord(a, b, x, y.map { it.toBc() })
        companion object {
            fun fromBc(w: LyricWord) = CachedWord(w.startMs, w.endMs, w.text, w.syllables.map { CachedSyllable.fromBc(it) })
        }
    }

    @Serializable
    private data class CachedLine(
        val t: Long,
        val s: String,
        val w: List<CachedWord> = emptyList(),
        val e: Long? = null,
        val bg: CachedLine? = null,
        val al: String? = null,
    ) {
        fun toBcLine(): BcLyricLine = BcLyricLine(
            timeMs = t,
            text = s,
            words = w.map { it.toBc() },
            sungUntilMs = e,
            background = bg?.toBcLine(),
            alignment = if (al == "E") LyricAlignment.End else LyricAlignment.Start,
        )
        companion object {
            fun fromBc(l: BcLyricLine): CachedLine = CachedLine(
                t = l.timeMs,
                s = l.text,
                w = l.words.map { CachedWord.fromBc(it) },
                e = l.sungUntilMs,
                bg = l.background?.let { fromBc(it) },
                al = if (l.alignment == LyricAlignment.End) "E" else null,
            )
        }
    }

    companion object {
        private val VIDEO_TITLE_REGEX = Regex(
            pattern = """\b(official\s+(music\s+)?video|music\s+video|full\s+video|lyric(s)?\s+video|official\s+visualizer|visualizer|live\s+(at|in|from|performance|session|concert)|music\s+film|teaser|trailer|shorts?|behind\s+the\s+scenes|reaction|vlog|interview|podcast|episode)\b""",
            option = RegexOption.IGNORE_CASE,
        )

        private val VIDEO_SUBTITLE_REGEX = Regex(
            pattern = """\b(\d+(\.\d+)?[kmb]?\s+views?|podcast|episode)\b""",
            option = RegexOption.IGNORE_CASE,
        )

        fun isOfficialAudioHost(url: String?): Boolean {
            if (url.isNullOrBlank()) return false
            val host = url.substringAfter("://", "")
                .ifEmpty { url.substringAfter("//", "") }
                .substringBefore('/')
                .substringBefore(':')
                .substringBefore('?')
                .lowercase()
            return host == "googleusercontent.com" || host.endsWith(".googleusercontent.com") ||
                host == "ggpht.com" || host.endsWith(".ggpht.com")
        }

        fun hasVideoMarker(title: String): Boolean = VIDEO_TITLE_REGEX.containsMatchIn(title)

        fun isVideoSubtitle(subtitle: String): Boolean = VIDEO_SUBTITLE_REGEX.containsMatchIn(subtitle)

        private fun isVideoShelfTitle(titleLower: String): Boolean =
            titleLower.contains("video") ||
                titleLower.contains("live performance") ||
                titleLower.contains("shorts") ||
                titleLower.contains("podcast") ||
                titleLower.contains("episode") ||
                titleLower.contains("watch")

        fun isOfficialAudioTrack(song: BcSong): Boolean =
            !song.isVideo &&
                !song.isVideoOrigin &&
                !song.isPodcast &&
                isOfficialAudioHost(song.thumbnailUrl) &&
                !hasVideoMarker(song.title)

        fun isOfficialAudioShelfItem(item: ShelfItem): Boolean =
            !item.isVideo &&
                isOfficialAudioHost(item.thumbnailUrl) &&
                !hasVideoMarker(item.title) &&
                !isVideoSubtitle(item.subtitle)

        fun isOfficialAudioSong(song: Song): Boolean =
            isOfficialAudioHost(song.artworkUrl) && !hasVideoMarker(song.title)
    }
}

/**
 * Pure cache & source isolation policy for the two-engine Home recommendation system.
 * Kept free of Android dependencies so it can be unit tested directly on the JVM.
 */
object HomeSourcePolicy {
    const val SIGNED_IN_CACHE_TTL_MS: Long = 5L * 60L * 1000L
    const val GUEST_CACHE_TTL_MS: Long = 10L * 60L * 1000L
    const val RESUME_REFRESH_COOLDOWN_MS: Long = 3L * 60L * 1000L

    fun shouldLoadSnapshotForMode(
        snapshotIsSignedIn: Boolean,
        currentlySignedIn: Boolean,
    ): Boolean = snapshotIsSignedIn == currentlySignedIn

    fun shouldUseCachedHome(
        hasCachedFeed: Boolean,
        cachedIsSignedIn: Boolean,
        currentlySignedIn: Boolean,
        cachedSignature: String,
        currentSignature: String,
        cachedAtMs: Long,
        nowMs: Long,
        forceRefresh: Boolean,
        cachedIsFallback: Boolean = false,
    ): Boolean {
        if (forceRefresh || !hasCachedFeed) return false
        if (cachedIsSignedIn != currentlySignedIn) return false
        if (cachedIsFallback) return false
        if (cachedSignature != currentSignature) return false
        val ttl = if (currentlySignedIn) SIGNED_IN_CACHE_TTL_MS else GUEST_CACHE_TTL_MS
        if (cachedAtMs <= 0L) return false
        return (nowMs - cachedAtMs) in 0 until ttl
    }

    fun shouldRefreshOnResume(
        lastRefreshAtMs: Long,
        nowMs: Long,
    ): Boolean = lastRefreshAtMs <= 0L || (nowMs - lastRefreshAtMs) >= RESUME_REFRESH_COOLDOWN_MS
}
