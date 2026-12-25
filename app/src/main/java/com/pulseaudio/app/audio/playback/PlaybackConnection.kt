package com.pulseaudio.app.audio.playback

import android.content.ComponentName
import android.content.Context
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.pulseaudio.app.audio.service.PlaybackService
import com.pulseaudio.app.data.storage.PrivateStorageManager
import com.pulseaudio.app.domain.audio.AudioProfile
import com.pulseaudio.app.domain.audio.AudioSafetyController
import com.pulseaudio.app.domain.model.Track
import com.pulseaudio.app.domain.playback.PlayerState
import com.pulseaudio.app.domain.playback.SleepTimerState
import com.pulseaudio.app.domain.repository.MusicRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * The single UI-facing gateway to the Media3 session. It owns the [MediaController]
 * connection, exposes [PlayerState] as StateFlow, and keeps queue operations in one place.
 *
 * All mutating methods must be called from the main thread (ViewModels and Compose callbacks
 * already do). The controller is created eagerly when the app process starts.
 */
class PlaybackConnection(
    context: Context,
    private val storage: PrivateStorageManager,
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _playerState = MutableStateFlow(PlayerState())
    val playerState: StateFlow<PlayerState> = _playerState.asStateFlow()

    private val _playbackErrors = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val playbackErrors: SharedFlow<Unit> = _playbackErrors.asSharedFlow()

    private val sleepTimer = SleepTimerController(scope) { controller?.pause() }
    val sleepTimerState: StateFlow<SleepTimerState> = sleepTimer.state

    private var controller: MediaController? = null
    private var tickerJob: Job? = null
    private var connecting = false

    /** Latest library list, used by the widget's trim chip to read the current track's trim. */
    @Volatile
    private var latestTracks: List<Track> = emptyList()

    /** Optional audio-safety controller, used by the widget's Night/Stealth quick badge. */
    @Volatile
    private var safetyController: AudioSafetyController? = null

    /**
     * Transport commands triggered before the controller finishes connecting (for example from
     * a home-screen widget while the app process is cold) are queued and replayed on connect.
     */
    private val pendingActions = ArrayDeque<(MediaController) -> Unit>()

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            refresh()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            refresh()
            when (reason) {
                Player.MEDIA_ITEM_TRANSITION_REASON_AUTO,
                Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT,
                Player.MEDIA_ITEM_TRANSITION_REASON_SEEK,
                -> sleepTimer.onTrackTransition()

                Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED -> Unit
                else -> Unit
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            refresh()
            _playbackErrors.tryEmit(Unit)
        }
    }

    init {
        connect()
    }

    private fun connect() {
        if (connecting || controller != null) return
        connecting = true
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        future.addListener(
            {
                connecting = false
                runCatching { future.get() }.onSuccess { connected ->
                    controller = connected
                    connected.addListener(listener)
                    refresh()
                    startTicker()
                    flushPendingActions()
                }.onFailure {
                    pendingActions.clear()
                    _playerState.value = PlayerState(connected = false)
                }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    private fun flushPendingActions() {
        val active = controller ?: return
        while (pendingActions.isNotEmpty()) {
            runCatching { pendingActions.removeFirst().invoke(active) }
        }
        refresh()
    }

    /** Runs [action] immediately when connected, or queues it until the session is ready. */
    private fun withController(action: (MediaController) -> Unit) {
        val active = controller
        if (active != null) {
            runCatching { action(active) }
            refresh()
        } else {
            pendingActions.addLast(action)
            if (!connecting) connect()
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                refresh()
                delay(if (controller?.isPlaying == true) 500L else 1_000L)
            }
        }
    }

    private fun refresh() {
        val active = controller ?: return
        val queue = ArrayList<String>(active.mediaItemCount)
        for (index in 0 until active.mediaItemCount) {
            queue += active.getMediaItemAt(index).mediaId
        }
        val rawDuration = active.duration
        _playerState.value = PlayerState(
            connected = true,
            currentMediaId = active.currentMediaItem?.mediaId,
            isPlaying = active.isPlaying,
            playWhenReady = active.playWhenReady,
            positionMs = active.currentPosition.coerceAtLeast(0L),
            durationMs = if (rawDuration == C.TIME_UNSET || rawDuration < 0L) 0L else rawDuration,
            bufferedPositionMs = active.bufferedPosition.coerceAtLeast(0L),
            shuffleEnabled = active.shuffleModeEnabled,
            repeatMode = active.repeatMode,
            queueMediaIds = queue,
            currentIndex = active.currentMediaItemIndex,
        )
    }

    // ---------------------------------------------------------------------------------------
    // Queue & transport
    // ---------------------------------------------------------------------------------------

    fun playTracks(tracks: List<Track>, startIndex: Int = 0, shuffle: Boolean = false) {
        val active = controller ?: return
        if (tracks.isEmpty()) return
        val items = tracks.map(::toMediaItem)
        val start = if (shuffle) tracks.indices.random() else startIndex.coerceIn(0, items.lastIndex)
        active.shuffleModeEnabled = shuffle
        active.setMediaItems(items, start, 0L)
        active.prepare()
        active.play()
        refresh()
    }

    fun playNext(track: Track) {
        val active = controller ?: return
        val item = toMediaItem(track)
        if (active.mediaItemCount == 0) {
            active.setMediaItem(item)
            active.prepare()
            active.play()
        } else {
            val current = active.currentMediaItemIndex
            val insertAt = if (current == C.INDEX_UNSET) 0 else (current + 1).coerceAtMost(active.mediaItemCount)
            active.addMediaItem(insertAt, item)
        }
        refresh()
    }

    fun addToQueue(track: Track) {
        val active = controller ?: return
        val item = toMediaItem(track)
        if (active.mediaItemCount == 0) {
            active.setMediaItem(item)
            active.prepare()
            active.play()
        } else {
            active.addMediaItem(item)
        }
        refresh()
    }

    fun skipToQueueIndex(index: Int) {
        val active = controller ?: return
        if (index !in 0 until active.mediaItemCount) return
        active.seekTo(index, 0L)
        active.play()
        refresh()
    }

    fun removeQueueItem(index: Int) {
        val active = controller ?: return
        if (index !in 0 until active.mediaItemCount) return
        active.removeMediaItem(index)
        refresh()
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val active = controller ?: return
        if (fromIndex !in 0 until active.mediaItemCount) return
        if (toIndex !in 0 until active.mediaItemCount) return
        if (fromIndex == toIndex) return
        active.moveMediaItem(fromIndex, toIndex)
        refresh()
    }

    fun togglePlayPause() = withController { active ->
        if (active.isPlaying) {
            active.pause()
        } else {
            if (active.playbackState == Player.STATE_IDLE) active.prepare()
            if (active.mediaItemCount > 0) active.play()
        }
    }

    fun play() = withController { active ->
        if (active.playbackState == Player.STATE_IDLE) active.prepare()
        if (active.mediaItemCount > 0) active.play()
    }

    fun pause() = withController { active ->
        active.pause()
    }

    fun next() = withController { active ->
        val nextIndex = active.nextMediaItemIndex
        if (nextIndex != C.INDEX_UNSET) {
            active.seekTo(nextIndex, 0L)
            active.play()
        }
    }

    fun previous() = withController { active ->
        if (active.currentPosition > RESTART_THRESHOLD_MS) {
            active.seekTo(0L)
        } else {
            val previousIndex = active.previousMediaItemIndex
            if (previousIndex != C.INDEX_UNSET) {
                active.seekTo(previousIndex, 0L)
            } else {
                active.seekTo(0L)
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val active = controller ?: return
        active.seekTo(positionMs.coerceAtLeast(0L))
        refresh()
    }

    fun toggleShuffle() {
        val active = controller ?: return
        active.shuffleModeEnabled = !active.shuffleModeEnabled
        refresh()
    }

    fun cycleRepeatMode() = withController { active ->
        active.repeatMode = when (active.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_OFF
            else -> Player.REPEAT_MODE_OFF
        }
    }

    // ---------------------------------------------------------------------------------------
    // Sleep timer
    // ---------------------------------------------------------------------------------------

    fun setSleepTimerMinutes(minutes: Int) = sleepTimer.setMinutes(minutes)

    fun setSleepTimerEndOfTrack() = sleepTimer.setEndOfTrack()

    fun cancelSleepTimer() = sleepTimer.cancel()

    /**
     * Stores an optional per-track gain trim in dB (clamped to -24..0) in the library. The
     * playback service picks the new value up on the next state emission and re-applies
     * `ExoPlayer.volume` for the current track.
     */
    fun setTrackGain(trackId: Long, gainDb: Float, repository: MusicRepository) {
        scope.launch { runCatching { repository.setTrackGain(trackId, gainDb) } }
    }

    /** Feeds the latest library list to the widget helpers. */
    fun updateKnownTracks(tracks: List<Track>) {
        latestTracks = tracks
    }

    /** Most recent known gain trim for [trackId] in dB (0 when unknown). */
    fun lastKnownTrackGainDb(trackId: Long): Float =
        latestTracks.firstOrNull { it.id == trackId }?.gainDb ?: 0f

    /** Wires the audio-safety controller for the widget's Night/Stealth quick badge. */
    fun attachSafetyController(controller: AudioSafetyController) {
        safetyController = controller
    }

    /**
     * Widget quick badge: switches between Night safety (enabled + Night profile) and Day.
     * Tapping when Night is already active selects Day; otherwise safety is enabled and set
     * to Night.
     */
    fun toggleQuickNightSafety() {
        val safety = safetyController ?: return
        val current = safety.state.value
        if (current.enabled && current.profile == AudioProfile.NIGHT) {
            safety.setProfile(AudioProfile.DAY)
        } else {
            safety.setEnabled(true)
            safety.setProfile(AudioProfile.NIGHT)
        }
    }

    // ---------------------------------------------------------------------------------------

    private fun toMediaItem(track: Track): MediaItem {
        val metadataBuilder = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
        track.trackNumber?.let { metadataBuilder.setTrackNumber(it) }
        storage.artworkUri(track.artworkFileName)?.let { metadataBuilder.setArtworkUri(it) }

        return MediaItem.Builder()
            .setMediaId(track.id.toString())
            .setUri(storage.audioUri(track.fileName))
            .setMediaMetadata(metadataBuilder.build())
            .build()
    }

    private companion object {
        const val RESTART_THRESHOLD_MS = 3_000L
    }
}
