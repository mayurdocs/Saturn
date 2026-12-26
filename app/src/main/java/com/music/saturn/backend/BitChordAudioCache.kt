package com.music.saturn.backend

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSink
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import com.music.bitchord.data.Http
import com.music.bitchord.data.innertube.StreamResolver
import com.music.bitchord.playback.ChunkedDataSource
import com.music.bitchord.playback.DynamicLruCacheEvictor
import com.music.saturn.BuildConfig
import com.music.saturn.domain.model.Song
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/**
 * High-speed disk audio cache built on [DynamicLruCacheEvictor] + [ChunkedDataSource]
 * (2 MB ranged fetches bypass googlevideo speed pacing while keeping memory low).
 *
 * Shares a single [OkHttpDataSource.Factory] and [CacheDataSource.Factory] across playback
 * and prefetch so HTTP connections and TLS sessions stay warm.
 */
@UnstableApi
class BitChordAudioCache(
    context: Context,
    maxBytes: Long = DEFAULT_MAX_BYTES,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val evictor = DynamicLruCacheEvictor(maxBytes)
    private val cacheDir = File(appContext.noBackupFilesDir, "bitchord_audio_cache").apply {
        if (!exists()) mkdirs()
    }
    private val databaseProvider by lazy { StandaloneDatabaseProvider(appContext) }
    val cache: SimpleCache by lazy { SimpleCache(cacheDir, evictor, databaseProvider) }

    /** Pre-warms SimpleCache off the main thread during app startup so cold launch stays instant. */
    fun warmCacheAsync() {
        scope.launch {
            runCatching { cache.cacheSpace }
        }
    }

    private val sharedHttpFactory = OkHttpDataSource.Factory(Http.client)
    private val audioDataSourceFactory: CacheDataSource.Factory by lazy { buildAudioFactory() }
    private val videoDataSourceFactory: DataSource.Factory by lazy { buildVideoFactory() }

    private val prefetchJobs = ConcurrentHashMap<String, Job>()
    private val videoHeaders = ConcurrentHashMap<String, Map<String, String>>()

    fun registerVideoHeaders(url: String, headers: Map<String, String>) {
        if (url.isBlank()) return
        if (headers.isNotEmpty()) {
            videoHeaders[url] = headers
        }
    }

    fun clearVideoHeaders(url: String?) {
        if (url != null) videoHeaders.remove(url)
    }

    /** Shared reusable audio DataSource factory chaining: SimpleCache -> ChunkedDataSource -> OkHttp. */
    fun createDataSourceFactory(): CacheDataSource.Factory = audioDataSourceFactory

    /** Shared reusable uncached ranged DataSource factory for video streams. */
    fun createVideoDataSourceFactory(): DataSource.Factory = videoDataSourceFactory

    private fun buildAudioFactory(): CacheDataSource.Factory {
        val chunkedUpstream = DataSource.Factory {
            val base = sharedHttpFactory.createDataSource()
            val headerAware = object : DataSource by base {
                override fun open(dataSpec: DataSpec): Long {
                    val headers = StreamResolver.mediaHeadersFor(dataSpec.uri.toString())
                    return if (headers.isEmpty()) {
                        base.open(dataSpec)
                    } else {
                        base.open(
                            dataSpec.buildUpon()
                                .setHttpRequestHeaders(dataSpec.httpRequestHeaders + headers)
                                .build()
                        )
                    }
                }
            }
            ChunkedDataSource(headerAware, CHUNK_BYTES)
        }

        return CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(chunkedUpstream)
            .setCacheWriteDataSinkFactory(
                CacheDataSink.Factory()
                    .setCache(cache)
                    .setFragmentSize(FRAGMENT_BYTES)
            )
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
    }

    private fun buildVideoFactory(): DataSource.Factory = DataSource.Factory {
        val base = sharedHttpFactory.createDataSource()
        val headerAware = object : DataSource by base {
            override fun open(dataSpec: DataSpec): Long {
                val uriStr = dataSpec.uri.toString()
                val headers = videoHeaders[uriStr]
                    ?: StreamResolver.mediaHeadersFor(uriStr).takeIf { it.isNotEmpty() }
                    ?: DEFAULT_VIDEO_HEADERS
                return base.open(
                    dataSpec.buildUpon()
                        .setHttpRequestHeaders(dataSpec.httpRequestHeaders + headers)
                        .build()
                )
            }
        }
        ChunkedDataSource(headerAware, CHUNK_BYTES)
    }

    fun isCached(key: String, position: Long = 0L, length: Long = 1L): Boolean =
        runCatching { cache.isCached(key, position, length) }.getOrDefault(false)

    fun remove(key: String) {
        cancelPrefetch(key)
        runCatching { cache.removeResource(key) }
    }

    fun cancelPrefetch(key: String) {
        prefetchJobs.remove(key)?.cancel()
    }

    /** Cancels any active prefetch jobs whose key is not in [keepKeys]. */
    fun cancelPrefetchesExcept(keepKeys: Set<String>) {
        prefetchJobs.keys.toList().forEach { key ->
            if (key !in keepKeys) {
                prefetchJobs.remove(key)?.cancel()
            }
        }
    }

    fun cancelAllPrefetches() {
        prefetchJobs.values.forEach { it.cancel() }
        prefetchJobs.clear()
    }

    /** Network-aware warm byte size so Data Saver downloads 0 bytes and Wi-Fi warms cleanly. */
    fun adaptivePrefetchBytes(): Long = when {
        BitChordBridge.isDataSaver() -> 0L
        BitChordBridge.isMetered() -> METERED_PREFETCH_BYTES
        else -> WIFI_PREFETCH_BYTES
    }

    /**
     * Warms the opening chunk of [song] using an already-resolved [resolvedUrl] (no duplicate resolve!).
     * Never downloads the entire song.
     */
    fun warmOpeningBytes(
        song: Song,
        resolvedUrl: String,
        delayMs: Long = 0L,
        onComplete: ((bytes: Long) -> Unit)? = null,
    ) {
        val targetBytes = adaptivePrefetchBytes()
        if (targetBytes <= 0L) {
            onComplete?.invoke(0L)
            return
        }
        val key = song.id
        if (isCached(key, 0L, targetBytes)) {
            onComplete?.invoke(targetBytes)
            return
        }
        if (prefetchJobs.containsKey(key)) return

        val job = scope.launch {
            try {
                if (delayMs > 0L) delay(delayMs)
                if (isCached(key, 0L, targetBytes)) {
                    onComplete?.invoke(targetBytes)
                    return@launch
                }
                val headers = StreamResolver.mediaHeadersFor(resolvedUrl)
                val spec = DataSpec.Builder()
                    .setUri(Uri.parse(resolvedUrl))
                    .setKey(key)
                    .setPosition(0L)
                    .setLength(targetBytes)
                    .setHttpRequestHeaders(headers)
                    .build()
                val ds = audioDataSourceFactory.createDataSource()
                CacheWriter(ds, spec, null, null).cache()
                if (BuildConfig.DEBUG) {
                    Log.d("SaturnPerf", "cache_warm key=$key bytes=$targetBytes")
                }
                onComplete?.invoke(targetBytes)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (BuildConfig.DEBUG) {
                    Log.w("SaturnPerf", "cache_warm_failed key=$key err=${e.message}")
                }
            } finally {
                prefetchJobs.remove(key)
            }
        }
        prefetchJobs[key] = job
    }

    /** Kept for compatibility with callers passing just a Song. */
    fun prefetchNext(song: Song) {
        val videoId = song.videoId?.takeIf { it.isNotBlank() } ?: return
        val key = song.id
        val targetBytes = adaptivePrefetchBytes()
        if (targetBytes <= 0L || isCached(key, 0L, targetBytes)) return
        if (prefetchJobs.containsKey(key)) return
        val job = scope.launch {
            try {
                delay(PREFETCH_DELAY_MS)
                val url = StreamResolver.resolve(videoId)
                warmOpeningBytes(song, url, delayMs = 0L)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                Log.w(TAG, "Prefetch failed for $videoId: ${e.message}")
            } finally {
                prefetchJobs.remove(key)
            }
        }
        prefetchJobs[key] = job
    }

    fun totalSizeBytes(): Long = runCatching { cache.cacheSpace }.getOrDefault(0L)

    /** Dynamically adjusts the LRU ceiling and immediately reclaims space when lowered. */
    fun setMaxBytes(maxBytes: Long) {
        val clamped = maxBytes.coerceAtLeast(100L * 1024 * 1024)
        evictor.maxBytes = clamped
        scope.launch {
            runCatching { evictor.applyNow(cache) }
        }
    }

    fun clearAll() {
        cancelAllPrefetches()
        runCatching {
            cache.keys.toList().forEach { key ->
                runCatching { cache.removeResource(key) }
            }
        }
    }

    fun release() {
        cancelAllPrefetches()
        runCatching { cache.release() }
    }

    companion object {
        private const val TAG = "Saturn-Cache"
        const val DEFAULT_MAX_BYTES = 1024L * 1024 * 1024 // 1 GB
        // Exact BitChord STREAM_CHUNK_BYTES (1 MB ranged reads — faster chunk arrival & weak-network recovery).
        const val CHUNK_BYTES = 1L * 1024 * 1024
        private const val FRAGMENT_BYTES = 2L * 1024 * 1024 // 2 MB disk commits (satisfies CacheDataSink min)
        private const val WIFI_PREFETCH_BYTES = 1_536L * 1024 // 1.5 MB (~75s @ 160kbps)
        private const val METERED_PREFETCH_BYTES = 512L * 1024 // 512 KB (~25s @ 160kbps)
        private const val PREFETCH_DELAY_MS = 1_500L
        private val DEFAULT_VIDEO_HEADERS = mapOf(
            "User-Agent" to "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36",
            "Origin" to "https://www.youtube.com",
            "Referer" to "https://www.youtube.com/",
        )
    }
}
