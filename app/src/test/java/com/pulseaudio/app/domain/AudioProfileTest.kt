package com.pulseaudio.app.domain

import com.pulseaudio.app.domain.audio.AudioProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioProfileTest {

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
        }
    }

    @Test
    fun defaultProfileIsNightForQuieterDynamics() {
        assertEquals(AudioProfile.NIGHT, AudioProfile.DEFAULT)
        assertEquals("night", AudioProfile.DEFAULT.key)
    }

    @Test
    fun fromKey_fallsBackToDefaultForUnknownOrNullKeys() {
        assertEquals(AudioProfile.VOICE, AudioProfile.fromKey("voice"))
        assertEquals(AudioProfile.DEFAULT, AudioProfile.fromKey("unknown"))
        assertEquals(AudioProfile.DEFAULT, AudioProfile.fromKey(null))
    }

    @Test
    fun flatProfileKeepsLimiterEngagedWithFlatEq() {
        val flat = AudioProfile.FLAT
        assertTrue(flat.eqGainsDb.all { it == 0f })
        assertTrue(flat.limiterRatio >= 20f)
    }
}
