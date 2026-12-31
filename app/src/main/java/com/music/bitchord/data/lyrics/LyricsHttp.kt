package com.music.bitchord.data.lyrics

import com.music.bitchord.data.Http
import kotlinx.serialization.json.Json
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Shared plumbing for the lyric providers.
 *
 * They are all raced against each other by [LyricsRepository], so a provider
 * that hangs holds up the whole lookup. [LYRICS_TIMEOUT_SECONDS] is deliberately
 * far shorter than [Http]'s stream-oriented timeouts: a lyric that arrives
 * after the second chorus is of no use to anyone, and the fallbacks behind it
 * are the better answer.
 */
private const val LYRICS_TIMEOUT_MS = 4_500L

internal const val LYRICS_AGENT = "Saturn/1.0.4 (https://github.com/mayurdocs/Saturn)"

val lyricsJson = Json { ignoreUnknownKeys = true; isLenient = true }

private val client by lazy {
    // Derived from the shared transport client (no ambient WebDAV auth headers),
    // keeping connection pool and DNS common while tightening deadlines so dead hosts fail fast.
    Http.transportClient.newBuilder()
        .callTimeout(LYRICS_TIMEOUT_MS, TimeUnit.MILLISECONDS)
        .connectTimeout(2_500L, TimeUnit.MILLISECONDS)
        .readTimeout(3_500L, TimeUnit.MILLISECONDS)
        .build()
}

/** Body of a successful GET, or null for any failure at all. */
internal fun lyricsGet(url: String): String? = runCatching {
    val request = Request.Builder().url(url)
        .header("User-Agent", LYRICS_AGENT)
        .header("Accept", "application/json, text/plain, */*")
        .build()
    client.newCall(request).execute().use { response ->
        if (response.isSuccessful) response.body.string() else null
    }
}.getOrNull()
