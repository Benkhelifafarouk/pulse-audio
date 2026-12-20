package com.pulseaudio.app.data.metadata

import android.content.Context
import android.media.MediaMetadataRetriever
import android.media.MediaMetadataRetriever.METADATA_KEY_ALBUM
import android.media.MediaMetadataRetriever.METADATA_KEY_ALBUMARTIST
import android.media.MediaMetadataRetriever.METADATA_KEY_ARTIST
import android.media.MediaMetadataRetriever.METADATA_KEY_DURATION
import android.media.MediaMetadataRetriever.METADATA_KEY_TITLE
import android.media.MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER
import android.net.Uri

data class RawAudioMetadata(
    val title: String?,
    val artist: String?,
    val album: String?,
    val durationMs: Long,
    val artworkBytes: ByteArray?,
    val trackNumber: Int?,
    val extractionFailed: Boolean,
)

/**
 * Reads tags from a SAF URI with MediaMetadataRetriever. Every failure mode is converted
 * into nullable fields so a malformed file can still be imported with filename fallbacks.
 */
class MediaMetadataExtractor(private val context: Context) {

    fun extract(uri: Uri): RawAudioMetadata {
        var retriever: MediaMetadataRetriever? = null
        return try {
            retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, uri)

            val title = retriever.metadata(METADATA_KEY_TITLE)
            val artist = retriever.metadata(METADATA_KEY_ARTIST)
                ?: retriever.metadata(METADATA_KEY_ALBUMARTIST)
            val album = retriever.metadata(METADATA_KEY_ALBUM)
            val duration = retriever.metadata(METADATA_KEY_DURATION)?.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
            val trackNumber = retriever.metadata(METADATA_KEY_CD_TRACK_NUMBER)
                ?.substringBefore('/')
                ?.trim()
                ?.toIntOrNull()
                ?.takeIf { it > 0 }

            // A broken cover must never discard otherwise valid tags.
            val artwork = try {
                retriever.embeddedPicture
            } catch (_: Throwable) {
                null
            }

            RawAudioMetadata(
                title = title,
                artist = artist,
                album = album,
                durationMs = duration,
                artworkBytes = artwork,
                trackNumber = trackNumber,
                extractionFailed = false,
            )
        } catch (_: Throwable) {
            RawAudioMetadata(
                title = null,
                artist = null,
                album = null,
                durationMs = 0L,
                artworkBytes = null,
                trackNumber = null,
                extractionFailed = true,
            )
        } finally {
            try {
                retriever?.release()
            } catch (_: Throwable) {
                // Best-effort cleanup only.
            }
        }
    }

    private fun MediaMetadataRetriever.metadata(key: Int): String? =
        extractMetadata(key)?.trim()?.takeIf { it.isNotEmpty() }
}
