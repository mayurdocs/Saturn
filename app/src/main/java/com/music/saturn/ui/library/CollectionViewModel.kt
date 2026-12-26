package com.music.saturn.ui.library

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.music.saturn.R
import com.music.saturn.SaturnApplication
import com.music.saturn.domain.model.Collection
import com.music.saturn.domain.repository.MusicRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class CollectionUiState(
    val collection: Collection? = null,
    val isLoading: Boolean = false,
    val error: String? = null,
)

class CollectionViewModel(
    private val repository: MusicRepository,
    private val type: String,
    private val id: String,
) : ViewModel() {

    private val staticState = MutableStateFlow(CollectionUiState(isLoading = true))
    val uiState: StateFlow<CollectionUiState>

    val likedIds: StateFlow<Set<String>> = repository.likedSongs()
        .map { songs -> songs.map { it.id }.toSet() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptySet())

    init {
        uiState = if (type == "liked") {
            repository.likedSongs()
                .map { songs -> CollectionUiState(collection = likedCollection(songs), isLoading = false) }
                .stateIn(
                    viewModelScope,
                    SharingStarted.WhileSubscribed(5_000),
                    CollectionUiState(collection = likedCollection(emptyList()), isLoading = true),
                )
        } else {
            load()
            staticState
        }
    }

    fun retry() {
        if (type != "liked") load()
    }

    private fun load() {
        viewModelScope.launch {
            staticState.value = CollectionUiState(isLoading = true)
            staticState.value = try {
                CollectionUiState(collection = repository.collection(type, id), isLoading = false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                CollectionUiState(error = e.message ?: "Couldn't load this collection right now.")
            }
        }
    }

    fun toggleLike(songId: String) {
        viewModelScope.launch { repository.toggleLike(songId) }
    }

    private fun likedCollection(songs: List<com.music.saturn.domain.model.Song>) = Collection(
        id = "liked",
        title = "Liked Songs",
        subtitle = if (songs.size == 1) "1 song" else "${songs.size} songs",
        description = "Every track you've hearted, in one place.",
        artworkRes = R.drawable.art_cosmos,
        songs = songs,
    )

    companion object {
        fun factory(type: String, id: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as SaturnApplication
                CollectionViewModel(app.container.musicRepository, type, id)
            }
        }
    }
}
