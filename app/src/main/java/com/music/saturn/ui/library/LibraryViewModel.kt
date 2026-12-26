package com.music.saturn.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.music.saturn.SaturnApplication
import com.music.saturn.domain.model.Album
import com.music.saturn.domain.model.Artist
import com.music.saturn.domain.model.Playlist
import com.music.saturn.domain.model.Song
import com.music.saturn.domain.repository.MusicRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

enum class LibraryFilter(val label: String) {
    ALL("All"),
    PLAYLISTS("Playlists"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
}

enum class LibrarySort(val label: String) {
    RECENT("Recently added"),
    TITLE_ASC("Title A–Z"),
    TITLE_DESC("Title Z–A"),
}

data class LibraryUiState(
    val likedSongs: List<Song> = emptyList(),
    val recentlyPlayed: List<Song> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val albums: List<Album> = emptyList(),
    val artists: List<Artist> = emptyList(),
    val filter: LibraryFilter = LibraryFilter.ALL,
    val sort: LibrarySort = LibrarySort.RECENT,
)

class LibraryViewModel(
    repository: MusicRepository,
) : ViewModel() {

    private val filter = MutableStateFlow(LibraryFilter.ALL)
    private val sort = MutableStateFlow(LibrarySort.RECENT)

    private val history = combine(
        repository.likedSongs(),
        repository.recentlyPlayed(),
    ) { liked, recents -> liked to recents }

    private val saved = combine(
        repository.savedPlaylists(),
        repository.savedAlbums(),
        repository.savedArtists(),
    ) { playlists, albums, artists -> Triple(playlists, albums, artists) }

    val uiState: StateFlow<LibraryUiState> = combine(
        history,
        saved,
        filter,
        sort,
    ) { (liked, recents), (playlists, albums, artists), activeFilter, activeSort ->
        LibraryUiState(
            likedSongs = liked,
            recentlyPlayed = recents,
            playlists = sortPlaylists(playlists, activeSort),
            albums = sortAlbums(albums, activeSort),
            artists = sortArtists(artists, activeSort),
            filter = activeFilter,
            sort = activeSort,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        LibraryUiState(),
    )

    fun onFilterChange(value: LibraryFilter) {
        filter.value = value
    }

    fun onSortChange(value: LibrarySort) {
        sort.value = value
    }

    private fun sortPlaylists(items: List<Playlist>, sort: LibrarySort): List<Playlist> = when (sort) {
        LibrarySort.RECENT -> items
        LibrarySort.TITLE_ASC -> items.sortedBy { it.title.lowercase() }
        LibrarySort.TITLE_DESC -> items.sortedByDescending { it.title.lowercase() }
    }

    private fun sortAlbums(items: List<Album>, sort: LibrarySort): List<Album> = when (sort) {
        LibrarySort.RECENT -> items
        LibrarySort.TITLE_ASC -> items.sortedBy { it.title.lowercase() }
        LibrarySort.TITLE_DESC -> items.sortedByDescending { it.title.lowercase() }
    }

    private fun sortArtists(items: List<Artist>, sort: LibrarySort): List<Artist> = when (sort) {
        LibrarySort.RECENT -> items
        LibrarySort.TITLE_ASC -> items.sortedBy { it.name.lowercase() }
        LibrarySort.TITLE_DESC -> items.sortedByDescending { it.name.lowercase() }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SaturnApplication
                LibraryViewModel(app.container.musicRepository)
            }
        }
    }
}
