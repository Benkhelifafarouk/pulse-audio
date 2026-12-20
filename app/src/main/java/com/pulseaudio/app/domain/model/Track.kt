package com.pulseaudio.app.domain.model

/**
 * A track owned by Pulse Audio. [fileName] is relative to the app-private music directory
 * and [artworkFileName] is relative to the app-private artwork directory, so the database
 * never leaks absolute storage paths.
 */
data class Track(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    /** Relative subfolder path inside an imported SAF tree (null for single-file imports). */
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
) {
    val hasArtwork: Boolean get() = artworkFileName != null
    val isPlayable: Boolean get() = durationMs > 0L
}
