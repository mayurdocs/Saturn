package com.music.saturn.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.music.saturn.SaturnApplication
import com.music.saturn.backend.BitChordMusicRepository
import com.music.saturn.backend.SaturnRecommendationBrain
import com.music.saturn.data.sample.SampleCatalog
import com.music.saturn.domain.model.Album
import com.music.saturn.domain.model.Artist
import com.music.saturn.domain.model.Playlist
import com.music.saturn.domain.model.SearchCategory
import com.music.saturn.domain.model.Song
import com.music.saturn.domain.repository.MusicRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

enum class SearchFilter(val label: String) {
    SONGS("Songs"),
    ALBUMS("Albums"),
    PLAYLISTS("Playlists"),
    ARTISTS("Artists"),
    VIDEOS("Videos"),
}

data class SearchResults(
    val songs: List<Song> = emptyList(),
    val albums: List<Album> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val videos: List<Song> = emptyList(),
) {
    val isEmpty: Boolean
        get() = songs.isEmpty() && albums.isEmpty() && playlists.isEmpty() &&
            artists.isEmpty() && videos.isEmpty()

    fun hasItemsFor(filter: SearchFilter): Boolean = when (filter) {
        SearchFilter.SONGS -> songs.isNotEmpty()
        SearchFilter.ALBUMS -> albums.isNotEmpty()
        SearchFilter.PLAYLISTS -> playlists.isNotEmpty()
        SearchFilter.ARTISTS -> artists.isNotEmpty()
        SearchFilter.VIDEOS -> videos.isNotEmpty()
    }
}

data class SearchUiState(
    val query: String = "",
    val filter: SearchFilter = SearchFilter.SONGS,
    val recentSearches: List<String> = emptyList(),
    val suggestions: List<String> = emptyList(),
    val trendingSearches: List<String> = SampleCatalog.trendingSearches,
    val suggestedArtists: List<Artist> = emptyList(),
    val categories: List<SearchCategory> = SampleCatalog.searchCategories,
    val results: SearchResults = SearchResults(),
    val likedSongIds: Set<String> = emptySet(),
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasMoreSongs: Boolean = false,
    val loadMoreError: String? = null,
    val error: String? = null,
)

private data class CachedSearchPage(
    val results: SearchResults,
    val continuation: String?,
)

private data class SearchFetch(
    val results: SearchResults = SearchResults(),
    val continuation: String? = null,
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val loadMoreError: String? = null,
    val error: String? = null,
    val cacheKey: String = "",
)

