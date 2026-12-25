package com.pulseaudio.app.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackDao {

    @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE ASC, artist COLLATE NOCASE ASC, id ASC")
    fun observeAll(): Flow<List<TrackEntity>>

    @Query("SELECT * FROM tracks ORDER BY title COLLATE NOCASE ASC, artist COLLATE NOCASE ASC, id ASC")
    suspend fun getAll(): List<TrackEntity>

    @Query("SELECT * FROM tracks WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): TrackEntity?

    @Query("SELECT * FROM tracks WHERE fingerprint = :fingerprint ORDER BY id ASC LIMIT 1")
    suspend fun findByFingerprint(fingerprint: String): TrackEntity?

    @Query("SELECT * FROM tracks WHERE fileName = :fileName LIMIT 1")
    suspend fun findByFileName(fileName: String): TrackEntity?

    @Insert
    suspend fun insert(track: TrackEntity): Long

    @Update
    suspend fun update(track: TrackEntity)

    @Query("DELETE FROM tracks WHERE id = :id")
    suspend fun deleteById(id: Long): Int

    @Query("UPDATE tracks SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("UPDATE tracks SET playCount = playCount + 1, lastPlayedAt = :timestampMs WHERE id = :id")
    suspend fun recordPlay(id: Long, timestampMs: Long)

    @Query("UPDATE tracks SET gainDb = :gainDb WHERE id = :id")
    suspend fun setGain(id: Long, gainDb: Float)
}
