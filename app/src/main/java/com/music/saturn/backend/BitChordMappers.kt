package com.music.saturn.backend

import com.music.bitchord.data.lyrics.LyricLine
import com.music.bitchord.data.model.BrowseItem
import com.music.bitchord.data.model.BrowseType
import com.music.bitchord.data.model.CARD_ART_PX
import com.music.bitchord.data.model.PLAYER_ART_PX
import com.music.bitchord.data.model.ShelfItem
import com.music.bitchord.data.model.Song as BcSong
import com.music.bitchord.data.model.artworkAt
import com.music.bitchord.data.model.durationMillis
import com.music.saturn.R
import com.music.saturn.data.integration.Lyrics
import com.music.saturn.data.integration.SyncedLyricLine
import com.music.saturn.domain.model.Album
import com.music.saturn.domain.model.Artist
import com.music.saturn.domain.model.Playlist
import com.music.saturn.domain.model.Song
import com.music.saturn.domain.model.SongArtist

/**
 * Clean mappers between BitChord's domain models and Saturn's untouched frontend models.
 */
object BitChordMappers {
    val FALLBACK_ART: Int = R.drawable.art_cosmos

    fun songId(videoId: String): String = "yt:$videoId"

    fun highResArt(url: String?, px: Int = PLAYER_ART_PX): String? =
        url?.takeIf { it.isNotBlank() }?.artworkAt(px) ?: url?.takeIf { it.isNotBlank() }

    fun toSaturnSong(
        song: BcSong,
        trackNumber: Int = 0,
        albumTitleFallback: String = "Saturn",
        albumIdFallback: String = "ytsingle",
    ): Song? {
        val vid = song.videoId.trim().takeIf { it.isNotBlank() } ?: return null
        val title = song.title.trim().takeIf { it.isNotBlank() } ?: return null
        val artistName = song.artist.trim().ifBlank { "Unknown artist" }
        val artistId = song.artistId?.takeIf { it.isNotBlank() }
            ?: song.artists.firstOrNull()?.browseId?.takeIf { it.isNotBlank() }
            ?: "ytart:${artistName.lowercase()}"
        val albumId = song.albumId?.takeIf { it.isNotBlank() } ?: albumIdFallback
        val albumTitle = song.albumName?.takeIf { it.isNotBlank() } ?: albumTitleFallback
        val durationSec = ((song.durationMillis() + 500L) / 1000L).toInt().coerceAtLeast(0)
        val mappedArtists = song.artists.mapNotNull { ref ->
            val n = ref.name.trim().takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val rawId = ref.browseId?.trim()?.takeIf { it.isNotBlank() }
            val aid = when {
                rawId == null -> "ytart:${n.lowercase()}"
                rawId.startsWith("yt") -> rawId
                else -> "ytch:$rawId"
            }
            SongArtist(name = n, id = aid)
        }
        return Song(
            id = songId(vid),
            title = title,
            artistId = if (artistId.startsWith("yt")) artistId else "ytch:$artistId",
            artistName = artistName,
            albumId = if (albumId.startsWith("yt")) albumId else "ytpl:$albumId",
            albumTitle = albumTitle,
            artworkRes = FALLBACK_ART,
            artworkUrl = highResArt(song.thumbnailUrl, CARD_ART_PX)
                ?: "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
            durationSeconds = durationSec,
            trackNumber = song.trackNumber ?: trackNumber,
            year = 0,
            genre = "",
            moods = emptyList(),
            explicit = song.isExplicit == true,
            lyrics = null,
            videoId = vid,
            artists = mappedArtists,
        )
    }

    fun shelfItemToSong(item: ShelfItem): Song? {
        val vid = item.videoId?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val title = item.title.trim().takeIf { it.isNotBlank() } ?: return null
        val artistName = item.subtitle.substringBefore("•").trim().ifBlank { "Unknown artist" }
        return Song(
            id = songId(vid),
            title = title,
            artistId = "ytart:${artistName.lowercase()}",
            artistName = artistName,
            albumId = "ytsingle",
            albumTitle = "Saturn",
            artworkRes = FALLBACK_ART,
            artworkUrl = highResArt(item.thumbnailUrl, CARD_ART_PX)
                ?: "https://i.ytimg.com/vi/$vid/hqdefault.jpg",
            durationSeconds = 0,
            trackNumber = 0,
            year = 0,
            genre = "",
            moods = emptyList(),
            explicit = false,
            lyrics = null,
            videoId = vid,
        )
    }

    fun shelfItemToPlaylist(item: ShelfItem): Playlist? {
        val browseId = item.browseId?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val title = item.title.trim().takeIf { it.isNotBlank() } ?: return null
        val subtitle = item.subtitle.trim().ifBlank { "Saturn playlist" }
        return Playlist(
            id = if (browseId.startsWith("ytpl:")) browseId else "ytpl:$browseId",
            title = title,
            description = subtitle,
            artworkRes = FALLBACK_ART,
            songIds = emptyList(),
            curator = subtitle.substringBefore("•").trim().ifBlank { "Saturn" },
            artworkUrl = highResArt(item.thumbnailUrl, CARD_ART_PX),
        )
    }

