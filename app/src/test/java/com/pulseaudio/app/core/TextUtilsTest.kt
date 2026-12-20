package com.pulseaudio.app.core

import com.pulseaudio.app.core.util.TextUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TextUtilsTest {

    @Test
    fun cleanTitle_removesExtensionSeparatorsAndLeadingTrackNumber() {
        assertEquals("Midnight City (Live)", TextUtils.cleanTitleFromFileName("01 - Midnight_City (Live).mp3"))
        assertEquals("Song Name", TextUtils.cleanTitleFromFileName("Song.Name.flac"))
        assertEquals("track 05", TextUtils.cleanTitleFromFileName("track_05.ogg"))
        assertEquals("No Extension", TextUtils.cleanTitleFromFileName("No Extension"))
    }

    @Test
    fun cleanTitle_neverReturnsBlank() {
        assertEquals(".mp3", TextUtils.cleanTitleFromFileName(".mp3"))
        assertEquals("   ", TextUtils.cleanTitleFromFileName("   "))
    }

    @Test
    fun extensionOf_isCaseInsensitiveAndNullWhenMissing() {
        assertEquals("mp3", TextUtils.extensionOf("Song.MP3"))
        assertEquals("m4a", TextUtils.extensionOf("folder/Song.m4a"))
        assertNull(TextUtils.extensionOf("noextension"))
        assertNull(TextUtils.extensionOf("trailingdot."))
        assertNull(TextUtils.extensionOf(".hidden"))
    }

    @Test
    fun normalizeForMatch_stripsDiacriticsCaseAndPunctuation() {
        assertEquals("cafe deja vu", TextUtils.normalizeForMatch("  Café   Déjà-Vu!! "))
        assertEquals("song 2", TextUtils.normalizeForMatch("Song_2"))
        assertEquals("", TextUtils.normalizeForMatch("---"))
    }

    @Test
    fun normalizeForMatch_keepsNonLatinLetters() {
        assertEquals("مرحبا بالعالم", TextUtils.normalizeForMatch("مرحبًا، بالعالم!"))
        assertEquals("uber allen", TextUtils.normalizeForMatch("Über allen"))
    }

    @Test
    fun formatDuration_handlesMinutesHoursAndInvalidValues() {
        assertEquals("0:00", TextUtils.formatDuration(-5L))
        assertEquals("0:00", TextUtils.formatDuration(0L))
        assertEquals("0:59", TextUtils.formatDuration(59_000L))
        assertEquals("1:01", TextUtils.formatDuration(61_000L))
        assertEquals("1:00:00", TextUtils.formatDuration(3_600_000L))
        assertEquals("2:03:04", TextUtils.formatDuration(7_384_000L))
    }

    @Test
    fun formatDb_rendersWholeAndFractionalDecibels() {
        assertEquals("0 dB", TextUtils.formatDb(0f))
        assertEquals("-6 dB", TextUtils.formatDb(-6f))
        assertEquals("-12 dB", TextUtils.formatDb(-12f))
        assertEquals("-18 dB", TextUtils.formatDb(-18f))
        assertEquals("-1.5 dB", TextUtils.formatDb(-1.5f))
    }

    @Test
    fun formatBytes_usesBinaryUnits() {
        assertEquals("512 B", TextUtils.formatBytes(512L))
        assertEquals("1.0 KB", TextUtils.formatBytes(1024L))
        assertEquals("1.5 MB", TextUtils.formatBytes(1_572_864L))
        assertEquals("2.0 GB", TextUtils.formatBytes(2L * 1024 * 1024 * 1024))
    }
}