@OptIn(FlowPreview::class)
class SearchViewModel(
    private val repository: MusicRepository,
    private val brain: SaturnRecommendationBrain? = null,
) : ViewModel() {

    private val query = MutableStateFlow("")
    private val filter = MutableStateFlow(SearchFilter.SONGS)
    private val fetch = MutableStateFlow(SearchFetch())
    private val suggestions = MutableStateFlow<List<String>>(emptyList())
    private val suggestedArtists = MutableStateFlow<List<Artist>>(emptyList())
    private val memoryCache = ConcurrentHashMap<String, CachedSearchPage>()
    private val suggestionsCache = ConcurrentHashMap<String, List<String>>()
    private var searchJob: Job? = null
    private var loadMoreJob: Job? = null
    private var suggestJob: Job? = null

    init {
        viewModelScope.launch {
            query.debounce(120).distinctUntilChanged().collectLatest { value ->
                runSearch(value, filter.value)
            }
        }
        viewModelScope.launch {
            query.debounce(60).distinctUntilChanged().collectLatest { value ->
                loadSuggestions(value)
            }
        }
        viewModelScope.launch {
            runCatching { repository.homeFeed() }.getOrNull()?.let { feed ->
                suggestedArtists.value = feed.artists.take(8)
            }
        }
    }

    private fun keyFor(trimmed: String, activeFilter: SearchFilter): String =
        "${trimmed.lowercase()}|${activeFilter.name}"

    private fun loadSuggestions(raw: String) {
        suggestJob?.cancel()
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            suggestions.value = emptyList()
            return
        }
        val key = trimmed.lowercase()
        suggestionsCache[key]?.let {
            suggestions.value = it
            return
        }
        suggestJob = viewModelScope.launch {
            val list = runCatching { repository.suggestions(trimmed) }.getOrDefault(emptyList())
                .filter { !it.equals(trimmed, ignoreCase = true) }
                .take(6)
            if (list.isNotEmpty()) suggestionsCache[key] = list
            if (query.value.trim().equals(trimmed, ignoreCase = true)) {
                suggestions.value = list
            }
        }
    }

    private fun runSearch(raw: String, activeFilter: SearchFilter) {
        searchJob?.cancel()
        loadMoreJob?.cancel()
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            fetch.value = SearchFetch()
            return
        }
        val cacheKey = keyFor(trimmed, activeFilter)
        memoryCache[cacheKey]?.let { cached ->
            fetch.value = SearchFetch(
                results = cached.results,
                continuation = cached.continuation,
                loading = false,
                cacheKey = cacheKey,
            )
            return
        }
        searchJob = viewModelScope.launch {
            fetch.value = SearchFetch(
                results = SearchResults(),
                continuation = null,
                loading = true,
                cacheKey = cacheKey,
            )
            fetch.value = try {
                val result = repository.searchByFilter(trimmed, activeFilter.name)
                val mapped = when (activeFilter) {
                    SearchFilter.SONGS -> {
                        val officialSongs = result.songs.filter { BitChordMusicRepository.isOfficialAudioSong(it) }
                        SearchResults(songs = officialSongs)
                    }
                    SearchFilter.ALBUMS -> SearchResults(albums = result.albums)
                    SearchFilter.PLAYLISTS -> SearchResults(playlists = result.playlists)
                    SearchFilter.ARTISTS -> SearchResults(artists = result.artists)
                    SearchFilter.VIDEOS -> SearchResults(videos = result.videos)
                }
                val nextCont = if (activeFilter == SearchFilter.SONGS) result.songsContinuation else null
                if (!mapped.isEmpty) {
                    memoryCache[cacheKey] = CachedSearchPage(mapped, nextCont)
                }
                SearchFetch(
                    results = mapped,
                    continuation = nextCont,
                    loading = false,
                    cacheKey = cacheKey,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                SearchFetch(
                    results = SearchResults(),
                    continuation = null,
                    error = e.message ?: "Search failed. Check your connection and try again.",
                    cacheKey = cacheKey,
                )
            }
        }
    }

    /** Loads the next page of official songs as the user scrolls near the bottom. */
    fun loadMoreSongs() {
        if (filter.value != SearchFilter.SONGS) return
        val current = fetch.value
        val activeQuery = query.value.trim()
        val expectedKey = keyFor(activeQuery, SearchFilter.SONGS)
        val token = current.continuation
        if (activeQuery.isEmpty() || token.isNullOrBlank() || current.loading || current.loadingMore) return
        if (current.cacheKey != expectedKey) return

        loadMoreJob?.cancel()
        loadMoreJob = viewModelScope.launch {
            fetch.value = fetch.value.copy(loadingMore = true, loadMoreError = null)
            try {
                val page = repository.searchSongsPage(token)
                if (!query.value.trim().equals(activeQuery, ignoreCase = true) ||
                    filter.value != SearchFilter.SONGS
                ) return@launch
                val incoming = page.songs.filter { BitChordMusicRepository.isOfficialAudioSong(it) }
                val merged = (fetch.value.results.songs + incoming).distinctBy { it.id }
                val nextToken = page.continuation?.takeIf { it != token }
                val newResults = SearchResults(songs = merged)
                memoryCache[expectedKey] = CachedSearchPage(newResults, nextToken)
                fetch.value = fetch.value.copy(
                    results = newResults,
                    continuation = nextToken,
                    loadingMore = false,
                    loadMoreError = null,
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                if (!query.value.trim().equals(activeQuery, ignoreCase = true)) return@launch
                fetch.value = fetch.value.copy(
                    loadingMore = false,
                    loadMoreError = e.message ?: "Couldn't load more songs.",
                )
            }
        }
    }

    fun retry() {
        val trimmed = query.value.trim()
        val activeFilter = filter.value
        memoryCache.remove(keyFor(trimmed, activeFilter))
        runSearch(query.value, activeFilter)
    }

    fun toggleLike(songId: String) {
        viewModelScope.launch { repository.toggleLike(songId) }
    }

    val uiState: StateFlow<SearchUiState> = combine(
        combine(query, filter, suggestions) { q, f, s -> Triple(q, f, s) },
        combine(repository.recentSearches(), repository.likedSongs()) { r, l ->
            r to l.map { it.id }.toSet()
        },
        fetch,
        suggestedArtists,
    ) { (currentQuery, currentFilter, liveSuggestions), (recents, likedIds), currentFetch, artists ->
        val trimmed = currentQuery.trim()
        val activeKey = if (trimmed.isNotEmpty()) keyFor(trimmed, currentFilter) else ""
        val cached = if (activeKey.isNotEmpty()) memoryCache[activeKey] else null
        val isMatchingFetch = currentFetch.cacheKey == activeKey
        val displayResults = when {
            cached != null -> cached.results
            isMatchingFetch -> currentFetch.results
            else -> SearchResults()
        }
        val activeContinuation = when {
            currentFilter != SearchFilter.SONGS -> null
            cached != null -> cached.continuation
            isMatchingFetch -> currentFetch.continuation
            else -> null
        }
        SearchUiState(
            query = currentQuery,
            filter = currentFilter,
            recentSearches = recents,
            suggestions = if (trimmed.isNotEmpty()) liveSuggestions else emptyList(),
            suggestedArtists = artists,
            results = if (trimmed.isNotEmpty()) displayResults else SearchResults(),
            likedSongIds = likedIds,
            isLoading = trimmed.isNotEmpty() && cached == null && (currentFetch.loading || !isMatchingFetch),
            isLoadingMore = trimmed.isNotEmpty() && currentFilter == SearchFilter.SONGS && isMatchingFetch && currentFetch.loadingMore,
            hasMoreSongs = trimmed.isNotEmpty() && currentFilter == SearchFilter.SONGS && !activeContinuation.isNullOrBlank(),
            loadMoreError = if (isMatchingFetch && currentFilter == SearchFilter.SONGS) currentFetch.loadMoreError else null,
            error = if (isMatchingFetch) currentFetch.error else null,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        SearchUiState(),
    )

    fun onQueryChange(value: String) {
        query.value = value
    }

    fun onFilterChange(value: SearchFilter) {
        if (filter.value == value) return
        filter.value = value
        if (query.value.isNotBlank()) {
            runSearch(query.value, value)
        }
    }

    fun commitSearch(value: String = query.value) {
        val trimmed = value.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch { repository.addSearch(trimmed) }
        if (value == query.value) runSearch(trimmed, filter.value)
    }

    fun onSearchSuggestionClick(value: String) {
        query.value = value
        commitSearch(value)
    }

    fun recordSongClick(song: Song) {
        brain?.recordSearchSongClick(query.value, song)
    }

    fun removeRecent(value: String) {
        viewModelScope.launch { repository.removeSearch(value) }
    }

    fun clearRecent() {
        viewModelScope.launch { repository.clearSearches() }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SaturnApplication
                SearchViewModel(app.container.musicRepository, app.container.recommendationBrain)
            }
        }
    }
}
