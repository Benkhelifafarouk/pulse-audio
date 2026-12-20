package com.pulseaudio.app.domain.repository

import com.pulseaudio.app.domain.model.Playlist
import com.pulseaudio.app.domain.model.Track
import kotlinx.coroutines.flow.Flow

interface PlaylistRepository {
    val playlists: Flow<List<Playlist>>

    fun observePlaylist(playlistId: Long): Flow<Playlist?>

    fun observePlaylistTracks(playlistId: Long): Flow<List<Track>>

    suspend fun createPlaylist(name: String): Long

    suspend fun renamePlaylist(playlistId: Long, name: String)

    suspend fun deletePlaylist(playlistId: Long)

    /** Returns false when the track was already in the playlist or either id is missing. */
    suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long): Boolean

    suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long)
}
