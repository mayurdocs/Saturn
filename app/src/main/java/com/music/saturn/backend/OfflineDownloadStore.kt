package com.music.saturn.backend

import android.content.Context
import android.os.StatFs
import android.util.Log
import com.music.bitchord.data.Http
import com.music.bitchord.data.innertube.StreamResolver
import com.music.saturn.domain.model.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap

@Serializable
data class OfflineDownloadEntry(
    val id: String,
    val videoId: String?,
    val title: String,
    val artistId: String,
    val artistName: String,
    val albumId: String,
    val albumTitle: String,
    val artworkUrl: String?,
    val durationSeconds: Int,
    val year: Int = 0,
    val genre: String = "",
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val downloadedAtMs: Long,
    val bitrateKbps: Int = 0,
) {
    fun toSong(localFile: File): Song = Song(
        id = id,
        title = title,
        artistId = artistId,
        artistName = artistName,
        albumId = albumId,
        albumTitle = albumTitle,
        artworkRes = SaturnMappers.FALLBACK_ART,
        durationSeconds = durationSeconds,
        trackNumber = 0,
        year = year,
        genre = genre,
        videoId = videoId,
        artworkUrl = artworkUrl,
        localUri = localFile.toURI().toString(),
    )
}

/**
 * Persistent Offline Downloads manager with smart storage budgeting.
 *
 * - Stored under `filesDir/offline_downloads/` (isolated from the streaming LRU cache so
 *   `"Clear Cache"` never wipes downloaded songs!).
 * - Downloads use `2 MB` ranged OkHttp requests over `Http.transportClient` to avoid
 *   googlevideo throttling and DNS/IPv4 mismatch errors.
 * - Automatically enforces a configurable storage ceiling and preserves at least
 *   250 MB free disk space on the device.
 */
class OfflineDownloadStore(context: Context) {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val mutex = Mutex()
    private val json = Json { ignoreUnknownKeys = true }

    private val downloadsDir = File(appContext.filesDir, "offline_downloads").apply { mkdirs() }
    private val indexFile = File(appContext.filesDir, "offline_downloads_index.json")
    private val prefs = appContext.getSharedPreferences("saturn_offline_prefs", Context.MODE_PRIVATE)

    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val _entries = MutableStateFlow<List<OfflineDownloadEntry>>(emptyList())
    val entries: StateFlow<List<OfflineDownloadEntry>> = _entries.asStateFlow()

    private val _songs = MutableStateFlow<List<Song>>(emptyList())
    val songs: StateFlow<List<Song>> = _songs.asStateFlow()

    private val _downloadedIds = MutableStateFlow<Set<String>>(emptySet())
    val downloadedIds: StateFlow<Set<String>> = _downloadedIds.asStateFlow()

    private val _progressById = MutableStateFlow<Map<String, Float>>(emptyMap())
    val progressById: StateFlow<Map<String, Float>> = _progressById.asStateFlow()

    private val _totalBytes = MutableStateFlow(0L)
    val totalBytes: StateFlow<Long> = _totalBytes.asStateFlow()

    private val _maxStorageBytes = MutableStateFlow(
        prefs.getLong(KEY_MAX_BYTES, DEFAULT_MAX_BYTES),
    )
    val maxStorageBytes: StateFlow<Long> = _maxStorageBytes.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    init {
        scope.launch { loadIndex() }
    }

    fun isDownloaded(songId: String): Boolean = songId in _downloadedIds.value

    fun localUriFor(songId: String): String? {
        val entry = _entries.value.firstOrNull { it.id == songId } ?: return null
        val file = File(downloadsDir, entry.fileName)
        return if (file.exists() && file.length() > 4_096L) file.toURI().toString() else null
    }

    fun entryFor(songId: String): OfflineDownloadEntry? =
        _entries.value.firstOrNull { it.id == songId }

    fun setMaxStorageBytes(limitBytes: Long) {
        val safe = limitBytes.coerceAtLeast(MIN_STORAGE_BYTES)
        prefs.edit().putLong(KEY_MAX_BYTES, safe).apply()
        _maxStorageBytes.value = safe
    }

    fun clearError() {
        _lastError.value = null
    }

    fun availableDeviceBytes(): Long = runCatching {
        StatFs(downloadsDir.absolutePath).availableBytes
    }.getOrDefault(Long.MAX_VALUE)

