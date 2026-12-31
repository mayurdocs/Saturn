package com.music.bitchord.data.lyrics

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrl

/**
 * Reliable, keyless plain-text fallback backed by `api.lyrics.ovh`.
 * Started strictly lazily by [SmartLyricsSelector] only when all synced providers miss.
 */
object LyricsOvh {

    private const val BASE = "https://api.lyrics.ovh/v1"

    suspend fun lyrics(title: String, artist: String): List<LyricLine>? = withContext(Dispatchers.IO) {
        val cleanArtist = artist.trim()
        val cleanTitle = title.trim()
        if (cleanArtist.isEmpty() || cleanTitle.isEmpty()) return@withContext null

        val url = BASE.toHttpUrl().newBuilder()
            .addPathSegment(cleanArtist)
            .addPathSegment(cleanTitle)
            .build()

        val body = lyricsGet(url.toString()) ?: return@withContext null
        val resp = runCatching { lyricsJson.decodeFromString<Response>(body) }.getOrNull()
            ?: return@withContext null
        val text = resp.lyrics?.trim()?.takeIf { it.isNotEmpty() } ?: return@withContext null

        text.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() && !it.startsWith("Paroles de la chanson", ignoreCase = true) }
            .map { LyricLine(timeMs = 0L, text = it) }
            .toList()
            .takeIf { it.size >= 3 }
    }

    @Serializable
    private data class Response(val lyrics: String? = null)
}
