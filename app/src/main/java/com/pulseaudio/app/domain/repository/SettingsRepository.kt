package com.pulseaudio.app.domain.repository

import com.pulseaudio.app.domain.audio.AudioProfile
import com.pulseaudio.app.domain.model.VisualTheme
import kotlinx.coroutines.flow.Flow

data class AppSettings(
    val audioProfile: AudioProfile = AudioProfile.DEFAULT,
    val audioSafetyEnabled: Boolean = true,
    val dynamicAccentEnabled: Boolean = true,
    val visualTheme: VisualTheme = VisualTheme.DEFAULT,
)

interface SettingsRepository {
    val settings: Flow<AppSettings>

    suspend fun setAudioProfile(profile: AudioProfile)

    suspend fun setAudioSafetyEnabled(enabled: Boolean)

    suspend fun setDynamicAccentEnabled(enabled: Boolean)

    /** Select a full palette and turn off cover accents so the selected colors are visible. */
    suspend fun setVisualTheme(theme: VisualTheme)
}
