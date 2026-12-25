package com.pulseaudio.app.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pulseaudio.app.PulseApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Receives widget button taps and forwards them to the shared app graph:
 *  - transport commands go to [com.pulseaudio.app.audio.playback.PlaybackConnection] (queued
 *    inside the connection if the Media3 session is still connecting, so a cold tap is not lost);
 *  - the Night/Stealth badge toggles the audio-safety profile (Day <-> Night);
 *  - the sleep-timer chip arms a 15-minute timer or cancels an active one;
 *  - the trim chip cycles the current track's gain trim 0 -> -6 -> -12 -> 0 dB.
 */
class WidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val app = context.applicationContext as? PulseApplication ?: return
        val container = app.container
        val connection = container.playbackConnection
        when (action) {
            ACTION_PLAY -> connection.play()
            ACTION_PAUSE -> connection.pause()
            ACTION_TOGGLE -> connection.togglePlayPause()
            ACTION_PREVIOUS -> connection.previous()
            ACTION_NEXT -> connection.next()
            ACTION_REPEAT -> connection.cycleRepeatMode()
            ACTION_QUICK_NIGHT -> connection.toggleQuickNightSafety()
            ACTION_SLEEP_TIMER -> toggleSleepTimer(app)
            ACTION_QUICK_TRIM -> cycleQuickTrim(app)
        }
    }

    /** Sleep-timer chip: arm 15 minutes when off, cancel when a timer is running. */
    private fun toggleSleepTimer(app: PulseApplication) {
        val connection = app.container.playbackConnection
        if (connection.sleepTimerState.value.isActive) {
            connection.cancelSleepTimer()
        } else {
            connection.setSleepTimerMinutes(QUICK_SLEEP_MINUTES)
        }
    }

    /** Trim chip: cycle the current track's optional gain trim and persist it to the library. */
    private fun cycleQuickTrim(app: PulseApplication) {
        val container = app.container
        val trackId = container.playbackConnection.playerState.value.currentTrackId ?: return
        pendingScope.launch {
            runCatching {
                // Prefer the persisted value so the cycle survives a stale snapshot.
                val currentDb = container.musicRepository.getTrack(trackId)?.gainDb
                    ?: container.playbackConnection.lastKnownTrackGainDb(trackId)
                container.musicRepository.setTrackGain(trackId, WidgetSnapshotFactory.nextTrimDb(currentDb))
            }
        }
    }

    companion object {
        const val ACTION_PLAY = "com.pulseaudio.app.widget.action.PLAY"
        const val ACTION_PAUSE = "com.pulseaudio.app.widget.action.PAUSE"
        const val ACTION_TOGGLE = "com.pulseaudio.app.widget.action.TOGGLE"
        const val ACTION_PREVIOUS = "com.pulseaudio.app.widget.action.PREVIOUS"
        const val ACTION_NEXT = "com.pulseaudio.app.widget.action.NEXT"
        const val ACTION_REPEAT = "com.pulseaudio.app.widget.action.REPEAT"
        const val ACTION_QUICK_NIGHT = "com.pulseaudio.app.widget.action.QUICK_NIGHT"
        const val ACTION_SLEEP_TIMER = "com.pulseaudio.app.widget.action.SLEEP_TIMER"
        const val ACTION_QUICK_TRIM = "com.pulseaudio.app.widget.action.QUICK_TRIM"

        /** Minutes armed by a single tap on the widget's sleep-timer chip. */
        const val QUICK_SLEEP_MINUTES = 15

        /** Short-lived scope so a cold-process tap can finish its database write. */
        private val pendingScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
