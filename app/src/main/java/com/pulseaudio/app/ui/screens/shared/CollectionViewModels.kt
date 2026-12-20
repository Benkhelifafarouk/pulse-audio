package com.pulseaudio.app.ui.screens.shared

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulseaudio.app.domain.model.SmartPlaylist
import com.pulseaudio.app.domain.model.SmartPlaylistResolver
import com.pulseaudio.app.domain.model.Track
import com.pulseaudio.app.domain.repository.MusicRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

class SmartBucketViewModel(
    bucket: SmartPlaylist,
    musicRepository: MusicRepository,
) : ViewModel() {

    val tracks: StateFlow<List<Track>> = musicRepository.tracks
        .map { all -> SmartPlaylistResolver.resolve(bucket, all, limit = Int.MAX_VALUE) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
}

enum class GroupType(val key: String) {
    ALBUM("album"),
    ARTIST("artist"),
    FOLDER("folder");

    companion object {
        fun fromKey(key: String?): GroupType = entries.firstOrNull { it.key == key } ?: ALBUM
    }
}

data class GroupUiState(
    val title: String,
    val tracks: List<Track> = emptyList(),
    val albumArtist: String? = null,
    val albumCount: Int = 0,
    val artworkFileName: String? = null,
)

class GroupViewModel(
    private val type: GroupType,
    private val name: String,
    musicRepository: MusicRepository,
) : ViewModel() {

    val uiState: StateFlow<GroupUiState> = musicRepository.tracks
        .map { allTracks ->
            val matching = when (type) {
                GroupType.ALBUM -> allTracks
                    .filter { it.album == name }
                    .sortedWith(
                        compareBy<Track> { it.trackNumber ?: Int.MAX_VALUE }
                            .thenBy { it.title.lowercase() },
                    )

                GroupType.ARTIST -> allTracks
                    .filter { it.artist == name }
                    .sortedWith(
                        compareBy<Track> { it.album.lowercase() }
                            .thenBy { it.trackNumber ?: Int.MAX_VALUE }
                            .thenBy { it.title.lowercase() },
                    )

                GroupType.FOLDER -> allTracks
                    .filter { it.folderPath == name }
                    .sortedWith(
                        compareBy<Track> { it.trackNumber ?: Int.MAX_VALUE }
                            .thenBy { it.title.lowercase() },
                    )
            }
            val artists = matching.map { it.artist }.distinct()
            GroupUiState(
                title = name,
                tracks = matching,
                albumArtist = if (type == GroupType.ALBUM) artists.singleOrNull() else null,
                albumCount = matching.map { it.album }.distinct().size,
                artworkFileName = matching.firstNotNullOfOrNull { it.artworkFileName },
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), GroupUiState(title = name))
}
