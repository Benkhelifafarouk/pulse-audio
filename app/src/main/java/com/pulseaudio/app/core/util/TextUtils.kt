package com.pulseaudio.app.core.util

import java.text.Normalizer
import java.util.Locale

/**
 * Pure text helpers shared by import, search, and fingerprinting.
 */
object TextUtils {

    private val SEPARATORS = Regex("[_\\-.]+")
    private val WHITESPACE = Regex("\\s+")
    private val LEADING_TRACK_NUMBER = Regex("^\\s*\\d{1,3}\\s*[-.)]\\s*")
    private val COMBINING_MARKS = Regex("\\p{M}+")
    private val NON_ALPHANUMERIC = Regex("[^\\p{L}\\p{N}]+")

    /**
     * Turns "01 - Midnight_City (Live).mp3" into "Midnight City (Live)".
     * Never returns a blank string.
     */
    fun cleanTitleFromFileName(fileName: String): String {
        val withoutPath = fileName.substringAfterLast('/').substringAfterLast('\\')
        val withoutExtension = withoutPath.substringBeforeLast('.', withoutPath)
        val spaced = withoutExtension
            .replace(SEPARATORS, " ")
            .replace(WHITESPACE, " ")
            .trim()
        // Strip "01 - ", "02. " or "3) " before separators are collapsed, otherwise the hyphen
        // would already be gone and "99 Luftballons" would be at risk of being truncated.
        val withoutTrackNumber = withoutExtension
            .replace(LEADING_TRACK_NUMBER, "")
            .replace(SEPARATORS, " ")
            .replace(WHITESPACE, " ")
            .trim()
        return withoutTrackNumber.ifBlank { spaced }.ifBlank { fileName }
    }

    fun extensionOf(fileName: String): String? {
        val name = fileName.substringAfterLast('/').substringAfterLast('\\')
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || dot == name.lastIndex) return null
        return name.substring(dot + 1).lowercase(Locale.ROOT)
    }

    fun baseNameWithoutExtension(fileName: String): String {
        val name = fileName.substringAfterLast('/').substringAfterLast('\\')
        return name.substringBeforeLast('.', name)
    }

    /**
     * Lowercase, strip diacritics, collapse every run of punctuation/whitespace to one space.
     * Used for duplicate fingerprints and lenient search matching.
     */
    fun normalizeForMatch(value: String): String {
        val decomposed = Normalizer.normalize(value, Normalizer.Form.NFD)
        val withoutMarks = decomposed.replace(COMBINING_MARKS, "")
        val lower = withoutMarks.lowercase(Locale.ROOT)
        return lower.replace(NON_ALPHANUMERIC, " ").replace(WHITESPACE, " ").trim()
    }

    /** Formats milliseconds as m:ss or h:mm:ss. Non-positive values render as 0:00. */
    fun formatDuration(durationMs: Long): String {
        val totalSeconds = if (durationMs > 0) durationMs / 1000 else 0
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    /** Formats a duration as a short "m:ss" or "h:mm:ss" value for countdowns. */
    fun formatCountdown(remainingMs: Long): String = formatDuration(remainingMs.coerceAtLeast(0))

    /** Formats a dB trim value as "-12 dB", "-1.5 dB", or "0 dB". */
    fun formatDb(db: Float): String {
        val rounded = if (db == db.toInt().toFloat()) {
            db.toInt().toString()
        } else {
            String.format(Locale.US, "%.1f", db)
        }
        return "$rounded dB"
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unitIndex = -1
        while (value >= 1024.0 && unitIndex < units.lastIndex) {
            value /= 1024.0
            unitIndex++
        }
        return String.format(Locale.US, "%.1f %s", value, units[unitIndex])
    }
}
