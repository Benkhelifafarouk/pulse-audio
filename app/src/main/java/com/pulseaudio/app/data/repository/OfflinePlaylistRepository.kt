package com.pulseaudio.app.data.repository

import com.pulseaudio.app.data.local.PlaylistDao
import com.pulseaudio.app.data.local.PlaylistEntity
import com.pulseaudio.app.data.local.PlaylistTrackEntity
import com.pulseaudio.app.data.local.TrackDao
import com.pulseaudio.app.data.local.toDomain
import com.pulseaudio.app.domain.model.Playlist
import com.pulseaudio.app.domain.model.Track
import com.pulseaudio.app.domain.repository.PlaylistRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

class OfflinePlaylistRepository(
    private val playlistDao: PlaylistDao,
    private val trackDao: TrackDao,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : PlaylistRepository {

    override val playlists: Flow<List<Playlist>> =
        playlistDao.observeSummaries().map { summaries -> summaries.map { it.toDomain() } }

    override fun observePlaylist(playlistId: Long): Flow<Playlist?> =
        playlistDao.observeSummary(playlistId).map { it?.toDomain() }

    override fun observePlaylistTracks(playlistId: Long): Flow<List<Track>> =
        playlistDao.observeTracks(playlistId).map { entities -> entities.map { it.toDomain() } }

    override suspend fun createPlaylist(name: String): Long = withContext(ioDispatcher) {
        val cleanName = requirePlaylistName(name)
        val now = System.currentTimeMillis()
        playlistDao.insertPlaylist(PlaylistEntity(name = cleanName, createdAt = now, updatedAt = now))
    }

    override suspend fun renamePlaylist(playlistId: Long, name: String) = withContext(ioDispatcher) {
        val cleanName = requirePlaylistName(name)
        playlistDao.rename(playlistId, cleanName, System.currentTimeMillis())
    }

    override suspend fun deletePlaylist(playlistId: Long) {
        withContext(ioDispatcher) {
            playlistDao.deletePlaylist(playlistId)
        }
    }

    override suspend fun addTrackToPlaylist(playlistId: Long, trackId: Long): Boolean = withContext(ioDispatcher) {
        if (playlistDao.getById(playlistId) == null) return@withContext false
        if (trackDao.getById(trackId) == null) return@withContext false
        val position = playlistDao.nextPosition(playlistId)
        val rowId = playlistDao.insertPlaylistTrack(
            PlaylistTrackEntity(
                playlistId = playlistId,
                trackId = trackId,
                position = position,
                addedAt = System.currentTimeMillis(),
            ),
        )
        if (rowId != -1L) {
            playlistDao.touch(playlistId, System.currentTimeMillis())
            true
        } else {
            false
        }
    }

    override suspend fun removeTrackFromPlaylist(playlistId: Long, trackId: Long) = withContext(ioDispatcher) {
        val removed = playlistDao.removeTrack(playlistId, trackId)
        if (removed > 0) playlistDao.touch(playlistId, System.currentTimeMillis())
    }

    private fun requirePlaylistName(name: String): String {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "Playlist name must not be blank" }
        return clean.take(MAX_PLAYLIST_NAME_LENGTH)
    }

    private companion object {
        const val MAX_PLAYLIST_NAME_LENGTH = 80
    }
}
