package com.pulseaudio.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.pulseaudio.app.R
import com.pulseaudio.app.domain.audio.AudioProfile
import com.pulseaudio.app.domain.audio.AudioSafetyState

@Composable
fun audioProfileTitle(profile: AudioProfile): String = stringResource(
    when (profile) {
        AudioProfile.FLAT -> R.string.audio_profile_flat
        AudioProfile.NIGHT -> R.string.audio_profile_night
        AudioProfile.VOICE -> R.string.audio_profile_voice
        AudioProfile.WARM -> R.string.audio_profile_warm
        AudioProfile.BASS -> R.string.audio_profile_bass
    },
)

@Composable
fun audioProfileDescription(profile: AudioProfile): String = stringResource(
    when (profile) {
        AudioProfile.FLAT -> R.string.audio_profile_flat_desc
        AudioProfile.NIGHT -> R.string.audio_profile_night_desc
        AudioProfile.VOICE -> R.string.audio_profile_voice_desc
        AudioProfile.WARM -> R.string.audio_profile_warm_desc
        AudioProfile.BASS -> R.string.audio_profile_bass_desc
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
