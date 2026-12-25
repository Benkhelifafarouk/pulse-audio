package com.pulseaudio.app.data.repository

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.documentfile.provider.DocumentFile
import com.pulseaudio.app.R
import com.pulseaudio.app.core.AppConstants
import com.pulseaudio.app.core.util.TextUtils
import com.pulseaudio.app.data.local.TrackDao
import com.pulseaudio.app.data.local.TrackEntity
import com.pulseaudio.app.data.local.toDomain
import com.pulseaudio.app.data.metadata.MediaMetadataExtractor
import com.pulseaudio.app.data.metadata.RawAudioMetadata
import com.pulseaudio.app.data.metadata.TrackFingerprint
import com.pulseaudio.app.data.storage.PrivateStorageManager
import com.pulseaudio.app.domain.model.Track
import com.pulseaudio.app.domain.repository.DuplicateCandidate
import com.pulseaudio.app.domain.repository.DuplicatePolicy
import com.pulseaudio.app.domain.repository.ImportFailure
import com.pulseaudio.app.domain.repository.ImportFailureReason
import com.pulseaudio.app.domain.repository.ImportReport
import com.pulseaudio.app.domain.repository.ImportSource
import com.pulseaudio.app.domain.repository.MusicRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

/**
 * Offline music repository.
 *
 * Import pipeline for each SAF document:
 *  1. Resolve a display name, extension, size hint, and tags (MediaMetadataRetriever).
 *  2. Apply filename/localized fallbacks when tags are missing or unreadable.
 *  3. Compute the fingerprint and ask [TrackDao] whether the track already exists.
 *  4. Copy bytes into filesDir/music and optional artwork into filesDir/artwork.
 *  5. Re-check the fingerprint with the real copied size, then insert into Room.
 *
 * Nothing in this class writes to MediaStore or shared storage.
 */
