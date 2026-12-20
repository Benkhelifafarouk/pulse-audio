package com.pulseaudio.app.ui.screens.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulseaudio.app.domain.model.Playlist
import com.pulseaudio.app.domain.model.Track
import com.pulseaudio.app.domain.repository.PlaylistRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PlaylistDetailUiState(
    val playlist: Playlist? = null,
    val tracks: List<Track> = emptyList(),
    val isLoaded: Boolean = false,
)

class PlaylistDetailViewModel(
    private val playlistId: Long,
    private val playlistRepository: PlaylistRepository,
) : ViewModel() {

    val uiState: StateFlow<PlaylistDetailUiState> = combine(
        playlistRepository.observePlaylist(playlistId),
        playlistRepository.observePlaylistTracks(playlistId),
    ) { playlist, tracks ->
        PlaylistDetailUiState(playlist = playlist, tracks = tracks, isLoaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlaylistDetailUiState())

    fun rename(name: String) {
        viewModelScope.launch {
            runCatching { playlistRepository.renamePlaylist(playlistId, name) }
        }
    }

    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            runCatching { playlistRepository.deletePlaylist(playlistId) }
            onDeleted()
        }
    }
}
