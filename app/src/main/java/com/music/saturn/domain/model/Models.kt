package com.music.saturn.domain.model

/**
 * Core music metadata. Artwork can be a bundled drawable ([artworkRes]) for the Phase 1 sample
 * catalog or a remote URL ([artworkUrl]) once YTMusicAPI metadata is wired in Phase 2.
 */
data class SongArtist(
    val name: String,
    val id: String,
)

data class Song(
    val id: String,
    val title: String,
    val artistId: String,
    val artistName: String,
    val albumId: String,
    val albumTitle: String,
    val artworkRes: Int,
    val artworkUrl: String? = null,
    val durationSeconds: Int,
    val trackNumber: Int,
    val year: Int,
    val genre: String,
    val moods: List<String> = emptyList(),
    val explicit: Boolean = false,
    val lyrics: String? = null,
    /** YouTube video id for live tracks; null for local/sample tracks. */
    val videoId: String? = null,
    /** Android MediaStore content:// URI for audio files stored locally on the device. */
    val localUri: String? = null,
    /** Individual credited artists (for 2–3+ clickable artist links in the player). */
    val artists: List<SongArtist> = emptyList(),
) {
    val isLocal: Boolean get() = !localUri.isNullOrBlank()
}

data class Album(
    val id: String,
    val title: String,
    val artistId: String,
    val artistName: String,
    val artworkRes: Int,
    val year: Int,
    val genre: String,
    val songIds: List<String>,
    val description: String,
    val artworkUrl: String? = null,
    val trackCount: Int = 0,
)

data class Artist(
    val id: String,
    val name: String,
    val artworkRes: Int,
    val genre: String,
    val tagline: String,
    val songIds: List<String>,
    val artworkUrl: String? = null,
)

data class Playlist(
    val id: String,
    val title: String,
    val description: String,
    val artworkRes: Int,
    val songIds: List<String>,
    val curator: String,
    val artworkUrl: String? = null,
    val trackCount: Int = 0,
)

data class RadioStation(
    val id: String,
    val title: String,
    val tagline: String,
    val artworkRes: Int,
    val listeners: String,
    val songIds: List<String>,
    val artworkUrl: String? = null,
)

data class EditorialMix(
    val id: String,
    val title: String,
    val subtitle: String,
    val artworkRes: Int,
    val songIds: List<String>,
    val artworkUrl: String? = null,
    val trackCount: Int = 0,
)

data class ContinueListeningItem(
    val songId: String,
    val progress: Float,
)

data class SearchCategory(
    val id: String,
    val title: String,
    val query: String,
    val icon: String,
)

data class Collection(
    val id: String,
    val title: String,
    val subtitle: String,
    val description: String,
    val artworkRes: Int,
    val artworkUrl: String? = null,
    val songs: List<Song>,
)

data class ArtistDetail(
    val id: String,
    val name: String,
    val bannerUrl: String? = null,
    val description: String? = null,
    val monthlyListeners: String? = null,
    val subscriberCount: String? = null,
    val topSongs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val singles: List<Album> = emptyList(),
    val relatedArtists: List<Artist> = emptyList(),
)

data class SongComment(
    val id: String,
    val author: String,
    val avatarUrl: String? = null,
    val text: String,
    val likes: String = "",
    val timeAgo: String = "",
)
