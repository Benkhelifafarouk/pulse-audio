package com.pulseaudio.app.audio

import com.pulseaudio.app.audio.volume.DeviceVolumeState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceVolumeStateTest {

    @Test
    fun fractionAndPercentFollowTheDeviceRange() {
        val state = DeviceVolumeState(current = 9, min = 0, max = 15)
        assertEquals(15, state.range)
        assertEquals(0.6f, state.fraction, 0.0001f)
        assertEquals(60, state.percent)
        assertFalse(state.isSilent)
        assertTrue(state.canStepUp)
        assertTrue(state.canStepDown)
    }

    @Test
    fun zeroVolumeCountsAsSilentAndCannotStepDown() {
        val state = DeviceVolumeState(current = 0, min = 0, max = 15)
        assertEquals(0, state.percent)
        assertTrue(state.isSilent)
        assertTrue(state.canStepUp)
        assertFalse(state.canStepDown)
    }

    @Test
    fun mutedStreamIsSilentEvenAtAudibleIndex() {
        val state = DeviceVolumeState(current = 8, min = 0, max = 15, isMuted = true)
        assertTrue(state.isSilent)
        assertTrue(state.canStepDown)
    }

    @Test
    fun maxVolumeCannotStepUpAndZeroRangeIsSafe() {
        val atMax = DeviceVolumeState(current = 15, min = 0, max = 15)
        assertEquals(100, atMax.percent)
        assertFalse(atMax.canStepUp)

        val degenerate = DeviceVolumeState(current = 0, min = 0, max = 0)
        assertEquals(0f, degenerate.fraction, 0.0001f)
        assertEquals(0, degenerate.percent)
    }

    @Test
    fun unavailableStreamDisablesStepping() {
        val state = DeviceVolumeState(available = false)
        assertFalse(state.canStepUp)
        assertFalse(state.canStepDown)
    }
}
