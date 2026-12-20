package com.pulseaudio.app.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pulseaudio.app.PulseApplication

/**
 * Receives widget button taps and forwards them to the shared [com.pulseaudio.app.audio.playback.PlaybackConnection].
 * Transport commands are queued inside the connection if the Media3 session is still connecting,
 * so a tap on a cold process is not lost.
 */
class WidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val app = context.applicationContext as? PulseApplication ?: return
        val connection = app.container.playbackConnection
        when (action) {
            ACTION_PLAY -> connection.play()
            ACTION_PAUSE -> connection.pause()
            ACTION_TOGGLE -> connection.togglePlayPause()
            ACTION_PREVIOUS -> connection.previous()
            ACTION_NEXT -> connection.next()
            ACTION_REPEAT -> connection.cycleRepeatMode()
        }
    }

    companion object {
        const val ACTION_PLAY = "com.pulseaudio.app.widget.action.PLAY"
        const val ACTION_PAUSE = "com.pulseaudio.app.widget.action.PAUSE"
        const val ACTION_TOGGLE = "com.pulseaudio.app.widget.action.TOGGLE"
        const val ACTION_PREVIOUS = "com.pulseaudio.app.widget.action.PREVIOUS"
        const val ACTION_NEXT = "com.pulseaudio.app.widget.action.NEXT"
        const val ACTION_REPEAT = "com.pulseaudio.app.widget.action.REPEAT"
    }
}