    /** Starts downloading [song] for offline playback (deduplicated per song ID). */
    fun download(song: Song, onResult: ((Result<OfflineDownloadEntry>) -> Unit)? = null) {
        if (song.isLocal) {
            onResult?.invoke(Result.failure(IllegalArgumentException("Already stored on your device.")))
            return
        }
        val videoId = song.videoId?.takeIf { it.isNotBlank() }
        if (videoId == null) {
            val err = IllegalStateException("Track isn't downloadable.")
            _lastError.value = err.message
            onResult?.invoke(Result.failure(err))
            return
        }
        if (isDownloaded(song.id) || activeJobs.containsKey(song.id)) return

        val job = scope.launch {
            _lastError.value = null
            _progressById.update { it + (song.id to 0.02f) }
            val result = runCatching {
                val avail = availableDeviceBytes()
                if (avail < FREE_SAFETY_BYTES) {
                    throw IllegalStateException("Low phone storage — free up space before downloading.")
                }
                val limit = _maxStorageBytes.value
                if (_totalBytes.value >= limit && limit < UNLIMITED_BYTES) {
                    throw IllegalStateException("Offline storage limit reached. Increase limit or delete old downloads.")
                }

                // Prefer native AAC/M4A for universal compatibility & clean playback; fallback to best stream.
                val stream = StreamResolver.resolveM4aForClip(videoId)
                val url = stream?.url ?: StreamResolver.resolve(videoId)
                val mime = stream?.mimeType ?: "audio/mp4"
                val ext = if ("webm" in mime || "opus" in mime) "webm" else "m4a"
                val kbps = stream?.kbps ?: 0
                val headers = StreamResolver.mediaHeadersFor(url)

                val safeName = song.id.replace(Regex("""[^a-zA-Z0-9_-]"""), "_").take(48)
                val finalName = "$safeName.$ext"
                val partFile = File(downloadsDir, "$finalName.part")
                val destFile = File(downloadsDir, finalName)
                if (partFile.exists()) partFile.delete()

                var totalLen = -1L
                var downloaded = 0L
                FileOutputStream(partFile).use { out ->
                    while (true) {
                        val end = downloaded + CHUNK_BYTES - 1L
                        val req = Request.Builder()
                            .url(url)
                            .header("Range", "bytes=$downloaded-$end")
                            .apply { headers.forEach { (k, v) -> header(k, v) } }
                            .build()
                        var got = 0
                        var done = false
                        Http.transportClient.newCall(req).execute().use { resp ->
                            if (!resp.isSuccessful && resp.code != 206) {
                                throw IllegalStateException("Download failed (HTTP ${resp.code})")
                            }
                            if (totalLen < 0L) {
                                val cr = resp.header("Content-Range")
                                totalLen = cr?.substringAfter('/')?.toLongOrNull()
                                    ?: resp.body.contentLength().takeIf { it > 0L } ?: -1L
                            }
                            if (totalLen > 0L && totalLen > MAX_SINGLE_FILE_BYTES) {
                                throw IllegalStateException("File exceeds safe offline download size.")
                            }
                            val input = resp.body.byteStream()
                            val buf = ByteArray(16 * 1024)
                            while (true) {
                                val n = input.read(buf)
                                if (n <= 0) break
                                out.write(buf, 0, n)
                                got += n
                            }
                            downloaded += got
                            if (totalLen > 0L) {
                                _progressById.update {
                                    it + (song.id to (downloaded.toFloat() / totalLen.toFloat()).coerceIn(0.02f, 0.99f))
                                }
                                if (downloaded >= totalLen) done = true
                            } else if (got < CHUNK_BYTES / 2L) {
                                done = true
                            }
                        }
                        if (done || got == 0) break
                    }
                }
                if (!partFile.exists() || partFile.length() < 8_192L) {
                    partFile.delete()
                    throw IllegalStateException("Downloaded audio was incomplete.")
                }
                if (destFile.exists()) destFile.delete()
                if (!partFile.renameTo(destFile)) {
                    partFile.copyTo(destFile, overwrite = true)
                    partFile.delete()
                }

                val entry = OfflineDownloadEntry(
                    id = song.id,
                    videoId = videoId,
                    title = song.title,
                    artistId = song.artistId,
                    artistName = song.artistName,
                    albumId = song.albumId,
                    albumTitle = song.albumTitle,
                    artworkUrl = song.artworkUrl,
                    durationSeconds = song.durationSeconds,
                    year = song.year,
                    genre = song.genre,
                    fileName = finalName,
                    mimeType = mime,
                    sizeBytes = destFile.length(),
                    downloadedAtMs = System.currentTimeMillis(),
                    bitrateKbps = kbps,
                )
                mutex.withLock {
                    val updated = listOf(entry) + _entries.value.filterNot { it.id == entry.id }
                    publishLocked(updated)
                    saveIndexLocked(updated)
                }
                entry
            }

            activeJobs.remove(song.id)
            _progressById.update { it - song.id }

            result.onFailure { err ->
                if (err !is CancellationException) {
                    Log.w(TAG, "Offline download failed for ${song.id}: ${err.message}")
                    _lastError.value = err.message ?: "Download failed."
                }
            }
            onResult?.invoke(result)
        }
        activeJobs[song.id] = job
    }

