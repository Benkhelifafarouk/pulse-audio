package com.pulseaudio.app.data.metadata

import com.pulseaudio.app.core.util.TextUtils
import java.security.MessageDigest

/**
 * Lightweight duplicate detector: normalized title + normalized artist + duration + file size,
 * hashed with SHA-256. No audio decoding or acoustic fingerprinting is needed.
 */
object TrackFingerprint {

    fun compute(
        title: String,
        artist: String,
        durationMs: Long,
        fileSizeBytes: Long,
    ): String {
        val payload = buildString {
            append(TextUtils.normalizeForMatch(title))
            append('|')
            append(TextUtils.normalizeForMatch(artist))
            append('|')
            append(durationMs.coerceAtLeast(0L))
            append('|')
            append(fileSizeBytes.coerceAtLeast(0L))
        }
        return sha256(payload)
    }

    private fun sha256(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            digest.forEach { byte ->
                val valueByte = byte.toInt() and 0xFF
                append(HEX[valueByte ushr 4])
                append(HEX[valueByte and 0x0F])
            }
        }
    }

    private const val HEX = "0123456789abcdef"
}
