package com.music.saturn

import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import com.music.saturn.domain.model.Song
import com.music.saturn.navigation.SaturnApp

/** Holds a parsed deep-linked song opened via `saturn://play` or `saturn-website.../play`. */
data class DeepLinkPlayRequest(
    val song: Song,
    val nonce: Long = System.nanoTime(),
)

class MainActivity : ComponentActivity() {
    private val pendingDeepLink = mutableStateOf<DeepLinkPlayRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
            @Suppress("DEPRECATION")
            window.isStatusBarContrastEnforced = false
        }
        applyOptimalDisplayRefreshRate()
        handleDeepLinkIntent(intent)
        setContent {
            SaturnApp(
                deepLinkRequest = pendingDeepLink.value,
                onDeepLinkConsumed = { pendingDeepLink.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLinkIntent(intent)
    }

    /**
     * Selects the highest smooth refresh rate supported by the device display at its native
     * resolution (e.g. 90/120/144Hz), while still letting Android LTPO scale down when idle
     * for maximum battery efficiency.
     */
    private fun applyOptimalDisplayRefreshRate() {
        runCatching {
            val activeDisplay: Display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display ?: return
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            }
            val currentMode = activeDisplay.mode
            val bestMode = activeDisplay.supportedModes
                .filter {
                    it.physicalWidth == currentMode.physicalWidth &&
                        it.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
                ?: currentMode

            val lp = window.attributes
            if (lp.preferredDisplayModeId != bestMode.modeId || lp.preferredRefreshRate != bestMode.refreshRate) {
                lp.preferredDisplayModeId = bestMode.modeId
                lp.preferredRefreshRate = bestMode.refreshRate
                window.attributes = lp
            }
        }
    }

    private fun handleDeepLinkIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        val isSaturnScheme = uri.scheme == "saturn" && uri.host == "play"
        val isWebPlayLink = uri.scheme == "https" &&
            uri.host == "saturn-website.saturn-music.workers.dev" &&
            uri.path?.startsWith("/play") == true
        if (!isSaturnScheme && !isWebPlayLink) return

        val videoId = uri.getQueryParameter("v")?.trim()?.takeIf { it.isNotBlank() } ?: return
        val title = uri.getQueryParameter("t")?.trim()?.takeIf { it.isNotBlank() } ?: "Playing Track"
        val artist = uri.getQueryParameter("a")?.trim()?.takeIf { it.isNotBlank() } ?: "Saturn"
        val song = Song(
            id = videoId,
            title = title,
            artistId = "",
            artistName = artist,
            albumId = "ytsingle",
            albumTitle = "",
            artworkRes = R.drawable.ic_launcher_foreground,
            durationSeconds = 0,
            trackNumber = 0,
            year = 0,
            genre = "",
            videoId = videoId,
            artworkUrl = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
        )
        pendingDeepLink.value = DeepLinkPlayRequest(song)
    }

    override fun onResume() {
        super.onResume()
        applyOptimalDisplayRefreshRate()
        (application as SaturnApplication).container.localMusicStore.scanIfPermitted()
    }
}
