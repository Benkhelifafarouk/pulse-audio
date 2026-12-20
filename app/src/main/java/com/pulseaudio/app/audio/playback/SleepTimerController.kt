package com.pulseaudio.app.audio.playback

import android.os.SystemClock
import com.pulseaudio.app.domain.playback.SleepTimerMode
import com.pulseaudio.app.domain.playback.SleepTimerState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Sleep timer with two modes:
 *  - DURATION: pauses playback after N minutes.
 *  - END_OF_TRACK: pauses as soon as the current track transitions (auto-advance, repeat, skip).
 *
 * Lives in the app process alongside [PlaybackConnection], so it survives Activity recreation.
 */
class SleepTimerController(
    private val scope: CoroutineScope,
    private val onTimerFinished: () -> Unit,
) {
    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    private var tickerJob: Job? = null
    private var deadlineElapsedRealtime: Long? = null
    private var armedForEndOfTrack = false

    fun setMinutes(minutes: Int) {
        if (minutes <= 0) {
            cancel()
            return
        }
        tickerJob?.cancel()
        armedForEndOfTrack = false
        val totalMs = minutes * 60_000L
        deadlineElapsedRealtime = SystemClock.elapsedRealtime() + totalMs
        _state.value = SleepTimerState(
            mode = SleepTimerMode.DURATION,
            totalMinutes = minutes,
            remainingMs = totalMs,
            endOfTrackWaiting = false,
        )
        tickerJob = scope.launch {
            while (isActive) {
                val deadline = deadlineElapsedRealtime ?: break
                val remaining = deadline - SystemClock.elapsedRealtime()
                if (remaining <= 0L) {
                    clearState()
                    onTimerFinished()
                    break
                }
                _state.value = _state.value.copy(remainingMs = remaining)
                delay(TICK_MS)
            }
        }
    }

    fun setEndOfTrack() {
        tickerJob?.cancel()
        tickerJob = null
        deadlineElapsedRealtime = null
        armedForEndOfTrack = true
        _state.value = SleepTimerState(
            mode = SleepTimerMode.END_OF_TRACK,
            totalMinutes = null,
            remainingMs = null,
            endOfTrackWaiting = true,
        )
    }

    fun cancel() {
        clearState()
    }

    /** Call only for real playback transitions, never for initial PLAYLIST_CHANGED events. */
    fun onTrackTransition() {
        if (!armedForEndOfTrack) return
        clearState()
        onTimerFinished()
    }

    private fun clearState() {
        tickerJob?.cancel()
        tickerJob = null
        deadlineElapsedRealtime = null
        armedForEndOfTrack = false
        _state.value = SleepTimerState()
    }

    private companion object {
        const val TICK_MS = 500L
    }
}
