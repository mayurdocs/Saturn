package com.music.saturn.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.music.saturn.R
import com.music.saturn.SaturnApplication
import com.music.saturn.backend.SaturnMusicRepository
import com.music.saturn.backend.SaturnRecommendationBrain
import com.music.saturn.data.integration.HomeFeed
import com.music.saturn.data.integration.RecommendationSource
import com.music.saturn.domain.model.Album
import com.music.saturn.domain.model.Artist
import com.music.saturn.domain.model.EditorialMix
import com.music.saturn.domain.model.RadioStation
import com.music.saturn.domain.model.Song
import com.music.saturn.domain.repository.MusicRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ContinueListeningItemUi(val song: Song, val progress: Float)

data class HomeUiState(
    val selectedMood: String = "All",
    val moodChips: List<String> = DEFAULT_MOOD_CHIPS,
    val isMoodLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val userName: String = "",
    val userAvatarUrl: String? = null,
    val timeLabel: String = "",
    val speedDialSongs: List<Song> = emptyList(),
    val heroSongs: List<Song> = emptyList(),
    val quickPicks: List<Song> = emptyList(),
    val listenAgain: List<Song> = emptyList(),
    val coversAndRemixes: List<Song> = emptyList(),
    val trendingSongs: List<Song> = emptyList(),
    val albumsForYou: List<Album> = emptyList(),
    val musicVideos: List<Song> = emptyList(),
    val likedSongIds: Set<String> = emptySet(),
    val continueListening: List<ContinueListeningItemUi> = emptyList(),
    val madeForYou: List<EditorialMix> = emptyList(),
    val heavyRotation: List<Album> = emptyList(),
    val artistMixes: List<Artist> = emptyList(),
    val radio: List<RadioStation> = emptyList(),
    val recentlyPlayed: List<Song> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val recommendationSource: RecommendationSource = RecommendationSource.SATURN_GUEST,
    val sourceNotice: String? = null,
)

private val DEFAULT_MOOD_CHIPS = listOf(
    "All",
    "Energize",
    "Relax",
    "Workout",
    "Focus",
    "Feel good",
    "Party",
    "Commute",
)

