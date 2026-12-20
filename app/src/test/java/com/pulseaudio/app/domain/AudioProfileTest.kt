package com.pulseaudio.app.domain

import com.pulseaudio.app.domain.audio.AudioProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioProfileTest {

    @Test
    fun presetsCoverDayNightStealthAndHeadphoneComfort() {
        assertEquals(
            listOf("day", "night", "stealth", "headphone_comfort"),
            AudioProfile.entries.map { it.key },
        )
    }

    @Test
    fun everyProfileHasSixEqBandsAndASafetyLimiter() {
        AudioProfile.entries.forEach { profile ->
            assertEquals("EQ band count for ${profile.key}", 6, profile.eqGainsDb.size)
            assertTrue("Limiter threshold for ${profile.key}", profile.limiterThresholdDb <= -1.0f)
            assertTrue("Limiter ratio for ${profile.key}", profile.limiterRatio >= 10f)
            assertTrue("Limiter attack for ${profile.key}", profile.limiterAttackMs > 0f)
            assertTrue("Limiter release for ${profile.key}", profile.limiterReleaseMs > 0f)
            assertTrue("Input gain for ${profile.key}", profile.inputGainDb <= 0f)
            assertTrue("Compressor ratio for ${profile.key}", profile.mbcRatio >= 1f)
            assertTrue("Software ceiling for ${profile.key}", profile.softwareCeilingDb <= 0f)
            assertTrue("Bass trim for ${profile.key}", profile.bassTrimDb <= 0f)
        }
    }

    @Test
    fun softwareCeilingsMatchTheAdvertisedEstimatedTrims() {
        assertEquals(0f, AudioProfile.DAY.softwareCeilingDb)
        assertEquals(-6f, AudioProfile.HEADPHONE_COMFORT.softwareCeilingDb)
        assertEquals(-12f, AudioProfile.NIGHT.softwareCeilingDb)
        assertEquals(-18f, AudioProfile.STEALTH.softwareCeilingDb)
        assertEquals(0f, AudioProfile.DAY.bassTrimDb)
        assertTrue(AudioProfile.STEALTH.bassTrimDb < AudioProfile.NIGHT.bassTrimDb)
        assertTrue(AudioProfile.NIGHT.bassTrimDb < AudioProfile.HEADPHONE_COMFORT.bassTrimDb)
    }

    @Test
    fun defaultProfileIsNightForQuieterDynamics() {
        assertEquals(AudioProfile.NIGHT, AudioProfile.DEFAULT)
        assertEquals("night", AudioProfile.DEFAULT.key)
    }

    @Test
    fun fromKey_fallsBackToDefaultForUnknownOrNullKeys() {
        assertEquals(AudioProfile.HEADPHONE_COMFORT, AudioProfile.fromKey("headphone_comfort"))
        assertEquals(AudioProfile.STEALTH, AudioProfile.fromKey("stealth"))
        assertEquals(AudioProfile.DEFAULT, AudioProfile.fromKey("unknown"))
        assertEquals(AudioProfile.DEFAULT, AudioProfile.fromKey(null))
    }

    @Test
    fun fromKey_mapsLegacyPhaseOneKeysOntoCurrentPresets() {
        assertEquals(AudioProfile.DAY, AudioProfile.fromKey("flat"))
        assertEquals(AudioProfile.HEADPHONE_COMFORT, AudioProfile.fromKey("voice"))
        assertEquals(AudioProfile.HEADPHONE_COMFORT, AudioProfile.fromKey("warm"))
        assertEquals(AudioProfile.DAY, AudioProfile.fromKey("bass"))
    }

    @Test
    fun dayProfileKeepsLimiterEngagedWithFlatEq() {
        val day = AudioProfile.DAY
        assertTrue(day.eqGainsDb.all { it == 0f })
        assertTrue(day.limiterRatio >= 20f)
        assertEquals(0f, day.softwareCeilingDb)
        assertEquals(0f, day.bassTrimDb)
    }
}
