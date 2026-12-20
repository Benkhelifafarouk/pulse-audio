package com.pulseaudio.app.audio.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.pulseaudio.app.MainActivity
import com.pulseaudio.app.PulseApplication
import com.pulseaudio.app.R
import com.pulseaudio.app.core.AppConstants
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Media3 playback service. ExoPlayer and the MediaSession live here, so playback keeps
 * running with the screen off, in the background, and from the media notification.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var playRecordedForCurrentItem = false

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            playRecordedForCurrentItem = false
            if (player?.isPlaying == true) recordPlayForCurrentItem()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) recordPlayForCurrentItem()
        }
    }

    override fun onCreate() {
        super.onCreate()

        val container = (application as PulseApplication).container

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(AppConstants.NOTIFICATION_CHANNEL_ID)
            .setChannelName(R.string.notification_channel_name)
            .build()
        notificationProvider.setSmallIcon(R.drawable.ic_notification)
        setMediaNotificationProvider(notificationProvider)

        val audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val audioSessionId = audioManager.generateAudioSessionId()

        val renderersFactory = SessionRenderersFactory(this, audioSessionId)
        val exoPlayer = ExoPlayer.Builder(this, renderersFactory)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true,
            )
            .build()
        exoPlayer.addListener(playerListener)
        player = exoPlayer

        val sessionActivity = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(sessionActivity)
            .build()

        // AudioEffect must be created with the same session id ExoPlayer renders through.
        container.audioSafetyController.attach(audioSessionId)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val activePlayer = mediaSession?.player
        if (activePlayer == null || !activePlayer.playWhenReady || activePlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        (application as PulseApplication).container.audioSafetyController.detach()
        player?.removeListener(playerListener)
        mediaSession?.let { session ->
            session.player.release()
            session.release()
        }
        mediaSession = null
        player = null
        serviceScope.cancel()
        super.onDestroy()
    }

    /**
     * Counts a play once per queue item each time playback actually starts. Pausing and
     * resuming the same item does not inflate the count; auto-advance and repeats do.
     */
    private fun recordPlayForCurrentItem() {
        if (playRecordedForCurrentItem) return
        val trackId = player?.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        playRecordedForCurrentItem = true
        val repository = (application as PulseApplication).container.musicRepository
        serviceScope.launch(Dispatchers.IO) {
            runCatching { repository.recordPlay(trackId, System.currentTimeMillis()) }
        }
    }
}
