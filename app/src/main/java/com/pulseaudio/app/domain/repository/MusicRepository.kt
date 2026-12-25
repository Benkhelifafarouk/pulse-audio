package com.pulseaudio.app.domain.repository

import com.pulseaudio.app.domain.model.Track
import kotlinx.coroutines.flow.Flow

/**
 * A SAF document to import. [uri] is stored as a string so the domain layer stays free of
 * Android framework types. [displayName] is only a hint; the data layer resolves the real one.
 */
data class ImportSource(
    val uri: String,
    val displayName: String? = null,
    /** Relative subfolder path inside an imported folder tree, e.g. "Rock/Classics". */
    val folderPath: String? = null,
)

enum class DuplicatePolicy {
    /** Report duplicates to the caller without importing them, so the UI can ask skip/keep. */
    ASK,

    /** Skip files whose fingerprint already exists. */
    SKIP,

    /** Import the file even if the fingerprint already exists. */
    KEEP,
}

data class DuplicateCandidate(
    val sourceUri: String,
    val title: String,
    val artist: String,
    val existingTrackId: Long,
    val folderPath: String? = null,
)

enum class ImportFailureReason {
    UNREADABLE,
    COPY_FAILED,
    UNSUPPORTED,
}

data class ImportFailure(
    val sourceUri: String,
    val displayName: String,
    val reason: ImportFailureReason,
)

data class ImportReport(
    val imported: List<Track> = emptyList(),
    val skippedDuplicates: Int = 0,
    val duplicates: List<DuplicateCandidate> = emptyList(),
    val failed: List<ImportFailure> = emptyList(),
    val unsupportedIgnored: Int = 0,
) {
    val hasAnything: Boolean
        get() = imported.isNotEmpty() || skippedDuplicates > 0 || duplicates.isNotEmpty() || failed.isNotEmpty()
}

interface MusicRepository {
    val tracks: Flow<List<Track>>

    /**
     * Copies each supported source into app-private storage, extracts metadata and artwork,
     * and inserts it into Room. Never writes to MediaStore or shared storage.
     */
    suspend fun importSources(
        sources: List<ImportSource>,
        duplicatePolicy: DuplicatePolicy = DuplicatePolicy.ASK,
    ): ImportReport

    /** Recursively imports supported audio documents from a SAF folder tree. */
    suspend fun importTree(
        treeUri: String,
        duplicatePolicy: DuplicatePolicy = DuplicatePolicy.ASK,
    ): ImportReport

    /** Deletes the DB row, the private audio copy, and its private artwork copy. */
    suspend fun deleteTrack(trackId: Long): Boolean

    suspend fun setFavorite(trackId: Long, favorite: Boolean)

    /** Returns the new favorite state, or null if the track no longer exists. */
    suspend fun toggleFavorite(trackId: Long): Boolean?

    suspend fun recordPlay(trackId: Long, timestampMs: Long = System.currentTimeMillis())

    suspend fun getTrack(trackId: Long): Track?

    /**
     * Stores a per-track gain trim in dB (clamped to -24..0). It is applied on top of the
     * audio-safety session gain by the playback service.
     */
    suspend fun setTrackGain(trackId: Long, gainDb: Float)
}
