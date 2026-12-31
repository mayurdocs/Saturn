package com.music.saturn.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.music.bitchord.data.SongInfo
import com.music.saturn.SaturnApplication
import com.music.saturn.backend.SaturnRecommendationBrain
import com.music.saturn.backend.SongDetailsRepository
import com.music.saturn.backend.UserPlaylist
import com.music.saturn.backend.UserPlaylistStore
import com.music.saturn.data.integration.Lyrics
import com.music.saturn.domain.model.Song
import com.music.saturn.domain.model.SongComment
import com.music.saturn.domain.repository.MusicRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LyricsUiState(
    val isLoading: Boolean = false,
    val lyrics: Lyrics? = null,
    val error: String? = null,
)

data class CommentsUiState(
    val isLoading: Boolean = false,
    val comments: List<SongComment> = emptyList(),
    val loadedForId: String? = null,
    val error: String? = null,
)

data class SongInfoUiState(
    val isLoading: Boolean = false,
    val info: SongInfo? = null,
    val loadedForId: String? = null,
)

class PlayerViewModel(
    private val repository: MusicRepository,
    private val engine: PlaybackEngine,
    private val playlistStore: UserPlaylistStore,
    private val brain: SaturnRecommendationBrain? = null,
) : ViewModel() {

    val playerState: StateFlow<PlayerState> = engine.state
    val videoPlayer: androidx.media3.common.Player? get() = engine.videoPlayer

    private val _isExpanded = MutableStateFlow(false)
    val isExpanded: StateFlow<Boolean> = _isExpanded.asStateFlow()

    val sleepTimerMillisLeft: StateFlow<Long?> = engine.sleepTimerMillisLeft

    val sleepTimerMinutes: StateFlow<Int?> = engine.sleepTimerMillisLeft
        .map { millis -> millis?.let { ((it + 59_999L) / 60_000L).toInt().coerceAtLeast(1) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _lyrics = MutableStateFlow(LyricsUiState())
    val lyrics: StateFlow<LyricsUiState> = _lyrics.asStateFlow()
    private var lyricsJob: Job? = null

    private val _comments = MutableStateFlow(CommentsUiState())
    val comments: StateFlow<CommentsUiState> = _comments.asStateFlow()
    private var commentsJob: Job? = null

    private val _songInfo = MutableStateFlow(SongInfoUiState())
    val songInfo: StateFlow<SongInfoUiState> = _songInfo.asStateFlow()
    private var infoJob: Job? = null

    val isCurrentLiked: StateFlow<Boolean> = combine(engine.state, repository.likedSongs()) { state, liked ->
        val id = state.currentSong?.id
        id != null && liked.any { it.id == id }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    val likedSongIds: StateFlow<Set<String>> = repository.likedSongs()
        .map { list -> list.map { it.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    val userPlaylists: StateFlow<List<UserPlaylist>> = playlistStore.playlists

    init {
        viewModelScope.launch {
            engine.state.map { it.currentSong }.distinctUntilChanged().collectLatest { song ->
                lyricsJob?.cancel()
                infoJob?.cancel()
                if (song == null) {
                    _lyrics.value = LyricsUiState()
                    _songInfo.value = SongInfoUiState()
                    return@collectLatest
                }
                _lyrics.value = LyricsUiState(isLoading = true)
                lyricsJob = launch {
                    _lyrics.value = try {
                        LyricsUiState(lyrics = repository.lyrics(song))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Throwable) {
                        LyricsUiState(error = e.message ?: "Couldn't load lyrics right now.")
                    }
                }
                // Prefetch compact views/likes/comments count quietly for the dock pills.
                infoJob = launch {
                    val info = runCatching { SongDetailsRepository.loadInfo(song) }.getOrNull()
                    if (engine.state.value.currentSong?.id == song.id) {
                        _songInfo.value = SongInfoUiState(isLoading = false, info = info, loadedForId = song.id)
                    }
                }
            }
        }
    }

    fun loadComments(forceRefresh: Boolean = false) {
        val song = engine.state.value.currentSong ?: return
        val vid = song.videoId?.takeIf { it.isNotBlank() } ?: return
        if (!forceRefresh && _comments.value.loadedForId == vid && _comments.value.comments.isNotEmpty()) return
        commentsJob?.cancel()
        _comments.value = CommentsUiState(isLoading = true, loadedForId = vid)
        commentsJob = viewModelScope.launch {
            val list = runCatching { SongDetailsRepository.loadComments(vid, forceRefresh) }.getOrDefault(emptyList())
            _comments.value = CommentsUiState(
                isLoading = false,
                comments = list,
                loadedForId = vid,
            )
        }
    }

    fun loadSongInfo() {
        val song = engine.state.value.currentSong ?: return
        if (_songInfo.value.loadedForId == song.id && _songInfo.value.info != null) return
        infoJob?.cancel()
        _songInfo.value = SongInfoUiState(isLoading = true, loadedForId = song.id)
        infoJob = viewModelScope.launch {
            val info = runCatching { SongDetailsRepository.loadInfo(song) }.getOrNull()
            _songInfo.value = SongInfoUiState(isLoading = false, info = info, loadedForId = song.id)
        }
    }

    fun setVideoMode(enabled: Boolean) = engine.setVideoMode(enabled)

    /** Plays a video track from Search -> Videos directly in Video mode with radio behind it. */
    fun playVideoWithRadio(song: Song) {
        engine.startRadioWithMode(song, videoMode = true)
        recordPlayed(song)
        _isExpanded.value = true
    }

    /** Loads a collection queue (album/playlist) and opens the full-screen player. */
    fun selectSong(song: Song, queue: List<Song> = repository.catalog) {
        val resolvedQueue = if (queue.any { it.id == song.id }) queue else listOf(song)
        val index = resolvedQueue.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        engine.setQueue(resolvedQueue, index)
        engine.play()
        recordPlayed(song)
        _isExpanded.value = true
    }

    /** Starts YouTube Music-style radio directly from [song], never dumping search/shelf lists into queue. */
    fun playSongWithRadio(song: Song) {
        engine.startRadioWithMode(song, videoMode = false)
        recordPlayed(song)
        _isExpanded.value = true
    }

    /** Jumps to [song] inside the existing active queue without resetting or replacing radio. */
    fun jumpToQueueSong(song: Song) {
        val index = engine.state.value.queue.indexOfFirst { it.id == song.id }
        if (index >= 0) {
            engine.jumpTo(index)
            recordPlayed(song)
        } else {
            playSongWithRadio(song)
        }
    }

    fun togglePlayPause() = engine.togglePlayPause()

    fun skipNext() {
        engine.skipNext()
        recordCurrent()
    }

    fun skipPrevious() {
        engine.skipPrevious()
        recordCurrent()
    }

    fun seekTo(positionMs: Long) = engine.seekTo(positionMs)

    fun setVolume(volume: Float) = engine.setVolume(volume)

    /** Starts YT Music-style endless radio from the current track (or toggles it off). */
    fun toggleRadio() {
        val state = engine.state.value
        val song = state.currentSong ?: return
        if (state.radioEnabled) {
            engine.setRadioEnabled(false)
        } else {
            engine.startRadio(song, state.queue)
        }
    }

    fun toggleShuffle() = engine.setShuffle(!engine.state.value.shuffle)

    fun cycleRepeat() = engine.cycleRepeatMode()

    fun toggleLikeCurrent() {
        val song = engine.state.value.currentSong ?: return
        viewModelScope.launch { repository.toggleLike(song.id) }
    }

    fun toggleLike(song: Song) {
        viewModelScope.launch {
            repository.toggleLike(song.id)
        }
    }

    fun playNext(song: Song) = engine.playNext(song)

    fun startMix(song: Song) {
        engine.startMix(song)
        recordPlayed(song)
        _isExpanded.value = true
    }

    fun addToQueue(song: Song) = engine.addToQueue(song)

    fun removeFromQueue(index: Int) = engine.removeFromQueue(index)

    fun moveInQueue(fromIndex: Int, toIndex: Int) = engine.moveInQueue(fromIndex, toIndex)

    fun clearQueue() {
        engine.clearQueue()
        _isExpanded.value = false
    }

    fun createPlaylist(title: String, initialSong: Song) {
        viewModelScope.launch {
            // Cache song metadata first so opening the playlist later always resolves it.
            repository.songsByIds(listOf(initialSong.id))
            playlistStore.createPlaylist(title, initialSong)
            brain?.recordPlaylistAdd(initialSong)
        }
    }

    fun toggleSongInPlaylist(playlistId: String, song: Song) {
        viewModelScope.launch {
            val added = playlistStore.toggleSong(playlistId, song)
            if (added) brain?.recordPlaylistAdd(song)
        }
    }

    fun expand() {
        _isExpanded.value = true
    }

    fun collapse() {
        _isExpanded.value = false
    }

    fun setSleepTimer(minutes: Int?) {
        engine.setSleepTimer(minutes)
    }

    fun currentPositionMs(): Long = engine.currentPositionMs()

    private fun recordCurrent() {
        val song = engine.state.value.currentSong ?: return
        viewModelScope.launch { repository.recordPlayed(song) }
    }

    private fun recordPlayed(song: Song) {
        viewModelScope.launch { repository.recordPlayed(song) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SaturnApplication
                PlayerViewModel(
                    app.container.musicRepository,
                    app.container.playbackEngine,
                    app.container.userPlaylistStore,
                    app.container.recommendationBrain,
                )
            }
        }
    }
}
