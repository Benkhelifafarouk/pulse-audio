package com.pulseaudio.app.data.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.pulseaudio.app.core.AppConstants
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Owns every audio and artwork byte written by Pulse Audio.
 *
 * Files live under context.filesDir/music and context.filesDir/artwork, which are private to
 * the app. This class never touches MediaStore, the public Music/ folder, or external storage.
 */
class PrivateStorageManager(context: Context) {

    private val appContext = context.applicationContext

    val musicDir: File
        get() = File(appContext.filesDir, AppConstants.MUSIC_DIR).also { it.mkdirs() }

    val artworkDir: File
        get() = File(appContext.filesDir, AppConstants.ARTWORK_DIR).also { it.mkdirs() }

    fun audioFile(fileName: String): File =
        requireNotNull(resolveSafely(musicDir, fileName)) { "Invalid audio file name" }

    fun artworkFile(fileName: String): File? = resolveSafely(artworkDir, fileName)

    fun audioExists(fileName: String): Boolean = resolveSafely(musicDir, fileName)?.isFile == true

    fun artworkExists(fileName: String?): Boolean =
        fileName != null && resolveSafely(artworkDir, fileName)?.isFile == true

    fun audioUri(fileName: String): Uri = Uri.fromFile(audioFile(fileName))

    fun artworkUri(fileName: String?): Uri? {
        val file = fileName?.let { resolveSafely(artworkDir, it) } ?: return null
        return if (file.isFile) Uri.fromFile(file) else null
    }

    fun newAudioFileName(extension: String): String = "${UUID.randomUUID()}.$extension"

    fun newArtworkFileName(): String = "${UUID.randomUUID()}.jpg"

    /**
     * Streams a SAF document into a private .part file, then atomically renames it.
     * Returns the final private file, or null if the source could not be read/copied.
     */
    fun copyIntoSecureStorage(sourceUri: Uri, extension: String): File? {
        val target = File(musicDir, newAudioFileName(extension))
        val temp = File(musicDir, "${target.name}.part")
        return try {
            val input = appContext.contentResolver.openInputStream(sourceUri) ?: return null
            input.use { source ->
                FileOutputStream(temp).use { destination ->
                    source.copyTo(destination, DEFAULT_BUFFER_SIZE * 8)
                    destination.fd.sync()
                }
            }
            if (temp.length() <= 0L) {
                temp.delete()
                return null
            }
            if (!temp.renameTo(target)) {
                temp.delete()
                return null
            }
            target
        } catch (_: Exception) {
            temp.delete()
            null
        }
    }

    /**
     * Decodes embedded artwork, downsamples it to at most [AppConstants.MAX_ARTWORK_PX] on its
     * longest edge, and stores a compact JPEG. Returns the generated file name or null when
     * the picture is corrupt/undecodable.
     */
    fun saveArtwork(encoded: ByteArray): String? {
        if (encoded.isEmpty()) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(encoded, 0, encoded.size, bounds)
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

            var sampleSize = 1
            while (max(bounds.outWidth, bounds.outHeight) / sampleSize > AppConstants.MAX_ARTWORK_PX * 2) {
                sampleSize *= 2
            }
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(encoded, 0, encoded.size, decodeOptions)
                ?: return null

            val longest = max(decoded.width, decoded.height)
            val scaled = if (longest > AppConstants.MAX_ARTWORK_PX) {
                val ratio = AppConstants.MAX_ARTWORK_PX.toFloat() / longest.toFloat()
                Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * ratio).roundToInt().coerceAtLeast(1),
                    (decoded.height * ratio).roundToInt().coerceAtLeast(1),
                    true,
                ).also { if (it !== decoded) decoded.recycle() }
            } else {
                decoded
            }

            val fileName = newArtworkFileName()
            val target = File(artworkDir, fileName)
            FileOutputStream(target).use { output ->
                if (!scaled.compress(Bitmap.CompressFormat.JPEG, AppConstants.ARTWORK_JPEG_QUALITY, output)) {
                    output.close()
                    target.delete()
                    scaled.recycle()
                    return null
                }
            }
            scaled.recycle()
            fileName
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    fun deleteAudio(fileName: String): Boolean {
        val file = resolveSafely(musicDir, fileName) ?: return false
        return !file.exists() || file.delete()
    }

    fun deleteArtwork(fileName: String?): Boolean {
        val file = fileName?.let { resolveSafely(artworkDir, it) } ?: return false
        return !file.exists() || file.delete()
    }

    /** Total bytes used by audio and artwork in private storage. */
    fun totalUsageBytes(): Long {
        fun sizeOf(dir: File): Long = dir.listFiles()?.sumOf { it.length() } ?: 0L
        return sizeOf(musicDir) + sizeOf(artworkDir)
    }

    private fun resolveSafely(directory: File, name: String): File? {
        if (name.isBlank() || name.contains('/') || name.contains('\\') || name.contains("..")) {
            return null
        }
        return try {
            val dir = directory.canonicalFile
            val candidate = File(dir, name).canonicalFile
            if (candidate.parentFile == dir) candidate else null
        } catch (_: Exception) {
            null
        }
    }
}
