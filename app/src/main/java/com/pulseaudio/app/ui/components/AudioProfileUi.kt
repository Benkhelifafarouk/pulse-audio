package com.pulseaudio.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.pulseaudio.app.R
import com.pulseaudio.app.core.util.TextUtils
import com.pulseaudio.app.domain.audio.AudioProfile
import com.pulseaudio.app.domain.audio.AudioSafetyBackend
import com.pulseaudio.app.domain.audio.AudioSafetyState

@Composable
fun audioProfileTitle(profile: AudioProfile): String = stringResource(
    when (profile) {
        AudioProfile.DAY -> R.string.audio_profile_day
        AudioProfile.NIGHT -> R.string.audio_profile_night
        AudioProfile.STEALTH -> R.string.audio_profile_stealth
        AudioProfile.HEADPHONE_COMFORT -> R.string.audio_profile_headphone_comfort
        AudioProfile.VOICE -> R.string.audio_profile_voice
    },
)

@Composable
fun audioProfileDescription(profile: AudioProfile): String = stringResource(
    when (profile) {
        AudioProfile.DAY -> R.string.audio_profile_day_desc
        AudioProfile.NIGHT -> R.string.audio_profile_night_desc
        AudioProfile.STEALTH -> R.string.audio_profile_stealth_desc
        AudioProfile.HEADPHONE_COMFORT -> R.string.audio_profile_headphone_comfort_desc
        AudioProfile.VOICE -> R.string.audio_profile_voice_desc
    },
)

/**
 * Short status label shown next to the safety switch. It names the backend that is actually
 * attached: DynamicsProcessing, the software Fallback DSP, or none.
 */
@Composable
fun audioSafetyStatusText(state: AudioSafetyState): String = stringResource(
    when {
        !state.enabled -> R.string.audio_safety_inactive
        state.protectionActive && state.backend == AudioSafetyBackend.DYNAMICS -> R.string.audio_safety_active
        state.protectionActive && state.backend == AudioSafetyBackend.FALLBACK -> R.string.audio_safety_fallback_active
        else -> R.string.audio_safety_waiting
    },
)

/**
 * Longer, honest explanation of what the fallback chain is doing right now. Shown under the
 * status badge so a "Fallback DSP" state is never mistaken for full DynamicsProcessing.
 */
@Composable
fun audioSafetyStatusDetail(state: AudioSafetyState): String = when {
    !state.enabled -> stringResource(R.string.audio_safety_body)
    state.protectionActive && state.backend == AudioSafetyBackend.DYNAMICS -> stringResource(R.string.audio_safety_body)
    state.protectionActive && state.backend == AudioSafetyBackend.FALLBACK -> {
        val gain = TextUtils.formatDb(state.sessionGainDb)
        if (state.equalizerReady) {
            stringResource(
                R.string.audio_safety_fallback_detail,
                gain,
                if (state.loudnessEnhancerReady) stringResource(R.string.audio_safety_fallback_loudness) else "",
            )
        } else {
            stringResource(R.string.audio_safety_fallback_no_equalizer, gain)
        }
    }
    else -> stringResource(R.string.audio_safety_unsupported)
}

/** Accent color used for the backend badge: green for DynamicsProcessing, amber for fallback. */
@Composable
fun audioSafetyStatusColor(state: AudioSafetyState): androidx.compose.ui.graphics.Color = when {
    !state.enabled -> androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
    state.protectionActive && state.backend == AudioSafetyBackend.DYNAMICS -> androidx.compose.material3.MaterialTheme.colorScheme.primary
    state.protectionActive && state.backend == AudioSafetyBackend.FALLBACK -> com.pulseaudio.app.ui.theme.PulseWarning
    else -> androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
}