class OfflineMusicRepository(
    context: Context,
    private val trackDao: TrackDao,
    private val storage: PrivateStorageManager,
    private val metadataExtractor: MediaMetadataExtractor,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : MusicRepository {

    private val appContext = context.applicationContext
    private val contentResolver = appContext.contentResolver
    private val unknownArtist = appContext.getString(R.string.unknown_artist)
    private val unknownAlbum = appContext.getString(R.string.unknown_album)

    override val tracks: Flow<List<Track>> =
        trackDao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun importSources(
        sources: List<ImportSource>,
        duplicatePolicy: DuplicatePolicy,
    ): ImportReport = withContext(ioDispatcher) {
        importSourcesInternal(sources, duplicatePolicy)
    }

    override suspend fun importTree(
        treeUri: String,
        duplicatePolicy: DuplicatePolicy,
    ): ImportReport = withContext(ioDispatcher) {
        val uri = runCatching { Uri.parse(treeUri) }.getOrNull()
        val root = uri?.let { runCatching { DocumentFile.fromTreeUri(appContext, it) }.getOrNull() }
        if (root == null || !root.exists() || !root.isDirectory) {
            return@withContext ImportReport(
                failed = listOf(ImportFailure(treeUri, treeUri, ImportFailureReason.UNREADABLE)),
            )
        }

        val sources = mutableListOf<ImportSource>()
        val pendingDirectories = ArrayDeque<PendingDirectory>()
        pendingDirectories.addLast(PendingDirectory(root, relativePath = ""))
        var visited = 0

        while (pendingDirectories.isNotEmpty() && visited < MAX_TREE_DOCUMENTS) {
            val pending = pendingDirectories.removeLast()
            val directory = pending.directory
            visited++
            val children = runCatching { directory.listFiles() }.getOrDefault(emptyArray())
            for (child in children) {
                if (child.isDirectory) {
                    val childName = child.name?.takeIf { it.isNotBlank() } ?: continue
                    val childPath = if (pending.relativePath.isEmpty()) {
                        childName
                    } else {
                        "${pending.relativePath}/$childName"
                    }
                    pendingDirectories.addLast(PendingDirectory(child, childPath))
                    continue
                }
                val name = child.name ?: continue
                val extension = TextUtils.extensionOf(name)
                if (extension != null && extension in AppConstants.SUPPORTED_AUDIO_EXTENSIONS) {
                    val documentUri = child.uri.toString()
                    sources += ImportSource(
                        uri = documentUri,
                        displayName = name,
                        folderPath = pending.relativePath.takeIf { it.isNotBlank() },
                    )
                }
            }
        }
        importSourcesInternal(sources, duplicatePolicy)
    }

    override suspend fun deleteTrack(trackId: Long): Boolean = withContext(ioDispatcher) {
        val entity = trackDao.getById(trackId) ?: return@withContext false
        // Remove the database row first so the library never lists a file we already deleted.
        trackDao.deleteById(trackId)
        storage.deleteAudio(entity.fileName)
        entity.artworkFileName?.let { storage.deleteArtwork(it) }
        true
    }

    override suspend fun setFavorite(trackId: Long, favorite: Boolean) = withContext(ioDispatcher) {
        trackDao.setFavorite(trackId, favorite)
    }

    override suspend fun toggleFavorite(trackId: Long): Boolean? = withContext(ioDispatcher) {
        val entity = trackDao.getById(trackId) ?: return@withContext null
        val newValue = !entity.isFavorite
        trackDao.setFavorite(trackId, newValue)
        newValue
    }

    override suspend fun recordPlay(trackId: Long, timestampMs: Long) = withContext(ioDispatcher) {
        trackDao.recordPlay(trackId, timestampMs)
    }

    override suspend fun getTrack(trackId: Long): Track? = withContext(ioDispatcher) {
        trackDao.getById(trackId)?.toDomain()
    }

    override suspend fun setTrackGain(trackId: Long, gainDb: Float) = withContext(ioDispatcher) {
        trackDao.setGain(trackId, gainDb.coerceIn(MIN_TRACK_GAIN_DB, 0f))
    }

    // ---------------------------------------------------------------------------------------
    // Import internals (always called on ioDispatcher)
    // ---------------------------------------------------------------------------------------

    private suspend fun importSourcesInternal(
        sources: List<ImportSource>,
        duplicatePolicy: DuplicatePolicy,
    ): ImportReport {
        val report = ImportReportBuilder()
        for (source in sources) {
            importOne(source, duplicatePolicy, report)
        }
        return report.build()
    }

    private suspend fun importOne(
        source: ImportSource,
        policy: DuplicatePolicy,
        report: ImportReportBuilder,
    ) {
        val uri = runCatching { Uri.parse(source.uri) }.getOrNull()
        if (uri == null) {
            report.failures += ImportFailure(source.uri, source.displayName ?: source.uri, ImportFailureReason.UNREADABLE)
            return
        }
        val displayName = resolveDisplayName(uri, source.displayName)
        val extension = resolveExtension(uri, displayName)
        if (extension == null) {
            report.unsupportedIgnored++
            return
        }

        val raw = metadataExtractor.extract(uri)
        val title = raw.title ?: TextUtils.cleanTitleFromFileName(displayName)
        val artist = raw.artist ?: unknownArtist
        val folderPath = source.folderPath?.trim()?.takeIf { it.isNotBlank() }
        val folderName = folderPath?.substringAfterLast('/')?.trim()?.takeIf { it.isNotBlank() }
        // Subfolder grouping: when a file has no album tag, its relative subfolder becomes the album.
        val album = raw.album ?: folderName ?: unknownAlbum
        val canonicalArtist = raw.artist.orEmpty()
        val sizeHint = resolveSizeHint(uri)

        val fingerprintBeforeCopy = TrackFingerprint.compute(title, canonicalArtist, raw.durationMs, sizeHint)
        val existingBeforeCopy = trackDao.findByFingerprint(fingerprintBeforeCopy)
        if (existingBeforeCopy != null) {
            recordDuplicate(report, policy, source, title, artist, existingBeforeCopy.id, folderPath)
            if (policy != DuplicatePolicy.KEEP) return
        }

        val copiedFile = storage.copyIntoSecureStorage(uri, extension)
        if (copiedFile == null) {
            report.failures += ImportFailure(source.uri, displayName, ImportFailureReason.COPY_FAILED)
            return
        }

        val actualSize = copiedFile.length()
        val fingerprint = if (actualSize == sizeHint) {
            fingerprintBeforeCopy
        } else {
            TrackFingerprint.compute(title, canonicalArtist, raw.durationMs, actualSize)
        }

        // The provider may not expose SIZE up front. Re-check with the real byte count before insert.
        if (fingerprint != fingerprintBeforeCopy && policy != DuplicatePolicy.KEEP) {
            val existingAfterCopy = trackDao.findByFingerprint(fingerprint)
            if (existingAfterCopy != null) {
                copiedFile.delete()
                recordDuplicate(report, policy, source, title, artist, existingAfterCopy.id, folderPath)
                return
            }
        }

        val artworkFileName = raw.artworkBytes?.let { storage.saveArtwork(it) }
        val entity = TrackEntity(
            title = title,
            artist = artist,
            album = album,
            folderPath = folderPath,
            durationMs = raw.durationMs,
            fileName = copiedFile.name,
            artworkFileName = artworkFileName,
            fileSizeBytes = actualSize,
            fingerprint = fingerprint,
            dateAdded = System.currentTimeMillis(),
            trackNumber = raw.trackNumber,
            missingMetadata = raw.isMissingCoreMetadata(),
        )
        try {
            val id = trackDao.insert(entity)
            report.imported += entity.copy(id = id).toDomain()
        } catch (_: Exception) {
            copiedFile.delete()
            storage.deleteArtwork(artworkFileName)
            report.failures += ImportFailure(source.uri, displayName, ImportFailureReason.COPY_FAILED)
        }
    }

    private fun RawAudioMetadata.isMissingCoreMetadata(): Boolean =
        extractionFailed || title == null || artist == null

    private fun recordDuplicate(
        report: ImportReportBuilder,
        policy: DuplicatePolicy,
        source: ImportSource,
        title: String,
        artist: String,
        existingTrackId: Long,
        folderPath: String? = null,
    ) {
        when (policy) {
            DuplicatePolicy.ASK -> report.duplicates += DuplicateCandidate(
                sourceUri = source.uri,
                title = title,
                artist = artist,
                existingTrackId = existingTrackId,
                folderPath = folderPath,
            )

            DuplicatePolicy.SKIP -> report.skippedDuplicates++
            DuplicatePolicy.KEEP -> Unit
        }
    }

    private fun resolveDisplayName(uri: Uri, hint: String?): String {
        hint?.takeIf { it.isNotBlank() }?.let { return it }
        if (uri.scheme == "content") {
            runCatching {
                contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (index >= 0 && !cursor.isNull(index)) {
                            cursor.getString(index)?.takeIf { it.isNotBlank() }?.let { return it }
                        }
                    }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() } ?: "audio"
    }

    private fun resolveExtension(uri: Uri, displayName: String): String? {
        val fromName = TextUtils.extensionOf(displayName)
        if (fromName != null) {
            return fromName.takeIf { it in AppConstants.SUPPORTED_AUDIO_EXTENSIONS }
        }
        val mime = runCatching { contentResolver.getType(uri) }.getOrNull()?.lowercase() ?: return null
        return when (mime) {
            "audio/mpeg", "audio/mp3" -> "mp3"
            "audio/mp4", "audio/m4a", "audio/x-m4a" -> "m4a"
            "audio/ogg", "application/ogg" -> "ogg"
            "audio/flac", "audio/x-flac" -> "flac"
            "audio/wav", "audio/x-wav", "audio/wave", "audio/vnd.wave" -> "wav"
            else -> null
        }
    }

    private fun resolveSizeHint(uri: Uri): Long {
        if (uri.scheme == "content") {
            runCatching {
                contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (index >= 0 && !cursor.isNull(index)) {
                            val size = cursor.getLong(index)
                            if (size >= 0L) return size
                        }
                    }
                }
            }
            runCatching {
                contentResolver.openAssetFileDescriptor(uri, "r")?.use { descriptor ->
                    if (descriptor.length >= 0L) return descriptor.length
                }
            }
        }
        return 0L
    }

    private class ImportReportBuilder {
        val imported = mutableListOf<Track>()
        var skippedDuplicates = 0
        val duplicates = mutableListOf<DuplicateCandidate>()
        val failures = mutableListOf<ImportFailure>()
        var unsupportedIgnored = 0

        fun build(): ImportReport = ImportReport(
            imported = imported.toList(),
            skippedDuplicates = skippedDuplicates,
            duplicates = duplicates.toList(),
            failed = failures.toList(),
            unsupportedIgnored = unsupportedIgnored,
        )
    }

    private data class PendingDirectory(
        val directory: DocumentFile,
        val relativePath: String,
    )

    private companion object {
        const val MAX_TREE_DOCUMENTS = 5_000
        const val MIN_TRACK_GAIN_DB = -24f
    }
}
