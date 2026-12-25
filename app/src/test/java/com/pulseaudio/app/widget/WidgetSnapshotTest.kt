package com.pulseaudio.app.widget

import com.pulseaudio.app.domain.audio.AudioProfile
import com.pulseaudio.app.domain.audio.AudioSafetyBackend
import com.pulseaudio.app.domain.audio.AudioSafetyState
import com.pulseaudio.app.domain.model.Track
import com.pulseaudio.app.domain.playback.PlayerState
import com.pulseaudio.app.domain.playback.SleepTimerMode
import com.pulseaudio.app.domain.playback.SleepTimerState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetSnapshotTest {

    private val track = Track(
        id = 7L,
        title = "Midnight City",
        artist = "M83",
        album = "Hurry Up, We're Dreaming",
        durationMs = 243_000L,
        fileName = "a.mp3",
        artworkFileName = "cover.jpg",
        gainDb = -6f,
    )

    @Test
    fun from_resolvesCurrentTrackMetadataArtworkAndTrim() {
        val player = PlayerState(
            connected = true,
            currentMediaId = "7",
            isPlaying = true,
            repeatMode = 2,
            queueMediaIds = listOf("7", "8"),
        )
        val snapshot = WidgetSnapshotFactory.from(
            player = player,
            tracks = listOf(track),
            safety = AudioSafetyState(enabled = true, profile = AudioProfile.NIGHT, backend = AudioSafetyBackend.FALLBACK),
            sleep = SleepTimerState(mode = SleepTimerMode.OFF),
        )

        assertEquals("Midnight City", snapshot.title)
        assertEquals("M83", snapshot.artist)
        assertEquals("cover.jpg", snapshot.artworkFileName)
        assertTrue(snapshot.isPlaying)
        assertEquals(2, snapshot.repeatMode)
        assertTrue(snapshot.hasQueue)
        assertEquals(7L, snapshot.trackId)
        assertEquals(-6f, snapshot.trackGainDb, 0.0001f)
        assertTrue(snapshot.nightActive)
        assertEquals(AudioSafetyBackend.FALLBACK, snapshot.safetyBackend)
        assertNull(snapshot.sleepTimerRemainingMinutes)
    }

    @Test
    fun from_withoutCurrentTrack_fallsBackToEmptyState() {
        val snapshot = WidgetSnapshotFactory.from(
            player = PlayerState(),
            tracks = listOf(track),
            safety = AudioSafetyState(),
            sleep = SleepTimerState(),
        )
        assertNull(snapshot.title)
        assertNull(snapshot.artist)
        assertNull(snapshot.artworkFileName)
        assertNull(snapshot.trackId)
        assertFalse(snapshot.isPlaying)
        assertFalse(snapshot.hasQueue)
    }

    @Test
    fun nightActive_requiresEnabledNightProfile() {
        assertTrue(WidgetSnapshot(safetyEnabled = true, safetyProfile = AudioProfile.NIGHT).nightActive)
        assertFalse(WidgetSnapshot(safetyEnabled = false, safetyProfile = AudioProfile.NIGHT).nightActive)
        assertFalse(WidgetSnapshot(safetyEnabled = true, safetyProfile = AudioProfile.DAY).nightActive)
        assertFalse(WidgetSnapshot(safetyEnabled = true, safetyProfile = AudioProfile.STEALTH).nightActive)
    }

    @Test
    fun remainingMinutes_roundsUpAndOnlyAppliesToDurationTimers() {
        assertEquals(
            15,
            WidgetSnapshotFactory.remainingMinutes(
                SleepTimerState(mode = SleepTimerMode.DURATION, totalMinutes = 15, remainingMs = 14 * 60_000L + 1),
            ),
        )
        assertEquals(
            1,
            WidgetSnapshotFactory.remainingMinutes(
                SleepTimerState(mode = SleepTimerMode.DURATION, totalMinutes = 15, remainingMs = 1_000L),
            ),
        )
        assertEquals(
            0,
            WidgetSnapshotFactory.remainingMinutes(
                SleepTimerState(mode = SleepTimerMode.DURATION, totalMinutes = 15, remainingMs = 0L),
            ),
        )
        assertNull(
            WidgetSnapshotFactory.remainingMinutes(
                SleepTimerState(mode = SleepTimerMode.END_OF_TRACK, endOfTrackWaiting = true),
            ),
        )
        assertNull(WidgetSnapshotFactory.remainingMinutes(SleepTimerState()))
    }

    @Test
    fun sleepTimerChipState_isCarriedIntoTheSnapshot() {
        val snapshot = WidgetSnapshotFactory.from(
            player = PlayerState(),
            tracks = emptyList(),
            safety = AudioSafetyState(),
            sleep = SleepTimerState(mode = SleepTimerMode.DURATION, totalMinutes = 15, remainingMs = 9 * 60_000L + 30_000L),
        )
        assertEquals(SleepTimerMode.DURATION, snapshot.sleepTimerMode)
        assertEquals(15, snapshot.sleepTimerTotalMinutes)
        assertEquals(10, snapshot.sleepTimerRemainingMinutes)
    }

    @Test
    fun nextTrimDb_cyclesZeroSoftDeepAndBack() {
        assertEquals(-6f, WidgetSnapshotFactory.nextTrimDb(0f), 0.0001f)
        assertEquals(-12f, WidgetSnapshotFactory.nextTrimDb(-6f), 0.0001f)
        assertEquals(0f, WidgetSnapshotFactory.nextTrimDb(-12f), 0.0001f)
        // Values stored outside the quick cycle still land on a sane next step.
        assertEquals(-6f, WidgetSnapshotFactory.nextTrimDb(-1.5f), 0.0001f)
        assertEquals(-12f, WidgetSnapshotFactory.nextTrimDb(-4f), 0.0001f)
        assertEquals(0f, WidgetSnapshotFactory.nextTrimDb(-20f), 0.0001f)
    }
}
