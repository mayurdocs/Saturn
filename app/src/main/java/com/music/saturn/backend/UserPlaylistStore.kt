package com.music.saturn.backend

import android.content.Context
import com.music.saturn.domain.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
data class UserPlaylist(
    val id: String,
    val title: String,
    val description: String = "",
    val songIds: List<String> = emptyList(),
    val artworkUrl: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val remoteId: String? = null,
    val remoteSetVideoIds: Map<String, String> = emptyMap(),
)

/**
 * JSON-backed playlist store (in filesDir) so user-created playlists persist cleanly
 * across restarts without modifying or wiping Room's existing schema.
 * Optionally mirrors actions to the signed-in YouTube Music account via hooks.
 */
class UserPlaylistStore(context: Context) {
    private val file = File(context.applicationContext.filesDir, "saturn_user_playlists.json")
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }
    private val lock = Any()

    @Volatile var onRemoteCreate: (suspend (title: String, description: String, videoIds: List<String>) -> String?)? = null
    @Volatile var onRemoteRename: (suspend (remoteId: String, title: String) -> Unit)? = null
    @Volatile var onRemoteDelete: (suspend (remoteId: String) -> Unit)? = null
    @Volatile var onRemoteAddSong: (suspend (remoteId: String, videoId: String) -> String?)? = null
    @Volatile var onRemoteRemoveSong: (suspend (remoteId: String, videoId: String, setVideoId: String) -> Unit)? = null

    private val _playlists = MutableStateFlow<List<UserPlaylist>>(loadFromDisk())
    val playlists: StateFlow<List<UserPlaylist>> = _playlists.asStateFlow()

    private fun loadFromDisk(): List<UserPlaylist> = synchronized(lock) {
        if (!file.exists()) return emptyList()
        runCatching {
            json.decodeFromString<List<UserPlaylist>>(file.readText())
        }.getOrDefault(emptyList())
    }

    private fun persist(list: List<UserPlaylist>) {
        synchronized(lock) {
            runCatching { file.writeText(json.encodeToString(list)) }
        }
    }

    suspend fun createPlaylist(
        title: String,
        initialSong: Song? = null,
        description: String = "",
    ): UserPlaylist = withContext(Dispatchers.IO) {
        val clean = title.trim().ifBlank { "New Playlist" }
        val created = UserPlaylist(
            id = "uplay:${UUID.randomUUID()}",
            title = clean,
            description = description.trim(),
            songIds = if (initialSong != null) listOf(initialSong.id) else emptyList(),
            artworkUrl = initialSong?.artworkUrl,
            createdAt = System.currentTimeMillis(),
        )
        val next = listOf(created) + _playlists.value
        _playlists.value = next
        persist(next)
        val initialVid = initialSong?.videoId?.takeIf { it.isNotBlank() }
        val remoteId = runCatching {
            onRemoteCreate?.invoke(clean, description.trim(), listOfNotNull(initialVid))
        }.getOrNull()?.takeIf { it.isNotBlank() }
        if (remoteId != null) {
            val linked = _playlists.value.map { if (it.id == created.id) it.copy(remoteId = remoteId) else it }
            _playlists.value = linked
            persist(linked)
            return@withContext created.copy(remoteId = remoteId)
        }
        created
    }

    suspend fun renamePlaylist(playlistId: String, newTitle: String, newDescription: String? = null) =
        withContext(Dispatchers.IO) {
            val clean = newTitle.trim().ifBlank { return@withContext }
            var remoteId: String? = null
            val next = _playlists.value.map { playlist ->
                if (playlist.id != playlistId) playlist
                else {
                    remoteId = playlist.remoteId
                    playlist.copy(
                        title = clean,
                        description = newDescription?.trim() ?: playlist.description,
                    )
                }
            }
            _playlists.value = next
            persist(next)
            remoteId?.let { rid -> runCatching { onRemoteRename?.invoke(rid, clean) } }
        }

    suspend fun addSong(playlistId: String, song: Song): Boolean = withContext(Dispatchers.IO) {
        var added = false
        var remoteId: String? = null
        val next = _playlists.value.map { playlist ->
            if (playlist.id != playlistId || song.id in playlist.songIds) playlist
            else {
                added = true
                remoteId = playlist.remoteId
                playlist.copy(
                    songIds = playlist.songIds + song.id,
                    artworkUrl = playlist.artworkUrl ?: song.artworkUrl,
                )
            }
        }
        if (added) {
            _playlists.value = next
            persist(next)
            val vid = song.videoId?.takeIf { it.isNotBlank() }
            val rid = remoteId
            if (rid != null && vid != null) {
                val setId = runCatching { onRemoteAddSong?.invoke(rid, vid) }.getOrNull()
                if (!setId.isNullOrBlank()) {
                    val synced = _playlists.value.map {
                        if (it.id == playlistId) it.copy(remoteSetVideoIds = it.remoteSetVideoIds + (vid to setId))
                        else it
                    }
                    _playlists.value = synced
                    persist(synced)
                }
            }
        }
        added
    }

    suspend fun removeSong(playlistId: String, songId: String) = withContext(Dispatchers.IO) {
        var remoteId: String? = null
        var setId: String? = null
        val vid = songId.removePrefix("yt:").takeIf { songId.startsWith("yt:") }
        val next = _playlists.value.map { playlist ->
            if (playlist.id != playlistId) playlist
            else {
                remoteId = playlist.remoteId
                setId = vid?.let { playlist.remoteSetVideoIds[it] }
                playlist.copy(
                    songIds = playlist.songIds.filterNot { it == songId },
                    remoteSetVideoIds = if (vid != null) playlist.remoteSetVideoIds - vid else playlist.remoteSetVideoIds,
                )
            }
        }
        _playlists.value = next
        persist(next)
        val rid = remoteId
        val sid = setId
        if (rid != null && vid != null && sid != null) {
            runCatching { onRemoteRemoveSong?.invoke(rid, vid, sid) }
        }
    }

    suspend fun reorderSongs(playlistId: String, fromIndex: Int, toIndex: Int) = withContext(Dispatchers.IO) {
        val next = _playlists.value.map { playlist ->
            if (playlist.id != playlistId) return@map playlist
            if (fromIndex !in playlist.songIds.indices || toIndex !in playlist.songIds.indices || fromIndex == toIndex) {
                return@map playlist
            }
            val mutable = playlist.songIds.toMutableList()
            mutable.add(toIndex, mutable.removeAt(fromIndex))
            playlist.copy(songIds = mutable)
        }
        _playlists.value = next
        persist(next)
    }

    /** Adds [song] if absent, or removes it if already present. Returns `true` if added. */
    suspend fun toggleSong(playlistId: String, song: Song): Boolean =
        withContext(Dispatchers.IO) {
            var added = false
            val next = _playlists.value.map { playlist ->
                if (playlist.id != playlistId) {
                    playlist
                } else if (song.id in playlist.songIds) {
                    added = false
                    playlist.copy(songIds = playlist.songIds.filterNot { it == song.id })
                } else {
                    added = true
                    playlist.copy(
                        songIds = playlist.songIds + song.id,
                        artworkUrl = playlist.artworkUrl ?: song.artworkUrl,
                    )
                }
            }
            _playlists.value = next
            persist(next)
            added
        }

    suspend fun deletePlaylist(playlistId: String) = withContext(Dispatchers.IO) {
        val remoteId = _playlists.value.firstOrNull { it.id == playlistId }?.remoteId
        val next = _playlists.value.filterNot { it.id == playlistId }
        _playlists.value = next
        persist(next)
        if (!remoteId.isNullOrBlank()) {
            runCatching { onRemoteDelete?.invoke(remoteId) }
        }
    }

    fun get(playlistId: String): UserPlaylist? = _playlists.value.firstOrNull { it.id == playlistId }
}
