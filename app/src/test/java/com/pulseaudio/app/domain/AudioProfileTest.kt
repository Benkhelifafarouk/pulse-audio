package com.pulseaudio.app.domain

import com.pulseaudio.app.domain.audio.AudioProfile
import com.pulseaudio.app.domain.audio.AudioSafetyBackend
import com.pulseaudio.app.domain.audio.AudioSafetyState
import com.pulseaudio.app.domain.audio.FallbackDspMapping
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AudioProfileTest {

    @Test
    fun presetsCoverDayNightStealthHeadphoneComfortAndVoice() {
        assertEquals(
            listOf("day", "night", "stealth", "headphone_comfort", "voice"),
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
        assertEquals(AudioProfile.VOICE, AudioProfile.fromKey("voice"))
        assertEquals(AudioProfile.DEFAULT, AudioProfile.fromKey("unknown"))
        assertEquals(AudioProfile.DEFAULT, AudioProfile.fromKey(null))
    }

    @Test
    fun fromKey_mapsLegacyPhaseOneKeysOntoCurrentPresets() {
        assertEquals(AudioProfile.DAY, AudioProfile.fromKey("flat"))
        assertEquals(AudioProfile.VOICE, AudioProfile.fromKey("voice"))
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

    // ---------------------------------------------------------------------------------------
    // Fallback DSP (session gain + Equalizer bands)
    // ---------------------------------------------------------------------------------------

    @Test
    fun fallbackSessionGain_combinesCeilingAndInputGainAndNeverBoosts() {
        AudioProfile.entries.forEach { profile ->
            val expected = (profile.softwareCeilingDb + profile.inputGainDb).coerceIn(-24f, 0f)
            assertEquals("Fallback gain for ${profile.key}", expected, profile.fallbackSessionGainDb, 0.0001f)
            assertTrue("Fallback gain must not boost for ${profile.key}", profile.fallbackSessionGainDb <= 0f)
            assertTrue("Fallback gain floor for ${profile.key}", profile.fallbackSessionGainDb >= -24f)
            assertTrue("Fallback volume for ${profile.key}", profile.fallbackVolume in 0.001f..1f)
        }
        assertEquals(-15f, AudioProfile.NIGHT.fallbackSessionGainDb, 0.0001f)
        assertEquals(-24f, AudioProfile.STEALTH.fallbackSessionGainDb, 0.0001f)
        assertEquals(-8f, AudioProfile.HEADPHONE_COMFORT.fallbackSessionGainDb, 0.0001f)
        assertEquals(-8f, AudioProfile.VOICE.fallbackSessionGainDb, 0.0001f)
        assertEquals(0f, AudioProfile.DAY.fallbackSessionGainDb, 0.0001f)
        assertEquals(1f, AudioProfile.DAY.fallbackVolume, 0.0001f)
    }

    @Test
    fun fallbackGain_isOrderedFromDayToStealth() {
        assertTrue(AudioProfile.DAY.fallbackVolume > AudioProfile.HEADPHONE_COMFORT.fallbackVolume)
        assertTrue(AudioProfile.HEADPHONE_COMFORT.fallbackVolume > AudioProfile.NIGHT.fallbackVolume)
        assertTrue(AudioProfile.NIGHT.fallbackVolume > AudioProfile.STEALTH.fallbackVolume)
        assertEquals(AudioProfile.HEADPHONE_COMFORT.fallbackVolume, AudioProfile.VOICE.fallbackVolume, 0.0001f)
    }

    @Test
    fun fallbackEqualizer_trimsBassOnNightAndStealth() {
        assertTrue("Night must trim bass", AudioProfile.NIGHT.fallbackEqGainsDb[0] < 0f)
        assertTrue("Stealth must trim bass harder", AudioProfile.STEALTH.fallbackEqGainsDb[0] < AudioProfile.NIGHT.fallbackEqGainsDb[0])
        assertTrue(AudioProfile.NIGHT.fallbackEqGainsDb[0] <= AudioProfile.NIGHT.bassTrimDb)
    }

    @Test
    fun fallbackEqualizer_softensHarshHighsOnHeadphoneComfort() {
        val comfort = AudioProfile.HEADPHONE_COMFORT
        assertTrue("Comfort must soften treble", comfort.fallbackEqGainsDb[2] <= -2f)
        assertTrue("Comfort treble is below Day", comfort.fallbackEqGainsDb[2] < AudioProfile.DAY.fallbackEqGainsDb[2])
        assertTrue("Comfort must trim bass", comfort.fallbackEqGainsDb[0] < 0f)
    }

    @Test
    fun fallbackEqualizer_boostsMidsOnVoice() {
        val voice = AudioProfile.VOICE
        assertTrue("Voice must boost mids", voice.fallbackEqGainsDb[1] >= 3f)
        assertTrue("Voice is the only mid-boosting profile", AudioProfile.entries.filter { it.voiceProfile } == listOf(AudioProfile.VOICE))
        AudioProfile.entries.filter { it != AudioProfile.VOICE }.forEach { other ->
            assertTrue("${other.key} must not boost mids as much as Voice", other.fallbackEqGainsDb[1] < voice.fallbackEqGainsDb[1])
        }
        assertTrue("Voice must cut rumble", voice.fallbackEqGainsDb[0] < 0f)
        assertTrue("Voice must soften sibilance", voice.fallbackEqGainsDb[2] < 0f)
    }

    @Test
    fun fallbackEqualizer_dayIsFlat() {
        assertEquals(listOf(0f, 0f, 0f), AudioProfile.DAY.fallbackEqGainsDb)
    }

    @Test
    fun dbToLinear_matchesKnownValues() {
        assertEquals(1f, AudioProfile.dbToLinear(0f), 0.0001f)
        assertEquals(0.5f, AudioProfile.dbToLinear(-6.02f), 0.001f)
        assertEquals(0.125f, AudioProfile.dbToLinear(-18.06f), 0.001f)
    }

    // ---------------------------------------------------------------------------------------
    // Safety state
    // ---------------------------------------------------------------------------------------

    @Test
    fun safetyState_sessionVolumeFollowsEnabledFlag() {
        val enabled = AudioSafetyState(enabled = true, profile = AudioProfile.NIGHT)
        val disabled = enabled.copy(enabled = false)
        assertEquals(AudioProfile.NIGHT.fallbackSessionGainDb, enabled.sessionGainDb, 0.0001f)
        assertTrue(enabled.sessionVolume < 1f)
        assertEquals(1f, disabled.sessionVolume, 0.0001f)
    }

    @Test
    fun safetyState_fallbackBackendCountsAsActiveProtection() {
        val fallback = AudioSafetyState(
            enabled = true,
            profile = AudioProfile.NIGHT,
            effectReady = true,
            backend = AudioSafetyBackend.FALLBACK,
            dynamicsAvailable = false,
            equalizerReady = true,
        )
        assertTrue(fallback.protectionActive)
        assertTrue(fallback.isFallback)

        val dynamics = fallback.copy(backend = AudioSafetyBackend.DYNAMICS, dynamicsAvailable = true)
        assertTrue(dynamics.protectionActive)
        assertFalse(dynamics.isFallback)

        val off = fallback.copy(enabled = false, backend = AudioSafetyBackend.NONE, effectReady = false)
        assertFalse(off.protectionActive)
        assertFalse(off.isFallback)
    }

    // ---------------------------------------------------------------------------------------
    // FallbackDspMapping (device Equalizer bands + gain helpers)
    // ---------------------------------------------------------------------------------------

    @Test
    fun anchorIndex_splitsDeviceBandsIntoBassMidTreble() {
        assertEquals(0, FallbackDspMapping.anchorIndexFor(60f))
        assertEquals(0, FallbackDspMapping.anchorIndexFor(230f))
        assertEquals(1, FallbackDspMapping.anchorIndexFor(910f))
        assertEquals(1, FallbackDspMapping.anchorIndexFor(3_600f))
        assertEquals(2, FallbackDspMapping.anchorIndexFor(9_100f))
        assertEquals(2, FallbackDspMapping.anchorIndexFor(14_000f))
    }

    @Test
    fun bandLevel_trimsBassOnNightAndStealthAndBoostsVoiceMids() {
        val rangeMin = -1500
        val rangeMax = 1500
        // Night: 80 Hz bass band is trimmed, 1 kHz mid is lifted slightly (0.5 dB), 8 kHz softened.
        assertTrue(FallbackDspMapping.bandLevelMb(AudioProfile.NIGHT, 80f, rangeMin, rangeMax) < 0)
        assertTrue(FallbackDspMapping.bandLevelMb(AudioProfile.STEALTH, 80f, rangeMin, rangeMax) < FallbackDspMapping.bandLevelMb(AudioProfile.NIGHT, 80f, rangeMin, rangeMax))
        assertEquals(50.toShort(), FallbackDspMapping.bandLevelMb(AudioProfile.NIGHT, 1_000f, rangeMin, rangeMax))
        assertEquals(0.toShort(), FallbackDspMapping.bandLevelMb(AudioProfile.STEALTH, 1_000f, rangeMin, rangeMax))
        // Headphone Comfort: treble softened, bass trimmed slightly.
        assertTrue(FallbackDspMapping.bandLevelMb(AudioProfile.HEADPHONE_COMFORT, 8_000f, rangeMin, rangeMax) <= -200)
        assertTrue(FallbackDspMapping.bandLevelMb(AudioProfile.HEADPHONE_COMFORT, 80f, rangeMin, rangeMax) < 0)
        // Voice: mid boost is the strongest positive band.
        val voiceMid = FallbackDspMapping.bandLevelMb(AudioProfile.VOICE, 1_000f, rangeMin, rangeMax)
        val voiceBass = FallbackDspMapping.bandLevelMb(AudioProfile.VOICE, 80f, rangeMin, rangeMax)
        val voiceTreble = FallbackDspMapping.bandLevelMb(AudioProfile.VOICE, 8_000f, rangeMin, rangeMax)
        assertEquals(400.toShort(), voiceMid)
        assertTrue(voiceMid > 0 && voiceBass < 0 && voiceTreble < 0)
        // Day is flat everywhere.
        listOf(60f, 230f, 910f, 3_600f, 9_100f, 14_000f).forEach { hz ->
            assertEquals(0.toShort(), FallbackDspMapping.bandLevelMb(AudioProfile.DAY, hz, rangeMin, rangeMax))
        }
    }

    @Test
    fun bandLevel_isClampedToTheDeviceRange() {
        // A device that only exposes +/- 300 mB must never receive a +400 mB mid boost.
        assertEquals(300.toShort(), FallbackDspMapping.bandLevelMb(AudioProfile.VOICE, 1_000f, -300, 300))
        assertEquals((-300).toShort(), FallbackDspMapping.bandLevelMb(AudioProfile.STEALTH, 80f, -300, 300))
    }

    @Test
    fun sessionHelpers_followEnabledFlagAndTrackTrimClamp() {
        assertEquals(AudioProfile.NIGHT.fallbackSessionGainDb, FallbackDspMapping.sessionGainDb(AudioProfile.NIGHT, true), 0.0001f)
        assertEquals(0f, FallbackDspMapping.sessionGainDb(AudioProfile.NIGHT, false), 0.0001f)
        assertEquals(1f, FallbackDspMapping.sessionVolume(AudioProfile.STEALTH, false), 0.0001f)
        assertEquals(1f, FallbackDspMapping.trackVolume(0f), 0.0001f)
        assertEquals("positive trims are ignored", 1f, FallbackDspMapping.trackVolume(5f), 0.0001f)
        assertEquals(0.5f, FallbackDspMapping.trackVolume(-6.02f), 0.001f)
        assertEquals(AudioProfile.dbToLinear(-24f), FallbackDspMapping.trackVolume(-60f), 0.0001f)
    }
}