class HomeViewModel(
    private val repository: MusicRepository,
    private val brain: SaturnRecommendationBrain? = null,
    private val accountStore: com.music.saturn.backend.SaturnAccountStore? = null,
) : ViewModel() {

    private val feed = MutableStateFlow<HomeFeed?>(null)
    private val mood = MutableStateFlow("All")
    private val loading = MutableStateFlow(false)
    private val refreshing = MutableStateFlow(false)
    private val moodLoading = MutableStateFlow(false)
    private val error = MutableStateFlow<String?>(null)
    private var lastSignedInMode: Boolean? = null
    private var moodJob: kotlinx.coroutines.Job? = null

    init {
        // Instantly paint last persisted HomeFeed snapshot only on initial empty state
        // and only when it matches the live account mode. Subsequent refreshes happen
        // strictly on manual pull-to-refresh.
        val bcRepo = repository as? SaturnMusicRepository
        val initialSignedIn = accountStore?.account?.value?.isSignedIn
            ?: bcRepo?.isSignedInNow()
            ?: false
        lastSignedInMode = initialSignedIn
        if (bcRepo != null) {
            viewModelScope.launch {
                bcRepo.cachedHomeFeedFlow.collect { cached ->
                    val currentSignedIn = accountStore?.account?.value?.isSignedIn ?: bcRepo.isSignedInNow()
                    val modeMatches = cached != null && when (cached.source) {
                        RecommendationSource.SATURN_GUEST -> !currentSignedIn
                        RecommendationSource.YOUTUBE_MUSIC,
                        RecommendationSource.YOUTUBE_MUSIC_CACHED,
                        -> currentSignedIn
                    }
                    if (modeMatches && mood.value == "All" && feed.value == null) {
                        feed.value = cached
                        loading.value = false
                    }
                }
            }
        }
        load(forceRefresh = false)

        // Immediately switch Home recommendation engines when YouTube Music connects or disconnects.
        accountStore?.let { store ->
            viewModelScope.launch {
                store.account
                    .map { it.isSignedIn }
                    .distinctUntilChanged()
                    .collect { isSignedIn ->
                        val prev = lastSignedInMode
                        lastSignedInMode = isSignedIn
                        if (prev != null && prev != isSignedIn) {
                            moodJob?.cancel()
                            mood.value = "All"
                            feed.value = null
                            error.value = null
                            (repository as? SaturnMusicRepository)?.onAccountSessionChanged()
                            load(forceRefresh = true)
                        }
                    }
            }
        }
    }

    /** Home feed refreshes only when the user explicitly pulls to refresh. */
    fun onAppResume() {
        // Intentionally no-op: manual swipe-to-refresh controls Home feed updates.
    }

    fun retry() {
        val currentMood = mood.value
        if (currentMood.equals("All", ignoreCase = true)) {
            load(forceRefresh = true)
        } else {
            loadMood(currentMood, forceRefresh = true)
        }
    }

    /** Swipe-to-refresh / refresh button: rotates brain discovery epoch and fetches fresh music! */
    fun refresh() {
        if (refreshing.value || loading.value) return
        val currentMood = mood.value
        viewModelScope.launch {
            refreshing.value = true
            error.value = null
            try {
                val result = if (currentMood.equals("All", ignoreCase = true)) {
                    repository.homeFeed(forceRefresh = true)
                } else {
                    repository.homeFeedForMood(currentMood, forceRefresh = true)
                }
                if (mood.value == currentMood) {
                    feed.value = result
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (feed.value == null) {
                    error.value = e.message ?: "Couldn't refresh Home right now."
                }
            } finally {
                refreshing.value = false
            }
        }
    }

    fun onSelectMood(selected: String) {
        if (mood.value == selected && !moodLoading.value) return
        mood.value = selected
        loadMood(selected, forceRefresh = false)
    }

    private fun loadMood(targetMood: String, forceRefresh: Boolean) {
        moodJob?.cancel()
        moodJob = viewModelScope.launch {
            moodLoading.value = true
            error.value = null
            try {
                val result = repository.homeFeedForMood(targetMood, forceRefresh)
                if (mood.value == targetMood) {
                    feed.value = result
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (mood.value == targetMood && feed.value == null) {
                    error.value = e.message ?: "Couldn't load $targetMood music."
                }
            } finally {
                if (mood.value == targetMood) {
                    moodLoading.value = false
                }
            }
        }
    }

    private fun load(forceRefresh: Boolean) {
        if (loading.value) return
        viewModelScope.launch {
            loading.value = true
            error.value = null
            try {
                feed.value = repository.homeFeed(forceRefresh)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (feed.value == null) error.value = e.message ?: "Couldn't load Home. Check your connection and try again."
            } finally {
                loading.value = false
            }
        }
    }

    private val localState = combine(
        repository.recentlyPlayed(),
        repository.likedSongs(),
        repository.continueListening(),
    ) { recents, liked, continuing ->
        Triple(
            recents,
            liked.map { it.id }.toSet(),
            continuing.map { ContinueListeningItemUi(it.song, it.progress) },
        )
    }

    private val remoteState = combine(feed, loading, error, mood, moodLoading) { f, l, e, m, ml ->
        RemoteHomeBundle(f, l, e, m, ml)
    }

    private val localAndRefreshState = combine(localState, refreshing) { local, isRef -> local to isRef }

    private data class RemoteHomeBundle(
        val feed: HomeFeed?,
        val loading: Boolean,
        val error: String?,
        val mood: String,
        val moodLoading: Boolean,
    )

    val uiState: StateFlow<HomeUiState> = combine(
        remoteState,
        localAndRefreshState,
    ) { remote, (local, isRef) ->
        val (recents, likedIds, continuing) = local
        val f = remote.feed
        val isLoading = remote.loading
        val loadError = remote.error
        val playlists = f?.playlists.orEmpty()
        val isConnectedSource = f?.source == RecommendationSource.YOUTUBE_MUSIC ||
            f?.source == RecommendationSource.YOUTUBE_MUSIC_CACHED
        // Guest mode enforces official-audio-only filtering; connected YouTube Music mode
        // preserves YouTube Music's own personalized recommendations verbatim.
        val officialRecents = recents.filter { SaturnMusicRepository.isOfficialAudioSong(it) }
        val hero = f?.heroSongs.orEmpty()
            .ifEmpty { if (isLoading && !isConnectedSource) officialRecents.take(12) else emptyList() }
        val quick = f?.quickPicks.orEmpty()
            .ifEmpty { if (isLoading && !isConnectedSource) officialRecents else emptyList() }
        val listenAgain = f?.listenAgain.orEmpty()
            .ifEmpty { if (!isConnectedSource) officialRecents.take(16) else emptyList() }
        val coversAndRemixes = f?.coversAndRemixes.orEmpty()
        val trendingSongs = f?.trendingSongs.orEmpty()
        val albumsForYou = f?.albumsForYou.orEmpty().ifEmpty { f?.albums.orEmpty() }
        val musicVideos = f?.musicVideos.orEmpty()
        val speedDial = (hero.take(10) + quick).distinctBy { it.id }.take(16)
        val timeBucket = brain?.currentTimeBucketLabel().orEmpty()
        val effectiveSource = f?.source ?: if (accountStore?.account?.value?.isSignedIn == true) {
            RecommendationSource.YOUTUBE_MUSIC
        } else {
            RecommendationSource.SATURN_GUEST
        }
        HomeUiState(
            selectedMood = remote.mood,
            isMoodLoading = remote.moodLoading,
            isRefreshing = isRef,
            userName = accountStore?.profile?.value?.name.orEmpty(),
            userAvatarUrl = accountStore?.account?.value?.avatarUrl,
            timeLabel = timeBucket,
            speedDialSongs = speedDial,
            heroSongs = hero,
            quickPicks = quick,
            listenAgain = listenAgain,
            coversAndRemixes = coversAndRemixes,
            trendingSongs = trendingSongs,
            albumsForYou = albumsForYou,
            musicVideos = musicVideos,
            likedSongIds = likedIds,
            continueListening = continuing,
            madeForYou = playlists.take(6).map { playlist ->
                EditorialMix(
                    id = playlist.id,
                    title = playlist.title,
                    subtitle = playlist.description.ifBlank { playlist.curator }.ifBlank { "Saturn playlist" },
                    artworkRes = R.drawable.art_cosmos,
                    songIds = playlist.songIds,
                    artworkUrl = playlist.artworkUrl,
                    trackCount = playlist.trackCount,
                )
            },
            heavyRotation = f?.albums.orEmpty(),
            artistMixes = f?.artists.orEmpty(),
            radio = playlists.drop(6).take(6).map { playlist ->
                RadioStation(
                    id = playlist.id,
                    title = playlist.title,
                    tagline = playlist.description.ifBlank { playlist.curator }.ifBlank { "Saturn mix" },
                    artworkRes = R.drawable.art_cosmos,
                    listeners = "Radio mix",
                    songIds = playlist.songIds,
                    artworkUrl = playlist.artworkUrl,
                )
            },
            recentlyPlayed = recents,
            isLoading = isLoading,
            error = loadError,
            recommendationSource = effectiveSource,
            sourceNotice = f?.notice,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState(isLoading = true))

    fun toggleLike(songId: String) {
        viewModelScope.launch { repository.toggleLike(songId) }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SaturnApplication
                HomeViewModel(
                    app.container.musicRepository,
                    app.container.recommendationBrain,
                    app.container.accountStore,
                )
            }
        }
    }
}
