package com.music.saturn.player

import com.music.saturn.domain.model.Song
import com.music.saturn.settings.AudioQuality
import kotlinx.coroutines.flow.StateFlow

enum class RepeatMode { OFF, ALL, ONE }

/** Codec/bitrate and live audio-pipeline diagnostics reported directly by ExoPlayer & DSP. */
data class PlaybackFormat(
    val codec: String,
    val mimeType: String,
    val container: String,
    val bitrateKbps: Int,
    val sampleRateHz: Int,
    val itag: Int = 0,
    val channelCount: Int = 0,
    val bitDepth: Int = 0,
    val encodingLabel: String = "",
    val isCached: Boolean = false,
    val sourceLabel: String = "",
    val sourceBitrateKbps: Int = 0,
    val loudnessGainDb: Float? = null,
    val normalizeEnabled: Boolean = false,
    val spatialEnabled: Boolean = false,
    val spatialActuallyActive: Boolean = false,
    val spatialOutputType: String = "",
    val spatialIsHeadphones: Boolean = false,
    val androidSpatializerAvailable: Boolean = false,
    val androidSpatializerEnabled: Boolean = false,
    val nativeSpatializerHandlingTrack: Boolean = false,
)

data class PlayerState(
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffle: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val radioEnabled: Boolean = false,
    val speed: Float = 1f,
    val volume: Float = 1f,
    val format: PlaybackFormat? = null,
    val isVideoMode: Boolean = false,
    val isVideoLoading: Boolean = false,
    val videoError: String? = null,
    val error: String? = null,
    val crossfadeProgress: Float = 0f,
    val crossfadeTargetSong: Song? = null,
    val lastCrossfadedSongId: String? = null,
) {
    val currentSong: Song? get() = queue.getOrNull(currentIndex)
    val durationSeconds: Int
        get() = if (durationMs > 0L) {
            ((durationMs + 500L) / 1000L).toInt()
        } else {
            currentSong?.durationSeconds ?: 0
        }
}

/**
 * Playback boundary. Production uses [Media3PlaybackEngine] (ExoPlayer + MediaSessionService);
 * [PreviewPlaybackEngine] stays as a transport-only fake for unit tests.
 */
interface PlaybackEngine {
    val state: StateFlow<PlayerState>
    val sleepTimerMillisLeft: StateFlow<Long?> get() = kotlinx.coroutines.flow.MutableStateFlow(null)
    val videoPlayer: androidx.media3.common.Player? get() = null

    /**
     * Exact playhead position in milliseconds sampled directly from the player without waiting
     * for throttled StateFlow ticks. Safe to call from the main thread (e.g. synced lyrics).
     */
    fun currentPositionMs(): Long = state.value.positionMs

    /** Loads a queue without starting audio. Call [play] to begin. */
    fun setQueue(songs: List<Song>, startIndex: Int)
    fun play()
    fun togglePlayPause()
    fun skipNext()
    fun skipPrevious()
    fun seekTo(positionMs: Long)
    fun setShuffle(enabled: Boolean)
    fun cycleRepeatMode()
    fun setSpeed(speed: Float)
    fun setVolume(volume: Float)

    fun playNext(song: Song)
    fun addToQueue(song: Song)
    fun removeFromQueue(index: Int)
    fun moveInQueue(fromIndex: Int, toIndex: Int)
    fun clearQueue() {}
    fun jumpTo(index: Int)

    fun startRadio(song: Song, queue: List<Song> = emptyList())
    fun startRadioWithMode(song: Song, videoMode: Boolean) {
        setVideoMode(videoMode)
        startRadio(song)
    }
    fun startMix(song: Song) = startRadio(song)
    fun setRadioEnabled(enabled: Boolean)
    fun updateQuality(quality: AudioQuality)
    fun setVideoMode(enabled: Boolean) {}
    fun setSleepTimer(minutes: Int?) {}
    fun release()
}
