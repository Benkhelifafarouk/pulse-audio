package com.pulseaudio.app.data

import com.pulseaudio.app.data.metadata.TrackFingerprint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackFingerprintTest {

    @Test
    fun fingerprint_isStableAcrossCasePunctuationAndDiacritics() {
        val first = TrackFingerprint.compute("Café Song!", "The Artist", 201_000L, 4_200_000L)
        val second = TrackFingerprint.compute("  cafe   song ", "the-artist", 201_000L, 4_200_000L)
        assertEquals(first, second)
    }

    @Test
    fun fingerprint_changesWithDurationOrSize() {
        val base = TrackFingerprint.compute("Title", "Artist", 100_000L, 1_000L)
        assertNotEquals(base, TrackFingerprint.compute("Title", "Artist", 101_000L, 1_000L))
        assertNotEquals(base, TrackFingerprint.compute("Title", "Artist", 100_000L, 1_001L))
        assertNotEquals(base, TrackFingerprint.compute("Title", "Artist", 100_000L, 1_000L).dropLast(1))
    }

    @Test
    fun fingerprint_changesWhenTitleOrArtistChanges() {
        val base = TrackFingerprint.compute("Title", "Artist", 100_000L, 1_000L)
        assertNotEquals(base, TrackFingerprint.compute("Other", "Artist", 100_000L, 1_000L))
        assertNotEquals(base, TrackFingerprint.compute("Title", "Other", 100_000L, 1_000L))
    }

    @Test
    fun fingerprint_usesEmptyArtistForMissingTagIndependentlyOfLocale() {
        val withEmpty = TrackFingerprint.compute("Untitled", "", 0L, 0L)
        val withPunctuationOnly = TrackFingerprint.compute("Untitled", "  --- ", 0L, 0L)
        assertEquals(withEmpty, withPunctuationOnly)
        assertTrue(withEmpty.matches(Regex("[0-9a-f]{64}")))
    }

    @Test
    fun fingerprint_handlesNegativeValuesSafely() {
        val clamped = TrackFingerprint.compute("Title", "Artist", 0L, 0L)
        val negative = TrackFingerprint.compute("Title", "Artist", -10L, -20L)
        assertEquals(clamped, negative)
    }
}
