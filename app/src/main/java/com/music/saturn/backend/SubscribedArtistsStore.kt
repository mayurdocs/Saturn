package com.music.saturn.backend

import android.content.Context
import com.music.saturn.domain.model.Artist
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class SubscribedArtist(
    val id: String,
    val name: String,
    val artworkUrl: String? = null,
    val subtitle: String = "Artist",
    val subscribedAt: Long = System.currentTimeMillis(),
)

/**
 * Persists subscribed artists cleanly in filesDir without changing Room's v1 schema.
 * Subscribed artists show up in Library -> Artists immediately.
 */
class SubscribedArtistsStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, "saturn_subscribed_artists.json")
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }
    private val lock = Any()

    /** Optional hook syncing artist subscribe/unsubscribe actions to the signed-in YT Music account. */
    @Volatile
    var onRemoteSubscribeChange: (suspend (channelId: String, subscribed: Boolean) -> Unit)? = null

    private val _artists = MutableStateFlow<List<SubscribedArtist>>(loadFromDisk())
    val artists: StateFlow<List<SubscribedArtist>> = _artists.asStateFlow()

    private fun loadFromDisk(): List<SubscribedArtist> = synchronized(lock) {
        if (!file.exists()) return emptyList()
        runCatching { json.decodeFromString<List<SubscribedArtist>>(file.readText()) }
            .getOrDefault(emptyList())
    }

    private fun persist(list: List<SubscribedArtist>) {
        synchronized(lock) {
            runCatching { file.writeText(json.encodeToString(list)) }
        }
    }

    suspend fun toggle(artist: Artist): Boolean = withContext(Dispatchers.IO) {
        val current = _artists.value
        val exists = current.any { it.id == artist.id || it.name.equals(artist.name, ignoreCase = true) }
        val next = if (exists) {
            current.filterNot { it.id == artist.id || it.name.equals(artist.name, ignoreCase = true) }
        } else {
            listOf(
                SubscribedArtist(
                    id = artist.id,
                    name = artist.name,
                    artworkUrl = artist.artworkUrl,
                    subtitle = artist.genre.ifBlank { "Subscribed artist" },
                )
            ) + current
        }
        _artists.value = next
        persist(next)
        val nowSubscribed = !exists
        if (artist.id.startsWith("UC")) {
            runCatching { onRemoteSubscribeChange?.invoke(artist.id, nowSubscribed) }
        }
        nowSubscribed
    }

    fun isSubscribed(id: String, name: String? = null): Boolean =
        _artists.value.any { it.id == id || (name != null && it.name.equals(name, ignoreCase = true)) }
}
