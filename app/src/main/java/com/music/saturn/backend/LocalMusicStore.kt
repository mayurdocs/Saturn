package com.music.saturn.backend

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import com.music.saturn.R
import com.music.saturn.domain.model.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Scans device-stored audio files via Android [MediaStore] off the main thread.
 * Automatically rescans on app open and resume whenever audio storage permission is granted.
 */
class LocalMusicStore(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _hasPermission = MutableStateFlow(hasAudioPermission(appContext))
    val hasPermission: StateFlow<Boolean> = _hasPermission.asStateFlow()

    @Volatile
    private var lastScanAtMs: Long = 0L

    fun hasPermissionNow(): Boolean {
        val granted = hasAudioPermission(appContext)
        _hasPermission.value = granted
        return granted
    }

    /** Called on cold start and resume; scans silently when permitted and past cooldown. */
    fun scanIfPermitted(force: Boolean = false) {
        if (!hasPermissionNow()) {
            if (_songs.value.isNotEmpty()) _songs.value = emptyList()
            return
        }
        val now = System.currentTimeMillis()
        if (!force && lastScanAtMs > 0L && now - lastScanAtMs < AUTO_SCAN_COOLDOWN_MS) return
        if (_isScanning.value) return
        scope.launch { scanInternal() }
    }

    /** Forces a fresh scan immediately (e.g. after permission grant or manual Rescan tap). */
    fun rescanNow() {
        if (!hasPermissionNow()) return
        if (_isScanning.value) return
        scope.launch { scanInternal() }
    }

    private suspend fun scanInternal() = withContext(Dispatchers.IO) {
        _isScanning.value = true
        try {
            val found = queryDeviceAudio(appContext)
            _songs.value = found
            lastScanAtMs = System.currentTimeMillis()
        } catch (_: SecurityException) {
            _hasPermission.value = false
            _songs.value = emptyList()
        } catch (_: Throwable) {
            // Keep existing scanned list on transient MediaStore failures.
        } finally {
            _isScanning.value = false
        }
    }

    private fun queryDeviceAudio(context: Context): List<Song> {
        val collection: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.TRACK,
            MediaStore.Audio.Media.YEAR,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.MIME_TYPE,
        )

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?"
        val selectionArgs = arrayOf(MIN_DURATION_MS.toString())
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        val results = mutableListOf<Song>()
        val albumArtBase = Uri.parse("content://media/external/audio/albumart")

        context.contentResolver.query(
            collection,
            projection,
            selection,
            selectionArgs,
            sortOrder,
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
            val yearCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.YEAR)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val durationMs = cursor.getLong(durationCol).coerceAtLeast(0L)
                val rawTitle = cursor.getString(titleCol)?.trim().orEmpty()
                val rawDisplayName = cursor.getString(nameCol)?.substringBeforeLast('.')?.trim().orEmpty()
                val title = rawTitle.ifBlank { rawDisplayName.ifBlank { "Untitled Track" } }
                val rawArtist = cursor.getString(artistCol)?.trim().orEmpty()
                val artist = if (rawArtist.isBlank() || rawArtist.equals("<unknown>", ignoreCase = true)) {
                    "Unknown Artist"
                } else {
                    rawArtist
                }
                val rawAlbum = cursor.getString(albumCol)?.trim().orEmpty()
                val album = if (rawAlbum.isBlank() || rawAlbum.equals("<unknown>", ignoreCase = true)) {
                    "Local Audio"
                } else {
                    rawAlbum
                }
                val albumId = cursor.getLong(albumIdCol)
                val contentUri = ContentUris.withAppendedId(collection, id).toString()
                val artUri = if (albumId > 0L) {
                    ContentUris.withAppendedId(albumArtBase, albumId).toString()
                } else {
                    null
                }
                val trackRaw = cursor.getInt(trackCol)
                val trackNumber = if (trackRaw >= 1000) trackRaw % 1000 else trackRaw.coerceAtLeast(0)
                val year = cursor.getInt(yearCol).coerceAtLeast(0)

                results += Song(
                    id = "local_$id",
                    title = title,
                    artistId = "",
                    artistName = artist,
                    albumId = if (albumId > 0L) "local_alb_$albumId" else "",
                    albumTitle = album,
                    artworkRes = R.drawable.art_cosmos,
                    artworkUrl = artUri,
                    durationSeconds = (durationMs / 1000L).toInt(),
                    trackNumber = trackNumber,
                    year = year,
                    genre = "Local",
                    videoId = null,
                    localUri = contentUri,
                )
            }
        }
        return results
    }

    companion object {
        private const val MIN_DURATION_MS = 5_000L
        private const val AUTO_SCAN_COOLDOWN_MS = 15_000L

        fun requiredPermission(): String =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                Manifest.permission.READ_MEDIA_AUDIO
            } else {
                Manifest.permission.READ_EXTERNAL_STORAGE
            }

        fun hasAudioPermission(context: Context): Boolean =
            ContextCompat.checkSelfPermission(context, requiredPermission()) ==
                PackageManager.PERMISSION_GRANTED
    }
}
