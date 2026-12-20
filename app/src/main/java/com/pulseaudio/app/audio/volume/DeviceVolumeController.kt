package com.pulseaudio.app.audio.volume

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

/**
 * Snapshot of this device's media stream. [current] is the raw Android stream index; [percent]
 * is derived from the device's own min/max range so the UI matches the system volume panel.
 */
data class DeviceVolumeState(
    val current: Int = 0,
    val min: Int = 0,
    val max: Int = 15,
    val isMuted: Boolean = false,
    val available: Boolean = true,
) {
    val range: Int get() = (max - min).coerceAtLeast(0)
    val fraction: Float get() = if (range == 0) 0f else ((current - min).toFloat() / range).coerceIn(0f, 1f)
    val percent: Int get() = (fraction * 100f).roundToInt()
    /** True when the stream is muted or dragged down to its minimum step. */
    val isSilent: Boolean get() = isMuted || current <= min
    val canStepUp: Boolean get() = available && current < max
    val canStepDown: Boolean get() = available && (current > min || isMuted)
}

/**
 * Direct bridge to [AudioManager] for the device's `STREAM_MUSIC` output.
 *
 * It only changes this device's media volume. It does not (and cannot) override other apps,
 * block OS-level volume changes, or prevent sound from leaking into the room.
 *
 * Hardware volume buttons are reflected live through two channels: the system
 * `VOLUME_CHANGED_ACTION` / `STREAM_MUTE_CHANGED_ACTION` broadcasts and a content observer on
 * `Settings.System`, so the slider and hardware keys always stay in sync.
 */
class DeviceVolumeController(context: Context) {

    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(DeviceVolumeState())
    val state: StateFlow<DeviceVolumeState> = _state.asStateFlow()

    private var lastAudibleIndex: Int? = null
    private var registered = false

    private val volumeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val stream = intent?.getIntExtra(EXTRA_VOLUME_STREAM_TYPE, AudioManager.STREAM_MUSIC)
                ?: AudioManager.STREAM_MUSIC
            if (stream == AudioManager.STREAM_MUSIC) refresh()
        }
    }

    private val settingsObserver = object : ContentObserver(mainHandler) {
        override fun onChange(selfChange: Boolean) {
            refresh()
        }
    }

    init {
        registerListeners()
        refresh()
    }

    /** Re-reads the current media stream state from [AudioManager]. */
    fun refresh() {
        val manager = audioManager
        if (manager == null) {
            _state.value = DeviceVolumeState(available = false)
            return
        }
        runCatching {
            val min = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                manager.getStreamMinVolume(AudioManager.STREAM_MUSIC)
            } else {
                0
            }
            val max = manager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(min)
            val current = manager.getStreamVolume(AudioManager.STREAM_MUSIC).coerceIn(min, max)
            val muted = manager.isStreamMute(AudioManager.STREAM_MUSIC)
            if (!muted && current > min) lastAudibleIndex = current
            _state.value = DeviceVolumeState(
                current = current,
                min = min,
                max = max,
                isMuted = muted,
                available = true,
            )
        }.onFailure {
            _state.value = DeviceVolumeState(available = false)
        }
    }

    /** Sets the media stream to an exact stream index (clamped to the device range). */
    fun setVolumeIndex(index: Int) {
        val manager = audioManager ?: return
        val snapshot = _state.value
        val clamped = index.coerceIn(snapshot.min, snapshot.max)
        runCatching {
            if (manager.isStreamMute(AudioManager.STREAM_MUSIC)) {
                manager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
            }
            manager.setStreamVolume(AudioManager.STREAM_MUSIC, clamped, 0)
        }
        if (clamped > snapshot.min) lastAudibleIndex = clamped
        refresh()
    }

    /** Sets the media stream from a 0..1 fraction of the device range. */
    fun setVolumeFraction(fraction: Float) {
        val snapshot = _state.value
        setVolumeIndex(snapshot.min + (fraction.coerceIn(0f, 1f) * snapshot.range).roundToInt())
    }

    fun stepUp() {
        val snapshot = _state.value
        if (!snapshot.available) return
        if (snapshot.isMuted) {
            toggleMute()
            return
        }
        setVolumeIndex(snapshot.current + 1)
    }

    fun stepDown() {
        val snapshot = _state.value
        if (!snapshot.available) return
        if (snapshot.isMuted) {
            toggleMute()
            return
        }
        setVolumeIndex(snapshot.current - 1)
    }

    /** Mutes the media stream, or restores the last audible level when already silent. */
    fun toggleMute() {
        val manager = audioManager ?: return
        val snapshot = _state.value
        if (snapshot.isSilent) {
            runCatching {
                manager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_UNMUTE, 0)
                if (manager.getStreamVolume(AudioManager.STREAM_MUSIC) <= snapshot.min) {
                    val restore = (lastAudibleIndex ?: (snapshot.min + 1)).coerceIn(snapshot.min, snapshot.max)
                    manager.setStreamVolume(AudioManager.STREAM_MUSIC, restore, 0)
                }
            }
        } else {
            lastAudibleIndex = snapshot.current
            runCatching {
                manager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
            }
        }
        refresh()
    }

    /** Unregisters system listeners. The controller is app-scoped, so this is only for tests. */
    fun release() {
        if (!registered) return
        registered = false
        runCatching { appContext.unregisterReceiver(volumeReceiver) }
        runCatching { appContext.contentResolver.unregisterContentObserver(settingsObserver) }
    }

    private fun registerListeners() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(ACTION_VOLUME_CHANGED)
            addAction(ACTION_STREAM_MUTE_CHANGED)
        }
        val receiverResult = runCatching {
            ContextCompat.registerReceiver(
                appContext,
                volumeReceiver,
                filter,
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
        val observerResult = runCatching {
            appContext.contentResolver.registerContentObserver(
                Settings.System.CONTENT_URI,
                true,
                settingsObserver,
            )
        }
        registered = receiverResult.isSuccess || observerResult.isSuccess
    }

    private companion object {
        const val ACTION_VOLUME_CHANGED = "android.media.VOLUME_CHANGED_ACTION"
        const val ACTION_STREAM_MUTE_CHANGED = "android.media.STREAM_MUTE_CHANGED_ACTION"
        const val EXTRA_VOLUME_STREAM_TYPE = "android.media.EXTRA_VOLUME_STREAM_TYPE"
    }
}
