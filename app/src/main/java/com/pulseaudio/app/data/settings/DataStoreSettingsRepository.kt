package com.pulseaudio.app.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.pulseaudio.app.core.AppConstants
import com.pulseaudio.app.domain.audio.AudioProfile
import com.pulseaudio.app.domain.model.VisualTheme
import com.pulseaudio.app.domain.repository.AppSettings
import com.pulseaudio.app.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.pulseSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = AppConstants.SETTINGS_DATASTORE,
)

class DataStoreSettingsRepository(context: Context) : SettingsRepository {

    private val dataStore = context.applicationContext.pulseSettingsDataStore

    override val settings: Flow<AppSettings> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { preferences ->
            AppSettings(
                audioProfile = AudioProfile.fromKey(preferences[KEY_AUDIO_PROFILE]),
                audioSafetyEnabled = preferences[KEY_AUDIO_SAFETY_ENABLED] ?: true,
                dynamicAccentEnabled = preferences[KEY_DYNAMIC_ACCENT_ENABLED] ?: true,
                visualTheme = VisualTheme.fromKey(preferences[KEY_VISUAL_THEME]),
            )
        }

    override suspend fun setAudioProfile(profile: AudioProfile) {
        dataStore.edit { it[KEY_AUDIO_PROFILE] = profile.key }
    }

    override suspend fun setAudioSafetyEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_AUDIO_SAFETY_ENABLED] = enabled }
    }

    override suspend fun setDynamicAccentEnabled(enabled: Boolean) {
        dataStore.edit { it[KEY_DYNAMIC_ACCENT_ENABLED] = enabled }
    }

    override suspend fun setVisualTheme(theme: VisualTheme) {
        dataStore.edit {
            it[KEY_VISUAL_THEME] = theme.key
            it[KEY_DYNAMIC_ACCENT_ENABLED] = false
        }
    }

    private companion object {
        val KEY_VISUAL_THEME = stringPreferencesKey("visual_theme")
        val KEY_AUDIO_PROFILE = stringPreferencesKey("audio_profile")
        val KEY_AUDIO_SAFETY_ENABLED = booleanPreferencesKey("audio_safety_enabled")
        val KEY_DYNAMIC_ACCENT_ENABLED = booleanPreferencesKey("dynamic_accent_enabled")
    }
}
