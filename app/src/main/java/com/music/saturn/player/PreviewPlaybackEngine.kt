package com.music.saturn.player

import com.music.saturn.domain.model.Song
import com.music.saturn.settings.AudioQuality
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.random.Random

/**
 * Transport/UI state placeholder for Phase 1. It never decodes audio, never advances the
 * position clock and never presents a fake progress bar. Swap for a Media3 engine in Phase 2.
 */
class PreviewPlaybackEngine : PlaybackEngine {

    private val _state = MutableStateFlow(PlayerState())
    override val state: StateFlow<PlayerState> = _state.asStateFlow()

    override fun setQueue(songs: List<Song>, startIndex: Int) {
        if (songs.isEmpty()) {
            _state.value = PlayerState()
            return
        }
        _state.update {
            it.copy(
                queue = songs,
                currentIndex = startIndex.coerceIn(songs.indices),
                isPlaying = false,
                positionMs = 0L,
            )
        }
    }

    override fun play() {
        togglePlayPause()
    }

    override fun togglePlayPause() {
        if (_state.value.queue.isEmpty()) return
        _state.update { it.copy(isPlaying = !it.isPlaying, error = null) }
    }

    override fun skipNext() {
        val current = _state.value
        val size = current.queue.size
        if (size == 0) return
        val nextIndex = when {
            current.shuffle && size > 1 -> {
                var candidate = current.currentIndex
                while (candidate == current.currentIndex) candidate = Random.nextInt(size)
                candidate
            }
            current.repeatMode == RepeatMode.ONE -> current.currentIndex
            else -> (current.currentIndex + 1) % size
        }
        _state.update { it.copy(currentIndex = nextIndex, positionMs = 0L) }
    }

    override fun skipPrevious() {
        val current = _state.value
        val size = current.queue.size
        if (size == 0) return
        val previousIndex = if (current.repeatMode == RepeatMode.ONE) {
            current.currentIndex
        } else {
            (current.currentIndex - 1 + size) % size
        }
        _state.update { it.copy(currentIndex = previousIndex, positionMs = 0L) }
    }

    override fun seekTo(positionMs: Long) {
        val current = _state.value
        val durationMs = (current.currentSong?.durationSeconds ?: 0) * 1000L
        _state.update { it.copy(positionMs = positionMs.coerceIn(0L, durationMs)) }
    }

    override fun setShuffle(enabled: Boolean) {
        _state.update { it.copy(shuffle = enabled) }
    }

    override fun cycleRepeatMode() {
        _state.update {
            it.copy(
                repeatMode = when (it.repeatMode) {
                    RepeatMode.OFF -> RepeatMode.ALL
                    RepeatMode.ALL -> RepeatMode.ONE
                    RepeatMode.ONE -> RepeatMode.OFF
                }
            )
        }
    }

    override fun setSpeed(speed: Float) {
        _state.update { it.copy(speed = speed.coerceIn(0.5f, 2f)) }
    }

    override fun setVolume(volume: Float) {
        _state.update { it.copy(volume = volume.coerceIn(0f, 1f)) }
    }

    override fun playNext(song: Song) {
        val current = _state.value
        val insertAt = (current.currentIndex + 1).coerceAtMost(current.queue.size)
        val queue = current.queue.toMutableList().apply { add(insertAt, song) }
        _state.update { it.copy(queue = queue) }
    }

    override fun addToQueue(song: Song) {
        _state.update { it.copy(queue = it.queue + song) }
    }

    override fun removeFromQueue(index: Int) {
        val current = _state.value
        if (index !in current.queue.indices) return
        val queue = current.queue.toMutableList().apply { removeAt(index) }
        val indexAfter = when {
            queue.isEmpty() -> 0
            index < current.currentIndex -> current.currentIndex - 1
            index == current.currentIndex -> index.coerceAtMost(queue.lastIndex)
            else -> current.currentIndex
        }
        _state.update {
            it.copy(
                queue = queue,
                currentIndex = indexAfter,
                isPlaying = if (queue.isEmpty()) false else it.isPlaying,
                positionMs = if (index == current.currentIndex) 0L else it.positionMs,
            )
        }
    }

    override fun moveInQueue(fromIndex: Int, toIndex: Int) {
        val current = _state.value
        if (fromIndex !in current.queue.indices || toIndex !in current.queue.indices) return
        val currentSongId = current.currentSong?.id
        val queue = current.queue.toMutableList().apply { add(toIndex, removeAt(fromIndex)) }
        _state.update {
            it.copy(
                queue = queue,
                currentIndex = queue.indexOfFirst { song -> song.id == currentSongId }.coerceAtLeast(0),
            )
        }
    }

    override fun jumpTo(index: Int) {
        val queue = _state.value.queue
        if (index !in queue.indices) return
        _state.update { it.copy(currentIndex = index, positionMs = 0L) }
    }

    override fun startRadio(song: Song, queue: List<Song>) {
        val base = if (queue.any { it.id == song.id }) queue else listOf(song)
        _state.update {
            it.copy(
                queue = base,
                currentIndex = base.indexOfFirst { item -> item.id == song.id }.coerceAtLeast(0),
                positionMs = 0L,
                radioEnabled = true,
            )
        }
    }

    override fun setRadioEnabled(enabled: Boolean) {
        _state.update { it.copy(radioEnabled = enabled) }
    }

    override fun updateQuality(quality: AudioQuality) = Unit

    override fun release() = Unit
}
