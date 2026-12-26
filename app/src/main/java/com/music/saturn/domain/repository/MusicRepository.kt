package com.music.saturn.domain.repository

import com.music.saturn.data.integration.HomeFeed
import com.music.saturn.data.integration.Lyrics
import com.music.saturn.data.integration.MetadataSearchResult
import com.music.saturn.domain.model.Album
import com.music.saturn.domain.model.Artist
import com.music.saturn.domain.model.ArtistDetail
import com.music.saturn.domain.model.Collection
import com.music.saturn.domain.model.Playlist
import com.music.saturn.domain.model.Song
import com.music.saturn.player.RepeatMode
import kotlinx.coroutines.flow.Flow

data class ContinueListening(
    val song: Song,
    val progress: Float,
    val positionMs: Long,
)

/** One page of YouTube Music radio recommendations plus the token for the next page. */
data class RadioQueuePage(
    val songs: List<Song>,
    val continuation: String? = null,
)

data class PersistedPlayerState(
    val queueIds: List<String>,
    val currentIndex: Int,
    val positionMs: Long,
    val shuffle: Boolean,
    val repeatMode: RepeatMode,
    val radioEnabled: Boolean,
    val radioSeedId: String?,
)

/**
 * Single metadata/persistence boundary for the UI. Live data comes from YouTube Music via
 * NewPipeExtractor; Room remembers liked songs, recents, opened collections, cached song metadata
 * and the last player state. SampleCatalog stays only as a last-resort offline fallback.
 */
interface MusicRepository {
    val catalog: List<Song>
    val albums: List<Album>
    val artists: List<Artist>
    val playlists: List<Playlist>

    fun likedSongs(): Flow<List<Song>>
    fun recentlyPlayed(): Flow<List<Song>>
    fun continueListening(): Flow<List<ContinueListening>>
    fun recentSearches(): Flow<List<String>>
    fun savedPlaylists(): Flow<List<Playlist>>
    fun savedAlbums(): Flow<List<Album>>
    fun savedArtists(): Flow<List<Artist>>

    suspend fun toggleLike(songId: String)
    suspend fun recordPlayed(song: Song, positionMs: Long = 0L)
    suspend fun updatePlaybackProgress(songId: String, positionMs: Long)
    suspend fun addSearch(query: String)
    suspend fun removeSearch(query: String)
    suspend fun clearSearches()

    suspend fun homeFeed(forceRefresh: Boolean = false): HomeFeed
    /** Returns a real YouTube Music mood-filtered Home feed (Energize, Relax, Workout, Focus, etc.). */
    suspend fun homeFeedForMood(mood: String, forceRefresh: Boolean = false): HomeFeed = homeFeed(forceRefresh)
    suspend fun search(query: String): MetadataSearchResult
    /** Search scoped to a specific YouTube Music tab: SONGS, ALBUMS, PLAYLISTS, ARTISTS, VIDEOS. */
    suspend fun searchByFilter(query: String, filterName: String): MetadataSearchResult = search(query)
    /** Loads the next page of official songs for infinite scroll in Search. */
    suspend fun searchSongsPage(token: String): RadioQueuePage
    suspend fun suggestions(query: String): List<String>
    suspend fun collection(type: String, id: String): Collection
    suspend fun artistDetail(id: String): ArtistDetail? = null
    suspend fun radioCandidates(seed: Song): List<Song>
    /** YouTube Music's server-side radio queue (automix) starting from [seed]. */
    suspend fun radioPage(seed: Song): RadioQueuePage
    /** Next page of the radio queue identified by [token]. */
    suspend fun radioContinuation(token: String): RadioQueuePage
    /** Recommended songs for [seed], used to personalise Home quick picks. */
    suspend fun recommendations(seed: Song, limit: Int = 24): List<Song>
    suspend fun lyrics(song: Song): Lyrics

    suspend fun savePlayerState(state: PersistedPlayerState)
    suspend fun loadPlayerState(): PersistedPlayerState?
    suspend fun songsByIds(ids: List<String>): List<Song>

    fun song(id: String): Song?
    fun album(id: String): Album?
    fun artist(id: String): Artist?
    fun playlist(id: String): Playlist?
    fun albumSongs(albumId: String): List<Song>
    fun artistSongs(artistId: String): List<Song>
    fun playlistSongs(playlistId: String): List<Song>
}
