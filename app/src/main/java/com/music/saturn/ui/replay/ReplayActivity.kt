package com.music.saturn.ui.replay

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.music.saturn.MainActivity
import com.music.saturn.SaturnApplication
import com.music.saturn.domain.model.Song
import com.music.saturn.settings.UserSettings
import com.music.saturn.ui.theme.DefaultAccent
import com.music.saturn.ui.theme.SaturnTheme
import com.music.saturn.ui.theme.extractDynamicAccent

/**
 * Dedicated full-screen Android Activity presenting Saturn's Apple Music-style
 * **Your Replay** listening insights with live circular donut charts.
 */
class ReplayActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as SaturnApplication).container

        setContent {
            val settings by container.settingsRepository.settings
                .collectAsStateWithLifecycle(initialValue = UserSettings())
            val playerState by container.playbackEngine.state.collectAsStateWithLifecycle()
            val currentSong = playerState.currentSong
            var accentSeed by remember { mutableStateOf(DefaultAccent) }
            LaunchedEffect(currentSong?.id, currentSong?.artworkUrl, currentSong?.artworkRes) {
                if (currentSong != null) {
                    extractDynamicAccent(this@ReplayActivity, currentSong.artworkUrl, currentSong.artworkRes)
                        ?.let { accentSeed = it }
                }
            }
            val snapshot = remember { container.recommendationBrain.getReplaySnapshot() }
            var resolvedSongs by remember { mutableStateOf<List<Song>>(emptyList()) }

            LaunchedEffect(snapshot.topSongs) {
                resolvedSongs = runCatching {
                    container.musicRepository.songsByIds(snapshot.topSongs.map { it.songId })
                }.getOrDefault(emptyList())
            }

            SaturnTheme(
                themeMode = settings.themeMode,
                glassEnabled = settings.glassMode,
                accentSeed = accentSeed,
                hasDynamicArtwork = currentSong != null,
            ) {
                ReplayScreen(
                    snapshot = snapshot,
                    resolvedSongs = resolvedSongs,
                    onBack = { finish() },
                    onPlayTopMix = { songs ->
                        if (songs.isNotEmpty()) {
                            container.playbackEngine.setQueue(songs, 0)
                            container.playbackEngine.play()
                            startActivity(
                                Intent(this, MainActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                                }
                            )
                            finish()
                        }
                    },
                    onSongClick = { song ->
                        val queue = if (resolvedSongs.any { it.id == song.id }) resolvedSongs else listOf(song)
                        val idx = queue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
                        container.playbackEngine.setQueue(queue, idx)
                        container.playbackEngine.play()
                        startActivity(
                            Intent(this, MainActivity::class.java).apply {
                                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                            }
                        )
                        finish()
                    },
                )
            }
        }
    }
}
