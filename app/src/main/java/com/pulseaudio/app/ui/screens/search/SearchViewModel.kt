package com.pulseaudio.app.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulseaudio.app.core.util.TextUtils
import com.pulseaudio.app.domain.model.Playlist
import com.pulseaudio.app.domain.model.Track
import com.pulseaudio.app.domain.repository.MusicRepository
import com.pulseaudio.app.domain.repository.PlaylistRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class SearchUiState(
    val query: String = "",
    val trackResults: List<Track> = emptyList(),
    val playlistResults: List<Playlist> = emptyList(),
    val hasLibrary: Boolean = false,
)

class SearchViewModel(
    musicRepository: MusicRepository,
    playlistRepository: PlaylistRepository,
) : ViewModel() {

    private val query = MutableStateFlow("")

    val uiState: StateFlow<SearchUiState> = combine(
        musicRepository.tracks,
        playlistRepository.playlists,
        query,
    ) { tracks, playlists, rawQuery ->
        val normalized = TextUtils.normalizeForMatch(rawQuery)
        if (normalized.isBlank()) {
            SearchUiState(query = rawQuery, hasLibrary = tracks.isNotEmpty())
        } else {
            SearchUiState(
                query = rawQuery,
                trackResults = tracks.filter { track ->
                    TextUtils.normalizeForMatch("${track.title} ${track.artist} ${track.album}")
                        .contains(normalized)
                },
                playlistResults = playlists.filter { playlist ->
                    TextUtils.normalizeForMatch(playlist.name).contains(normalized)
                },
                hasLibrary = tracks.isNotEmpty(),
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SearchUiState())

    fun setQuery(value: String) {
        query.value = value
    }
}
