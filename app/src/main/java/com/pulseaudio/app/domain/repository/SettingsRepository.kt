package com.pulseaudio.app.domain.repository

import com.pulseaudio.app.domain.audio.AudioProfile
import kotlinx.coroutines.flow.Flow

data class AppSettings(
    val audioProfile: AudioProfile = AudioProfile.DEFAULT,
    val audioSafetyEnabled: Boolean = true,
    val dynamicAccentEnabled: Boolean = true,
)

interface SettingsRepository {
    val settings: Flow<AppSettings>

    suspend fun setAudioProfile(profile: AudioProfile)

    suspend fun setAudioSafetyEnabled(enabled: Boolean)

    suspend fun setDynamicAccentEnabled(enabled: Boolean)
}
