package com.pulseaudio.app.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pulseaudio.app.core.localization.AppLanguage
import com.pulseaudio.app.core.localization.LanguageManager
import com.pulseaudio.app.data.storage.PrivateStorageManager
import com.pulseaudio.app.domain.audio.AudioProfile
import com.pulseaudio.app.domain.audio.AudioSafetyController
import com.pulseaudio.app.domain.audio.AudioSafetyState
import com.pulseaudio.app.domain.model.VisualTheme
import com.pulseaudio.app.domain.repository.AppSettings
import com.pulseaudio.app.domain.repository.CloudSyncRepository
import com.pulseaudio.app.domain.repository.CloudSyncState
import com.pulseaudio.app.domain.repository.MusicRepository
import com.pulseaudio.app.domain.repository.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val safety: AudioSafetyState = AudioSafetyState(),
    val language: AppLanguage = AppLanguage.SYSTEM,
    val trackCount: Int = 0,
    val storageBytes: Long = 0L,
    val cloudSync: CloudSyncState = CloudSyncState(),
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    musicRepository: MusicRepository,
    cloudSyncRepository: CloudSyncRepository,
    private val audioSafetyController: AudioSafetyController,
    private val languageManager: LanguageManager,
    private val storageManager: PrivateStorageManager,
) : ViewModel() {

    private val language = MutableStateFlow(languageManager.current())

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        audioSafetyController.state,
        musicRepository.tracks,
        language,
        cloudSyncRepository.state,
    ) { settings, safety, tracks, currentLanguage, cloudSync ->
        SettingsUiState(
            settings = settings,
            safety = safety,
            language = currentLanguage,
            trackCount = tracks.size,
            cloudSync = cloudSync,
        )
    }.map { state ->
        state.copy(storageBytes = withContext(Dispatchers.IO) { storageManager.totalUsageBytes() })
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        SettingsUiState(language = languageManager.current()),
    )

    fun setVisualTheme(theme: VisualTheme) {
        viewModelScope.launch { settingsRepository.setVisualTheme(theme) }
    }

    fun setDynamicAccent(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDynamicAccentEnabled(enabled) }
    }

    fun setLanguage(newLanguage: AppLanguage) {
        language.value = newLanguage
        languageManager.apply(newLanguage)
    }

    fun setSafetyEnabled(enabled: Boolean) = audioSafetyController.setEnabled(enabled)

    fun setAudioProfile(profile: AudioProfile) = audioSafetyController.setProfile(profile)
}
