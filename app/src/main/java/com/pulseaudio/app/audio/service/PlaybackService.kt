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
import com.pulseaudio.app.domain.model.Track
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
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

    /** Latest linear gain the safety chain wants on the session. */
    @Volatile
    private var safetyVolume: Float = 1f

    /** Latest linear gain of the current track's optional trim. */
    @Volatile
    private var trackVolume: Float = 1f

    /** Last observed track list, used to resolve the current track's trim on transitions. */
    @Volatile
    private var knownTracks: List<Track> = emptyList()

    private val playerListener = object : Player.Listener {
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            playRecordedForCurrentItem = false
            if (player?.isPlaying == true) recordPlayForCurrentItem()
            trackVolume = trackGainFor(mediaItem?.mediaId)
            applySessionVolume()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) recordPlayForCurrentItem()
        }
    }

    private fun trackGainFor(mediaId: String?): Float {
        val gainDb = mediaId?.toLongOrNull()
            ?.let { id -> knownTracks.firstOrNull { it.id == id }?.gainDb }
            ?: 0f
        return Math.pow(10.0, gainDb.coerceIn(-24f, 0f) / 20.0).toFloat()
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

        // Start from the last known safety state, then attach AudioEffects to the exact session
        // id ExoPlayer renders through.
        safetyVolume = container.audioSafetyController.state.value.sessionVolume
        container.audioSafetyController.attach(audioSessionId)

        // Explicit session gain attenuation: the safety chain's ceiling always reaches the
        // player, whether DynamicsProcessing is available or the software fallback is running.
        applySessionVolume()
        serviceScope.launch {
            combine(
                container.audioSafetyController.state,
                container.musicRepository.tracks,
            ) { safety, tracks ->
                knownTracks = tracks
                val mediaId = exoPlayer.currentMediaItem?.mediaId
                safety.sessionVolume to trackGainFor(mediaId)
            }.collect { (safetyGain, trackGain) ->
                safetyVolume = safetyGain
                trackVolume = trackGain
                applySessionVolume()
            }
        }
    }

    private fun applySessionVolume() {
        player?.volume = (safetyVolume * trackVolume).coerceIn(0f, 1f)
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