    fun shelfItemToAlbum(item: ShelfItem): Album? {
        val browseId = item.browseId?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val title = item.title.trim().takeIf { it.isNotBlank() } ?: return null
        val subtitle = item.subtitle.trim()
        val artistName = subtitle.substringBefore("•").trim().ifBlank { "Various artists" }
        return Album(
            id = if (browseId.startsWith("ytpl:")) browseId else "ytpl:$browseId",
            title = title,
            artistId = "ytart:${artistName.lowercase()}",
            artistName = artistName,
            artworkRes = FALLBACK_ART,
            year = Regex("(19|20)\\d{2}").find(subtitle)?.value?.toIntOrNull() ?: 0,
            genre = "",
            songIds = emptyList(),
            description = subtitle.ifBlank { "Album on Saturn" },
            artworkUrl = highResArt(item.thumbnailUrl, CARD_ART_PX),
        )
    }

    fun shelfItemToArtist(item: ShelfItem): Artist? {
        val browseId = item.browseId?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val name = item.title.trim().takeIf { it.isNotBlank() } ?: return null
        return Artist(
            id = if (browseId.startsWith("ytch:")) browseId else "ytch:$browseId",
            name = name,
            artworkRes = FALLBACK_ART,
            genre = "",
            tagline = item.subtitle.trim().ifBlank { "Artist on Saturn" },
            songIds = emptyList(),
            artworkUrl = highResArt(item.thumbnailUrl, CARD_ART_PX),
        )
    }

    fun browseItemToAlbum(item: BrowseItem): Album? {
        if (item.type != BrowseType.ALBUM) return null
        val browseId = item.browseId.trim().takeIf { it.isNotBlank() } ?: return null
        val artistName = item.subtitle.substringBefore("•").trim().ifBlank { "Various artists" }
        return Album(
            id = if (browseId.startsWith("ytpl:")) browseId else "ytpl:$browseId",
            title = item.title.trim(),
            artistId = "ytart:${artistName.lowercase()}",
            artistName = artistName,
            artworkRes = FALLBACK_ART,
            year = Regex("(19|20)\\d{2}").find(item.subtitle)?.value?.toIntOrNull() ?: 0,
            genre = "",
            songIds = emptyList(),
            description = item.subtitle.ifBlank { "Album on Saturn" },
            artworkUrl = highResArt(item.thumbnailUrl, CARD_ART_PX),
        )
    }

    fun browseItemToArtist(item: BrowseItem): Artist? {
        if (item.type != BrowseType.ARTIST) return null
        val browseId = item.browseId.trim().takeIf { it.isNotBlank() } ?: return null
        return Artist(
            id = if (browseId.startsWith("ytch:")) browseId else "ytch:$browseId",
            name = item.title.trim(),
            artworkRes = FALLBACK_ART,
            genre = "",
            tagline = item.subtitle.ifBlank { "Artist on Saturn" },
            songIds = emptyList(),
            artworkUrl = highResArt(item.thumbnailUrl, CARD_ART_PX),
        )
    }

    fun browseItemToPlaylist(item: BrowseItem): Playlist? {
        if (item.type != BrowseType.PLAYLIST) return null
        val browseId = item.browseId.trim().takeIf { it.isNotBlank() } ?: return null
        return Playlist(
            id = if (browseId.startsWith("ytpl:")) browseId else "ytpl:$browseId",
            title = item.title.trim(),
            description = item.subtitle.ifBlank { "Playlist on Saturn" },
            artworkRes = FALLBACK_ART,
            songIds = emptyList(),
            curator = item.subtitle.substringBefore("•").trim().ifBlank { "Saturn" },
            artworkUrl = highResArt(item.thumbnailUrl, CARD_ART_PX),
        )
    }

    fun toSaturnLyrics(lines: List<LyricLine>, sourceName: String): Lyrics {
        val synced = lines
            .filter { it.text.isNotBlank() && it.timeMs >= 0L }
            .map { SyncedLyricLine(timeMs = it.timeMs, text = it.text.trim()) }
        val plain = lines.mapNotNull { it.text.trim().takeIf { t -> t.isNotEmpty() } }
            .joinToString("\n")
            .takeIf { it.isNotBlank() }
        val hasTiming = lines.any { it.timeMs > 0L || it.words.isNotEmpty() }
        return Lyrics(
            plain = plain,
            synced = if (synced.any { it.timeMs > 0L }) synced else emptyList(),
            source = sourceName,
            richLines = if (hasTiming) lines else emptyList(),
        )
    }

    fun toCachedEntity(song: Song): CachedSongEntity = CachedSongEntity(
        id = song.id,
        videoId = song.videoId,
        title = song.title,
        artistId = song.artistId,
        artistName = song.artistName,
        albumId = song.albumId,
        albumTitle = song.albumTitle,
        artworkRes = song.artworkRes,
        artworkUrl = song.artworkUrl,
        durationSeconds = song.durationSeconds,
        trackNumber = song.trackNumber,
        year = song.year,
        genre = song.genre,
        moods = song.moods.joinToString(CachedSongEntity.MOOD_SEPARATOR),
        explicit = song.explicit,
        lyrics = song.lyrics,
    )

    fun fromCachedEntity(entity: CachedSongEntity): Song = Song(
        id = entity.id,
        title = entity.title,
        artistId = entity.artistId,
        artistName = entity.artistName,
        albumId = entity.albumId,
        albumTitle = entity.albumTitle,
        artworkRes = entity.artworkRes.takeIf { it != 0 } ?: FALLBACK_ART,
        artworkUrl = entity.artworkUrl,
        durationSeconds = entity.durationSeconds,
        trackNumber = entity.trackNumber,
        year = entity.year,
        genre = entity.genre,
        moods = if (entity.moods.isBlank()) emptyList() else entity.moods.split(CachedSongEntity.MOOD_SEPARATOR),
        explicit = entity.explicit,
        lyrics = entity.lyrics,
        videoId = entity.videoId,
    )
}
