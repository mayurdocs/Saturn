package com.music.saturn.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.music.saturn.SaturnApplication
import com.music.saturn.backend.LocalMusicStore
import com.music.saturn.backend.OfflineDownloadStore
import com.music.saturn.domain.model.Album
import com.music.saturn.domain.model.Artist
import com.music.saturn.domain.model.Playlist
import com.music.saturn.domain.model.Song
import com.music.saturn.domain.repository.MusicRepository
import com.music.saturn.provider.AccountSyncSummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryFilter(val label: String) {
    ALL("All"),
    PLAYLISTS("Playlists"),
    ALBUMS("Albums"),
    ARTISTS("Artists"),
    DOWNLOADS("Downloads"),
    LOCAL("Local"),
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
    val downloadedSongs: List<Song> = emptyList(),
    val downloadedBytes: Long = 0L,
    val downloadMaxBytes: Long = OfflineDownloadStore.DEFAULT_MAX_BYTES,
    val downloadingProgress: Map<String, Float> = emptyMap(),
    val localSongs: List<Song> = emptyList(),
    val hasLocalPermission: Boolean = false,
    val isScanningLocal: Boolean = false,
    val isSyncingAccount: Boolean = false,
    val syncMessage: String? = null,
    val filter: LibraryFilter = LibraryFilter.ALL,
    val sort: LibrarySort = LibrarySort.RECENT,
)

class LibraryViewModel(
    repository: MusicRepository,
    private val localMusicStore: LocalMusicStore,
    private val offlineDownloadStore: OfflineDownloadStore,
    private val syncAccount: suspend () -> AccountSyncSummary,
) : ViewModel() {

    private val filter = MutableStateFlow(LibraryFilter.ALL)
    private val sort = MutableStateFlow(LibrarySort.RECENT)
    private val isSyncingAccount = MutableStateFlow(false)
    private val syncMessage = MutableStateFlow<String?>(null)

    private val history = combine(
        repository.likedSongs(),
        repository.recentlyPlayed(),
    ) { liked, recents -> liked to recents }

    private val saved = combine(
        repository.savedPlaylists(),
        repository.savedAlbums(),
        repository.savedArtists(),
    ) { playlists, albums, artists -> Triple(playlists, albums, artists) }

    private val localState = combine(
        localMusicStore.songs,
        localMusicStore.hasPermission,
        localMusicStore.isScanning,
    ) { songs, hasPerm, scanning -> Triple(songs, hasPerm, scanning) }

    private val downloadsState = combine(
        offlineDownloadStore.songs,
        offlineDownloadStore.totalBytes,
        offlineDownloadStore.maxStorageBytes,
        offlineDownloadStore.progressById,
    ) { songs, bytes, maxBytes, progress -> DownloadTuple(songs, bytes, maxBytes, progress) }

    private val uiMeta = combine(
        filter,
        sort,
        isSyncingAccount,
        syncMessage,
    ) { activeFilter, activeSort, syncing, msg -> MetaTuple(activeFilter, activeSort, syncing, msg) }

    val uiState: StateFlow<LibraryUiState> = combine(
        history,
        saved,
        localState,
        downloadsState,
        uiMeta,
    ) { (liked, recents), (playlists, albums, artists), (locals, hasPerm, scanning), dl, meta ->
        LibraryUiState(
            likedSongs = liked,
            recentlyPlayed = recents,
            playlists = sortPlaylists(playlists, meta.sort),
            albums = sortAlbums(albums, meta.sort),
            artists = sortArtists(artists, meta.sort),
            downloadedSongs = sortSongs(dl.songs, meta.sort),
            downloadedBytes = dl.bytes,
            downloadMaxBytes = dl.maxBytes,
            downloadingProgress = dl.progress,
            localSongs = sortSongs(locals, meta.sort),
            hasLocalPermission = hasPerm,
            isScanningLocal = scanning,
            isSyncingAccount = meta.syncing,
            syncMessage = meta.message,
            filter = meta.filter,
            sort = meta.sort,
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        LibraryUiState(),
    )

    fun onFilterChange(value: LibraryFilter) {
        filter.value = value
        if (value == LibraryFilter.LOCAL) {
            localMusicStore.scanIfPermitted()
        }
    }

    fun onSortChange(value: LibrarySort) {
        sort.value = value
    }

    fun onRescanLocal() {
        localMusicStore.rescanNow()
    }

    fun onSyncAccount() {
        if (isSyncingAccount.value) return
        viewModelScope.launch {
            isSyncingAccount.value = true
            syncMessage.value = null
            val summary = runCatching { syncAccount() }.getOrNull()
            syncMessage.value = summary?.message ?: "Couldn't sync YouTube Music right now."
            isSyncingAccount.value = false
        }
    }

    fun onRemoveDownload(songId: String) = offlineDownloadStore.remove(songId)

    fun onClearDownloads() = offlineDownloadStore.clearAll()

    fun onSetDownloadLimit(limitBytes: Long) = offlineDownloadStore.setMaxStorageBytes(limitBytes)

    private fun sortSongs(items: List<Song>, sort: LibrarySort): List<Song> = when (sort) {
        LibrarySort.RECENT -> items
        LibrarySort.TITLE_ASC -> items.sortedBy { it.title.lowercase() }
        LibrarySort.TITLE_DESC -> items.sortedByDescending { it.title.lowercase() }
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

    private data class DownloadTuple(
        val songs: List<Song>,
        val bytes: Long,
        val maxBytes: Long,
        val progress: Map<String, Float>,
    )

    private data class MetaTuple(
        val filter: LibraryFilter,
        val sort: LibrarySort,
        val syncing: Boolean,
        val message: String?,
    )

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SaturnApplication
                LibraryViewModel(
                    repository = app.container.musicRepository,
                    localMusicStore = app.container.localMusicStore,
                    offlineDownloadStore = app.container.offlineDownloadStore,
                    syncAccount = app.container::syncAccountNow,
                )
            }
        }
    }
}
