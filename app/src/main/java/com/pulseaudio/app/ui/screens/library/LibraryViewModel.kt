package com.pulseaudio.app.ui.screens.library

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

enum class LibraryTab(val key: String) {
    SONGS("songs"),
    ALBUMS("albums"),
    ARTISTS("artists"),
    FOLDERS("folders"),
    PLAYLISTS("playlists");

    companion object {
        fun fromKey(key: String?): LibraryTab = entries.firstOrNull { it.key == key } ?: SONGS
    }
}

data class AlbumGroup(
    val name: String,
    /** Null when the album contains tracks by multiple artists. */
    val artist: String?,
    val tracks: List<Track>,
    val artworkFileName: String?,
)

data class ArtistGroup(
    val name: String,
    val tracks: List<Track>,
    val albumCount: Int,
    val artworkFileName: String?,
)

data class FolderGroup(
    /** Relative subfolder path as imported, e.g. "Rock/Classics". */
    val path: String,
    val tracks: List<Track>,
    val artworkFileName: String?,
) {
    val displayName: String get() = path.substringAfterLast('/')
}

data class LibraryUiState(
    val tab: LibraryTab = LibraryTab.SONGS,
    val query: String = "",
    val allTracks: List<Track> = emptyList(),
    val songs: List<Track> = emptyList(),
    val albums: List<AlbumGroup> = emptyList(),
    val artists: List<ArtistGroup> = emptyList(),
    val folders: List<FolderGroup> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
)

class LibraryViewModel(
    musicRepository: MusicRepository,
    playlistRepository: PlaylistRepository,
) : ViewModel() {

    private val selectedTab = MutableStateFlow(LibraryTab.SONGS)
    private val query = MutableStateFlow("")

    val uiState: StateFlow<LibraryUiState> = combine(
        musicRepository.tracks,
        playlistRepository.playlists,
        selectedTab,
        query,
    ) { tracks, playlists, tab, rawQuery ->
        val normalizedQuery = TextUtils.normalizeForMatch(rawQuery)
        val filteredSongs = if (normalizedQuery.isBlank()) {
            tracks
        } else {
            tracks.filter { track ->
                TextUtils.normalizeForMatch("${track.title} ${track.artist} ${track.album}")
                    .contains(normalizedQuery)
            }
        }
        LibraryUiState(
            tab = tab,
            query = rawQuery,
            allTracks = tracks,
            songs = filteredSongs,
            albums = buildAlbums(tracks),
            artists = buildArtists(tracks),
            folders = buildFolders(tracks),
            playlists = playlists,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    fun selectTab(tab: LibraryTab) {
        selectedTab.value = tab
    }

    fun setQuery(value: String) {
        query.value = value
    }

    private fun buildAlbums(tracks: List<Track>): List<AlbumGroup> {
        return tracks.groupBy { it.album }
            .map { (albumName, albumTracks) ->
                val artists = albumTracks.map { it.artist }.distinct()
                AlbumGroup(
                    name = albumName,
                    artist = artists.singleOrNull(),
                    tracks = albumTracks.sortedWith(
                        compareBy<Track> { it.trackNumber ?: Int.MAX_VALUE }
                            .thenBy { it.title.lowercase() },
                    ),
                    artworkFileName = albumTracks.firstNotNullOfOrNull { it.artworkFileName },
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    private fun buildFolders(tracks: List<Track>): List<FolderGroup> {
        return tracks
            .filter { !it.folderPath.isNullOrBlank() }
            .groupBy { it.folderPath.orEmpty() }
            .map { (path, folderTracks) ->
                FolderGroup(
                    path = path,
                    tracks = folderTracks.sortedWith(
                        compareBy<Track> { it.trackNumber ?: Int.MAX_VALUE }
                            .thenBy { it.title.lowercase() },
                    ),
                    artworkFileName = folderTracks.firstNotNullOfOrNull { it.artworkFileName },
                )
            }
            .sortedBy { it.path.lowercase() }
    }

    private fun buildArtists(tracks: List<Track>): List<ArtistGroup> {
        return tracks.groupBy { it.artist }
            .map { (artistName, artistTracks) ->
                ArtistGroup(
                    name = artistName,
                    tracks = artistTracks.sortedWith(
                        compareBy<Track> { it.album.lowercase() }
                            .thenBy { it.trackNumber ?: Int.MAX_VALUE }
                            .thenBy { it.title.lowercase() },
                    ),
                    albumCount = artistTracks.map { it.album }.distinct().size,
                    artworkFileName = artistTracks.firstNotNullOfOrNull { it.artworkFileName },
                )
            }
            .sortedBy { it.name.lowercase() }
    }
}
