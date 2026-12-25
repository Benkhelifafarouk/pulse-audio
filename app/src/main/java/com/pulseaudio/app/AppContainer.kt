package com.pulseaudio.app

import android.content.Context
import com.pulseaudio.app.audio.playback.PlaybackConnection
import com.pulseaudio.app.audio.safety.Media3AudioSafetyController
import com.pulseaudio.app.audio.volume.DeviceVolumeController
import com.pulseaudio.app.core.localization.LanguageManager
import com.pulseaudio.app.data.local.PulseDatabase
import com.pulseaudio.app.data.metadata.MediaMetadataExtractor
import com.pulseaudio.app.data.repository.OfflineMusicRepository
import com.pulseaudio.app.data.repository.OfflinePlaylistRepository
import com.pulseaudio.app.data.settings.DataStoreSettingsRepository
import com.pulseaudio.app.data.storage.PrivateStorageManager
import com.pulseaudio.app.data.sync.NoOpCloudSyncRepository
import com.pulseaudio.app.domain.audio.AudioSafetyController
import com.pulseaudio.app.domain.repository.CloudSyncRepository
import com.pulseaudio.app.domain.repository.MusicRepository
import com.pulseaudio.app.domain.repository.PlaylistRepository
import com.pulseaudio.app.domain.repository.SettingsRepository
import com.pulseaudio.app.widget.PulseWidgetProvider
import com.pulseaudio.app.widget.WidgetSnapshotFactory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Manual dependency graph. Keeping construction here makes every future phase a one-line swap:
 *  - v0.2.0+: replace [cloudSyncRepository] with a Google Drive implementation.
 *  - later: add diagnostics/automation observers around [playbackConnection].
 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: PulseDatabase = PulseDatabase.getInstance(appContext)
    val storageManager: PrivateStorageManager = PrivateStorageManager(appContext)
    val metadataExtractor: MediaMetadataExtractor = MediaMetadataExtractor(appContext)
    val languageManager: LanguageManager = LanguageManager(appContext)

    val settingsRepository: SettingsRepository = DataStoreSettingsRepository(appContext)
    val musicRepository: MusicRepository = OfflineMusicRepository(
        context = appContext,
        trackDao = database.trackDao(),
        storage = storageManager,
        metadataExtractor = metadataExtractor,
    )
    val playlistRepository: PlaylistRepository = OfflinePlaylistRepository(
        playlistDao = database.playlistDao(),
        trackDao = database.trackDao(),
    )

    /** Phase 1: always disabled, never performs I/O. */
    val cloudSyncRepository: CloudSyncRepository = NoOpCloudSyncRepository()

    val audioSafetyController: AudioSafetyController =
        Media3AudioSafetyController(appContext, settingsRepository)

    val playbackConnection: PlaybackConnection = PlaybackConnection(appContext, storageManager)

    /** Direct `STREAM_MUSIC` control for the in-player device audio bar. */
    val deviceVolumeController: DeviceVolumeController = DeviceVolumeController(appContext)

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    init {
        playbackConnection.attachSafetyController(audioSafetyController)
        observeWidgetState()
    }

    /**
     * Keeps home-screen widgets in sync with playback, the current track (metadata, artwork,
     * trim), the audio-safety profile (Night badge) and the sleep timer.
     */
    private fun observeWidgetState() {
        appScope.launch {
            combine(
                playbackConnection.playerState,
                musicRepository.tracks,
                audioSafetyController.state,
                playbackConnection.sleepTimerState,
            ) { state, tracks, safety, sleep ->
                playbackConnection.updateKnownTracks(tracks)
                WidgetSnapshotFactory.from(state, tracks, safety, sleep)
            }
                .distinctUntilChanged()
                .collect { snapshot ->
                    runCatching { PulseWidgetProvider.updateAll(appContext, snapshot) }
                }
        }
    }
}
