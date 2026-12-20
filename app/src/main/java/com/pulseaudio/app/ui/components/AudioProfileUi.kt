package com.pulseaudio.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.pulseaudio.app.R
import com.pulseaudio.app.domain.audio.AudioProfile
import com.pulseaudio.app.domain.audio.AudioSafetyState

@Composable
fun audioProfileTitle(profile: AudioProfile): String = stringResource(
    when (profile) {
        AudioProfile.DAY -> R.string.audio_profile_day
        AudioProfile.NIGHT -> R.string.audio_profile_night
        AudioProfile.STEALTH -> R.string.audio_profile_stealth
        AudioProfile.HEADPHONE_COMFORT -> R.string.audio_profile_headphone_comfort
    },
)

@Composable
fun audioProfileDescription(profile: AudioProfile): String = stringResource(
    when (profile) {
        AudioProfile.DAY -> R.string.audio_profile_day_desc
        AudioProfile.NIGHT -> R.string.audio_profile_night_desc
        AudioProfile.STEALTH -> R.string.audio_profile_stealth_desc
        AudioProfile.HEADPHONE_COMFORT -> R.string.audio_profile_headphone_comfort_desc
    },
)

@Composable
fun audioSafetyStatusText(state: AudioSafetyState): String = stringResource(
    when {
        !state.supported -> R.string.audio_safety_unsupported
        !state.enabled -> R.string.audio_safety_inactive
        state.effectReady -> R.string.audio_safety_active
        else -> R.string.audio_safety_waiting
    },
)
