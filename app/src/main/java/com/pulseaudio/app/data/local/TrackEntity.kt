package com.pulseaudio.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.pulseaudio.app.domain.model.Track

@Entity(
    tableName = "tracks",
    indices = [
        Index(value = ["fileName"], unique = true),
        Index(value = ["fingerprint"]),
        Index(value = ["dateAdded"]),
    ],
)
data class TrackEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val artist: String,
    val album: String,
    val folderPath: String? = null,
    val durationMs: Long,
    val fileName: String,
    val artworkFileName: String? = null,
    val fileSizeBytes: Long = 0L,
    val fingerprint: String = "",
    val dateAdded: Long = 0L,
    val trackNumber: Int? = null,
    val isFavorite: Boolean = false,
    val playCount: Int = 0,
    val lastPlayedAt: Long? = null,
    val missingMetadata: Boolean = false,
    /** Optional per-track gain trim in dB (<= 0). 0 means no extra trim. */
    val gainDb: Float = 0f,
)

fun TrackEntity.toDomain(): Track = Track(
    id = id,
    title = title,
    artist = artist,
    album = album,
    folderPath = folderPath,
    durationMs = durationMs,
    fileName = fileName,
    artworkFileName = artworkFileName,
    fileSizeBytes = fileSizeBytes,
    fingerprint = fingerprint,
    dateAdded = dateAdded,
    trackNumber = trackNumber,
    isFavorite = isFavorite,
    playCount = playCount,
    lastPlayedAt = lastPlayedAt,
    missingMetadata = missingMetadata,
    gainDb = gainDb,
)
