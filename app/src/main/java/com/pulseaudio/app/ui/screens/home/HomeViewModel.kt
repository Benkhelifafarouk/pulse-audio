package com.pulseaudio.app.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulseaudio.app.core.AppConstants
import com.pulseaudio.app.domain.model.Playlist
import com.pulseaudio.app.domain.model.SmartPlaylist
import com.pulseaudio.app.domain.model.SmartPlaylistResolver
import com.pulseaudio.app.domain.model.Track
import com.pulseaudio.app.domain.repository.MusicRepository
import com.pulseaudio.app.domain.repository.PlaylistRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class HomeUiState(
    val tracks: List<Track> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val smartTracks: Map<SmartPlaylist, List<Track>> = emptyMap(),
    val recentlyAddedPreview: List<Track> = emptyList(),
) {
    val isEmpty: Boolean get() = tracks.isEmpty()
}

class HomeViewModel(
    musicRepository: MusicRepository,
    playlistRepository: PlaylistRepository,
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        musicRepository.tracks,
        playlistRepository.playlists,
    ) { tracks, playlists ->
        val smart = SmartPlaylist.entries.associateWith { bucket ->
            SmartPlaylistResolver.resolve(bucket, tracks, AppConstants.SMART_LIST_LIMIT)
        }
        HomeUiState(
            tracks = tracks,
            playlists = playlists,
            smartTracks = smart,
            recentlyAddedPreview = smart[SmartPlaylist.RECENTLY_ADDED].orEmpty().take(AppConstants.HOME_SONG_PREVIEW),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())
}