    fun cancel(songId: String) {
        activeJobs.remove(songId)?.cancel()
        _progressById.update { it - songId }
    }

    fun remove(songId: String) {
        cancel(songId)
        scope.launch {
            mutex.withLock {
                val removed = _entries.value.firstOrNull { it.id == songId }
                if (removed != null) {
                    runCatching { File(downloadsDir, removed.fileName).delete() }
                }
                val updated = _entries.value.filterNot { it.id == songId }
                publishLocked(updated)
                saveIndexLocked(updated)
            }
        }
    }

    fun clearAll() {
        activeJobs.values.forEach { it.cancel() }
        activeJobs.clear()
        _progressById.value = emptyMap()
        scope.launch {
            mutex.withLock {
                runCatching {
                    downloadsDir.listFiles()?.forEach { it.delete() }
                }
                publishLocked(emptyList())
                saveIndexLocked(emptyList())
            }
        }
    }

    private suspend fun loadIndex() {
        mutex.withLock {
            val loaded = if (indexFile.exists()) {
                runCatching {
                    json.decodeFromString<List<OfflineDownloadEntry>>(indexFile.readText())
                }.getOrDefault(emptyList())
            } else {
                emptyList()
            }
            // Drop stale index rows whose underlying file was removed externally.
            val valid = loaded.filter { entry ->
                val f = File(downloadsDir, entry.fileName)
                f.exists() && f.length() > 4_096L
            }
            // Clean stray `.part` files from interrupted downloads.
            runCatching {
                downloadsDir.listFiles()?.forEach { f ->
                    if (f.name.endsWith(".part")) f.delete()
                }
            }
            publishLocked(valid)
            if (valid.size != loaded.size) {
                saveIndexLocked(valid)
            }
        }
    }

    private fun publishLocked(list: List<OfflineDownloadEntry>) {
        val sorted = list.sortedByDescending { it.downloadedAtMs }
        _entries.value = sorted
        _downloadedIds.value = sorted.map { it.id }.toSet()
        _totalBytes.value = sorted.sumOf { it.sizeBytes }
        _songs.value = sorted.map { entry -> entry.toSong(File(downloadsDir, entry.fileName)) }
    }

    private fun saveIndexLocked(list: List<OfflineDownloadEntry>) {
        runCatching {
            val tmp = File(appContext.filesDir, "offline_downloads_index.tmp")
            tmp.writeText(json.encodeToString(list))
            tmp.renameTo(indexFile)
        }
    }

    companion object {
        private const val TAG = "OfflineDownloadStore"
        private const val KEY_MAX_BYTES = "max_storage_bytes"
        private const val CHUNK_BYTES = 2L * 1024L * 1024L
        private const val FREE_SAFETY_BYTES = 250L * 1024L * 1024L
        private const val MAX_SINGLE_FILE_BYTES = 60L * 1024L * 1024L
        const val MIN_STORAGE_BYTES = 250L * 1024L * 1024L
        const val DEFAULT_MAX_BYTES = 1_024L * 1024L * 1024L // 1 GB
        const val UNLIMITED_BYTES = Long.MAX_VALUE

        val STORAGE_PRESETS: List<Pair<String, Long>> = listOf(
            "500 MB" to 500L * 1024L * 1024L,
            "1 GB" to 1_024L * 1024L * 1024L,
            "2 GB" to 2_048L * 1024L * 1024L,
            "5 GB" to 5_120L * 1024L * 1024L,
        )

        fun formatBytes(bytes: Long): String = when {
            bytes >= 1_073_741_824L -> String.format(java.util.Locale.US, "%.1f GB", bytes / 1_073_741_824.0)
            bytes >= 1_048_576L -> String.format(java.util.Locale.US, "%.1f MB", bytes / 1_048_576.0)
            bytes >= 1_024L -> "${bytes / 1_024L} KB"
            else -> "$bytes B"
        }
    }
}
