package com.pulseaudio.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface PlaylistDao {

    @Query(
        """
        SELECT playlists.*,
               (SELECT COUNT(*) FROM playlist_tracks WHERE playlist_tracks.playlistId = playlists.id) AS trackCount
        FROM playlists
        ORDER BY playlists.name COLLATE NOCASE ASC, playlists.id ASC
        """,
    )
    fun observeSummaries(): Flow<List<PlaylistSummaryEntity>>

    @Query(
        """
        SELECT playlists.*,
               (SELECT COUNT(*) FROM playlist_tracks WHERE playlist_tracks.playlistId = playlists.id) AS trackCount
        FROM playlists
        WHERE playlists.id = :playlistId
        LIMIT 1
        """,
    )
    fun observeSummary(playlistId: Long): Flow<PlaylistSummaryEntity?>

    @Query("SELECT * FROM playlists WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): PlaylistEntity?

    @Query(
        """
        SELECT tracks.* FROM tracks
        INNER JOIN playlist_tracks ON tracks.id = playlist_tracks.trackId
        WHERE playlist_tracks.playlistId = :playlistId
        ORDER BY playlist_tracks.position ASC, playlist_tracks.addedAt ASC
        """,
    )
    fun observeTracks(playlistId: Long): Flow<List<TrackEntity>>

    @Insert
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name, updatedAt = :updatedAt WHERE id = :playlistId")
    suspend fun rename(playlistId: Long, name: String, updatedAt: Long)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: Long): Int

    @Query("SELECT COALESCE(MAX(position), -1) + 1 FROM playlist_tracks WHERE playlistId = :playlistId")
    suspend fun nextPosition(playlistId: Long): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertPlaylistTrack(ref: PlaylistTrackEntity): Long

    @Query("UPDATE playlists SET updatedAt = :updatedAt WHERE id = :playlistId")
    suspend fun touch(playlistId: Long, updatedAt: Long)

    @Query("DELETE FROM playlist_tracks WHERE playlistId = :playlistId AND trackId = :trackId")
    suspend fun removeTrack(playlistId: Long, trackId: Long): Int
}
