package com.pulseaudio.app.widget

import androidx.media3.common.Player
import com.pulseaudio.app.domain.audio.AudioProfile
import com.pulseaudio.app.domain.audio.AudioSafetyBackend
import com.pulseaudio.app.domain.audio.AudioSafetyState
import com.pulseaudio.app.domain.model.Track
import com.pulseaudio.app.domain.playback.PlayerState
import com.pulseaudio.app.domain.playback.SleepTimerMode
import com.pulseaudio.app.domain.playback.SleepTimerState
import kotlin.math.ceil

/**
 * Snapshot rendered by the home-screen widget.
 *
 * Deliberately excludes playback position so the periodic position ticker does not trigger
 * widget redraws. The sleep-timer countdown is reduced to whole minutes for the same reason.
 */
data class WidgetSnapshot(
    val title: String? = null,
    val artist: String? = null,
    /** File name (relative to the private artwork directory) of the current track's cover. */
    val artworkFileName: String? = null,
    val isPlaying: Boolean = false,
    val repeatMode: Int = Player.REPEAT_MODE_OFF,
    val hasQueue: Boolean = false,
    /** Current track id, used by the quick-trim chip. Null when nothing is loaded. */
    val trackId: Long? = null,
    /** Per-track trim currently stored for [trackId], in dB (<= 0). */
    val trackGainDb: Float = 0f,
    val safetyEnabled: Boolean = true,
    val safetyProfile: AudioProfile = AudioProfile.DEFAULT,
    val safetyBackend: AudioSafetyBackend = AudioSafetyBackend.NONE,
    val sleepTimerMode: SleepTimerMode = SleepTimerMode.OFF,
    val sleepTimerTotalMinutes: Int? = null,
    /** Remaining sleep-timer minutes, rounded up so the chip never shows "0 min" while active. */
    val sleepTimerRemainingMinutes: Int? = null,
) {
    /** True when the quick badge should read "Night": safety on and the Night profile selected. */
    val nightActive: Boolean get() = safetyEnabled && safetyProfile == AudioProfile.NIGHT
}

/** Pure mapping from app state to the widget snapshot. Kept out of Android classes for tests. */
object WidgetSnapshotFactory {

    fun from(
        player: PlayerState,
        tracks: List<Track>,
        safety: AudioSafetyState,
        sleep: SleepTimerState,
    ): WidgetSnapshot {
        val current = player.currentTrackId?.let { id -> tracks.firstOrNull { it.id == id } }
        return WidgetSnapshot(
            title = current?.title,
            artist = current?.artist,
            artworkFileName = current?.artworkFileName,
            isPlaying = player.isPlaying,
            repeatMode = player.repeatMode,
            hasQueue = player.queueTrackIds.isNotEmpty(),
            trackId = current?.id,
            trackGainDb = current?.gainDb ?: 0f,
            safetyEnabled = safety.enabled,
            safetyProfile = safety.profile,
            safetyBackend = safety.backend,
            sleepTimerMode = sleep.mode,
            sleepTimerTotalMinutes = sleep.totalMinutes,
            sleepTimerRemainingMinutes = remainingMinutes(sleep),
        )
    }

    /** Whole minutes left on a DURATION sleep timer, rounded up; null for other modes. */
    fun remainingMinutes(sleep: SleepTimerState): Int? {
        if (sleep.mode != SleepTimerMode.DURATION) return null
        val remaining = sleep.remainingMs ?: return null
        if (remaining <= 0L) return 0
        return ceil(remaining / 60_000.0).toInt()
    }

    /** Next value in the quick-trim cycle (0 -> -6 -> -12 -> 0 dB) for any stored trim. */
    fun nextTrimDb(currentDb: Float): Float = when {
        currentDb > -3f -> TRIM_SOFT_DB
        currentDb > -9f -> TRIM_DEEP_DB
        else -> 0f
    }

    const val TRIM_SOFT_DB = -6f
    const val TRIM_DEEP_DB = -12f
}
