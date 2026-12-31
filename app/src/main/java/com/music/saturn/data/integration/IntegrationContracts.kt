package com.music.saturn.data.integration

import com.music.saturn.domain.model.Album
import com.music.saturn.domain.model.Artist
import com.music.saturn.domain.model.Playlist
import com.music.saturn.domain.model.Song
import com.music.saturn.settings.AudioQuality

/** YT Music metadata returned by a multi-filter search. */
data class MetadataSearchResult(
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val videos: List<Song> = emptyList(),
    val songsContinuation: String? = null,
)

enum class RecommendationSource {
    /** SATURN's own on-device recommendation brain (Guest mode). */
    SATURN_GUEST,
    /** Live personalized recommendations directly from the connected YouTube Music account. */
    YOUTUBE_MUSIC,
    /** Cached YouTube Music recommendations shown when account refresh is temporarily unavailable. */
    YOUTUBE_MUSIC_CACHED,
}

data class HomeFeed(
    val heroSongs: List<Song> = emptyList(),
    val quickPicks: List<Song> = emptyList(),
    val listenAgain: List<Song> = emptyList(),
    val coversAndRemixes: List<Song> = emptyList(),
    val trendingSongs: List<Song> = emptyList(),
    val albumsForYou: List<Album> = emptyList(),
    val musicVideos: List<Song> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val source: RecommendationSource = RecommendationSource.SATURN_GUEST,
    val notice: String? = null,
)

/** One extracted audio stream candidate before quality selection. */
data class AudioCandidate(
    val url: String,
    val itag: Int,
    val format: String,
    val codec: String,
    val bitrateBps: Int,
    val mimeType: String,
    val container: String,
)

data class ResolvedStream(
    val url: String,
    val mimeType: String,
    val codec: String,
    val container: String,
    val bitrateKbps: Int,
    val itag: Int,
)

interface StreamResolver {
    suspend fun resolve(song: Song, quality: AudioQuality): ResolvedStream?
    fun invalidate(videoId: String)
    fun isMetered(): Boolean
}

interface LyricsProvider {
    suspend fun lyrics(song: Song): Lyrics?
}

data class Lyrics(
    val plain: String?,
    val synced: List<SyncedLyricLine> = emptyList(),
    val source: String = "LRCLIB",
    val richLines: List<com.music.bitchord.data.lyrics.LyricLine> = emptyList(),
)

data class SyncedLyricLine(
    val timeMs: Long,
    val text: String,
)

/** Thrown by providers with a message that is already safe to show to the user. */
class MusicException(message: String, cause: Throwable? = null) : Exception(message, cause)
