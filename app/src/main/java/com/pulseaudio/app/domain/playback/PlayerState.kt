package com.pulseaudio.app.domain.playback

/** Repeat modes mirror Media3's public constants without leaking the Media3 dependency. */
object RepeatMode {
    const val OFF = 0
    const val ONE = 1
    const val ALL = 2
}

/**
 * UI-facing snapshot of the Media3 session. Track metadata is resolved separately from the
 * repository using [currentTrackId] / [queueTrackIds], keeping the session payload tiny.
 */
data class PlayerState(
    val connected: Boolean = false,
    val currentMediaId: String? = null,
    val isPlaying: Boolean = false,
    val playWhenReady: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: Int = RepeatMode.OFF,
    val queueMediaIds: List<String> = emptyList(),
    val currentIndex: Int = -1,
) {
    val currentTrackId: Long? get() = currentMediaId?.toLongOrNull()
    val queueTrackIds: List<Long> get() = queueMediaIds.mapNotNull { it.toLongOrNull() }
    val hasTrack: Boolean get() = currentMediaId != null
}

enum class SleepTimerMode {
    OFF,
    DURATION,
    END_OF_TRACK,
}

data class SleepTimerState(
    val mode: SleepTimerMode = SleepTimerMode.OFF,
    val totalMinutes: Int? = null,
    val remainingMs: Long? = null,
    val endOfTrackWaiting: Boolean = false,
) {
    val isActive: Boolean get() = mode != SleepTimerMode.OFF
}
