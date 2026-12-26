package com.music.saturn.backend

import android.content.Context
import android.net.ConnectivityManager
import android.os.SystemClock
import android.util.Log
import android.webkit.CookieManager
import com.music.bitchord.data.MonotonicClock
import com.music.bitchord.data.TrackLog
import com.music.bitchord.data.YouTubeAddressFamily
import com.music.bitchord.data.innertube.AndroidNetworkKey
import com.music.bitchord.data.innertube.InnerTubeXResolver
import com.music.bitchord.data.innertube.Innertube
import com.music.bitchord.data.innertube.StreamResolver
import com.music.bitchord.data.innertube.potoken.PoTokenGenerator
import com.music.bitchord.data.innertube.potoken.PoTokenWebView
import com.music.bitchord.data.lyrics.LyricsTranslation
import com.music.saturn.BuildConfig
import com.music.saturn.settings.AudioQuality
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Bootstraps BitChord's complete InnerTubeX + PoToken + StreamResolver + Network stack
 * inside Saturn's process.
 */
object BitChordBridge {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var installed = false

    @Volatile
    private var requestedQuality: AudioQuality = AudioQuality.AUTO

    @Volatile
    private var appContext: Context? = null

    fun init(context: Context) {
        if (installed) return
        synchronized(this) {
            if (installed) return
            val app = context.applicationContext
            appContext = app

            MonotonicClock.nowMs = SystemClock::elapsedRealtime
            LyricsTranslation.cacheDir = app.cacheDir
            if (BuildConfig.DEBUG) {
                TrackLog.echo = { level, tag, message, error ->
                    when (level) {
                        'D' -> Log.d(tag, message, error)
                        'I' -> Log.i(tag, message, error)
                        'W' -> Log.w(tag, message, error)
                        else -> Log.e(tag, message, error)
                    }
                }
            }
            InnerTubeXResolver.debugLogging = false

            StreamResolver.maxKbps = { maxKbpsFor(requestedQuality) }
            StreamResolver.premiumAudio = { false }

            val networkPrefs = app.getSharedPreferences("youtube_network", Context.MODE_PRIVATE)
            YouTubeAddressFamily.install(object : YouTubeAddressFamily.Store {
                override fun read(): String? = networkPrefs.getString("ipv4_networks", null)
                override fun write(value: String) =
                    networkPrefs.edit().putString("ipv4_networks", value).apply()
            })
            AndroidNetworkKey.install(app)

            val configPrefs = app.getSharedPreferences("innertubex_player_config", Context.MODE_PRIVATE)
            val webViewSupported by lazy { runCatching { CookieManager.getInstance() }.isSuccess }
            val poTokens = PoTokenGenerator(
                createMinter = { PoTokenWebView.getNewPoTokenGenerator(app) },
                available = { webViewSupported },
            )
            InnerTubeXResolver.init(
                filesDir = app.filesDir,
                store = object : InnerTubeXResolver.ConfigStore {
                    override fun getString(key: String): String? = configPrefs.getString(key, null)
                    override fun getLong(key: String): Long? =
                        if (configPrefs.contains(key)) configPrefs.getLong(key, 0L) else null
                    override fun putString(key: String, value: String) =
                        configPrefs.edit().putString(key, value).apply()
                    override fun putLong(key: String, value: Long) =
                        configPrefs.edit().putLong(key, value).apply()
                },
                poTokenProvider = poTokens.asTokenProvider(),
            )

            // Warm anonymous session so Home/Search/Radio are instant.
            scope.launch {
                runCatching { Innertube.ensureVisitorData() }
            }

            installed = true
        }
    }

    fun updateQuality(quality: AudioQuality) {
        if (requestedQuality != quality) {
            requestedQuality = quality
            StreamResolver.forgetResolved()
        }
    }

    fun isMetered(): Boolean {
        val cm = appContext?.getSystemService(ConnectivityManager::class.java) ?: return false
        return runCatching { cm.isActiveNetworkMetered }.getOrDefault(false)
    }

    fun isDataSaver(): Boolean {
        val cm = appContext?.getSystemService(ConnectivityManager::class.java) ?: return false
        return runCatching {
            cm.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
        }.getOrDefault(false)
    }

    /** Returns estimated downstream bandwidth in kbps from active NetworkCapabilities, or -1 if unknown. */
    fun downstreamBandwidthKbps(): Int {
        val cm = appContext?.getSystemService(ConnectivityManager::class.java) ?: return -1
        return runCatching {
            val active = cm.activeNetwork ?: return -1
            val caps = cm.getNetworkCapabilities(active) ?: return -1
            caps.linkDownstreamBandwidthKbps.takeIf { it > 0 } ?: -1
        }.getOrDefault(-1)
    }

    fun maxKbpsFor(quality: AudioQuality): Int = when (quality) {
        AudioQuality.DATA_SAVER -> 64
        AudioQuality.NORMAL -> 140
        AudioQuality.HIGH -> Int.MAX_VALUE
        AudioQuality.AUTO -> {
            val metered = isMetered()
            val bw = downstreamBandwidthKbps()
            when {
                isDataSaver() -> 64
                bw in 1..600 -> 96
                metered && bw in 1..2500 -> 140
                metered -> 160
                else -> Int.MAX_VALUE
            }
        }
    }
}
