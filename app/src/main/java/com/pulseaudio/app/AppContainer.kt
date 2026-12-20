package com.pulseaudio.app

import android.content.Context
import com.pulseaudio.app.audio.playback.PlaybackConnection
import com.pulseaudio.app.audio.safety.Media3AudioSafetyController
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
}
