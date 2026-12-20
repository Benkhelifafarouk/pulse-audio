package com.pulseaudio.app.ui.screens.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulseaudio.app.audio.playback.PlaybackConnection
import com.pulseaudio.app.domain.model.Track
import com.pulseaudio.app.domain.playback.PlayerState
import com.pulseaudio.app.domain.playback.SleepTimerState
import com.pulseaudio.app.domain.repository.MusicRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class PlayerUiState(
    val player: PlayerState = PlayerState(),
    val sleepTimer: SleepTimerState = SleepTimerState(),
    val track: Track? = null,
    val queue: List<Track> = emptyList(),
)

class PlayerViewModel(
    connection: PlaybackConnection,
    musicRepository: MusicRepository,
) : ViewModel() {

    val uiState: StateFlow<PlayerUiState> = combine(
        connection.playerState,
        connection.sleepTimerState,
        musicRepository.tracks,
    ) { player, sleepTimer, tracks ->
        val byId = tracks.associateBy { it.id }
        PlayerUiState(
            player = player,
            sleepTimer = sleepTimer,
            track = player.currentTrackId?.let(byId::get),
            queue = player.queueTrackIds.mapNotNull(byId::get),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlayerUiState())
}
