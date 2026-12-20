package com.pulseaudio.app.domain.audio

import kotlinx.coroutines.flow.StateFlow

/**
 * Presets for the DynamicsProcessing safety chain. Gains are in dB, times in milliseconds.
 * Every profile keeps the limiter engaged when safety is enabled; the profiles only change
 * how much tonal shaping and dynamic control is applied before it.
 */
enum class AudioProfile(
    val key: String,
    /** Estimated relative software ceiling applied by the safety chain (dB, 0 = no extra trim). */
    val softwareCeilingDb: Float,
    /** Estimated low-end (bass) trim in dB; negative values reduce bass energy. */
    val bassTrimDb: Float,
    val inputGainDb: Float,
    val limiterThresholdDb: Float,
    val limiterRatio: Float,
    val limiterAttackMs: Float,
    val limiterReleaseMs: Float,
    val limiterPostGainDb: Float,
    /** Six pre-EQ bands: 80 Hz, 250 Hz, 1 kHz, 4 kHz, 8 kHz, 12 kHz. */
    val eqGainsDb: List<Float>,
    val mbcRatio: Float,
    val mbcThresholdDb: Float,
    val mbcAttackMs: Float,
    val mbcReleaseMs: Float,
    val mbcPostGainDb: Float,
) {
    DAY(
        key = "day",
        softwareCeilingDb = 0f,
        bassTrimDb = 0f,
        inputGainDb = 0f,
        limiterThresholdDb = -1.0f,
        limiterRatio = 20f,
        limiterAttackMs = 2f,
        limiterReleaseMs = 60f,
        limiterPostGainDb = 0f,
        eqGainsDb = listOf(0f, 0f, 0f, 0f, 0f, 0f),
        mbcRatio = 1.5f,
        mbcThresholdDb = -12f,
        mbcAttackMs = 15f,
        mbcReleaseMs = 250f,
        mbcPostGainDb = 0f,
    ),
    NIGHT(
        key = "night",
        softwareCeilingDb = -12f,
        bassTrimDb = -3.0f,
        inputGainDb = -3.0f,
        limiterThresholdDb = -4.0f,
        limiterRatio = 20f,
        limiterAttackMs = 5f,
        limiterReleaseMs = 120f,
        limiterPostGainDb = 0f,
        eqGainsDb = listOf(-3.0f, -1.5f, 0.5f, 1.0f, 0f, -1.0f),
        mbcRatio = 3.0f,
        mbcThresholdDb = -24f,
        mbcAttackMs = 20f,
        mbcReleaseMs = 350f,
        mbcPostGainDb = 0f,
    ),
    STEALTH(
        key = "stealth",
        softwareCeilingDb = -18f,
        bassTrimDb = -6.0f,
        inputGainDb = -6.0f,
        limiterThresholdDb = -8.0f,
        limiterRatio = 20f,
        limiterAttackMs = 3f,
        limiterReleaseMs = 100f,
        limiterPostGainDb = 0f,
        eqGainsDb = listOf(-6.0f, -3.0f, 0f, 1.0f, -1.0f, -2.0f),
        mbcRatio = 4.0f,
        mbcThresholdDb = -30f,
        mbcAttackMs = 10f,
        mbcReleaseMs = 200f,
        mbcPostGainDb = 0f,
    ),
    HEADPHONE_COMFORT(
        key = "headphone_comfort",
        softwareCeilingDb = -6f,
        bassTrimDb = -1.5f,
        inputGainDb = -2.0f,
        limiterThresholdDb = -3.0f,
        limiterRatio = 20f,
        limiterAttackMs = 4f,
        limiterReleaseMs = 90f,
        limiterPostGainDb = 0f,
        eqGainsDb = listOf(-1.5f, -0.5f, 0.5f, 1.0f, 0.5f, -1.0f),
        mbcRatio = 2.0f,
        mbcThresholdDb = -18f,
        mbcAttackMs = 20f,
        mbcReleaseMs = 220f,
        mbcPostGainDb = 0f,
    );

    companion object {
        val DEFAULT: AudioProfile = NIGHT

        /** Keys persisted by 0.1.0 builds, mapped onto the closest current preset. */
        private val LEGACY_KEYS: Map<String, AudioProfile> = mapOf(
            "flat" to DAY,
            "voice" to HEADPHONE_COMFORT,
            "warm" to HEADPHONE_COMFORT,
            "bass" to DAY,
        )

        fun fromKey(key: String?): AudioProfile = when {
            key == null -> DEFAULT
            key in LEGACY_KEYS -> LEGACY_KEYS.getValue(key)
            else -> entries.firstOrNull { it.key == key } ?: DEFAULT
        }
    }
}

data class AudioSafetyState(
    val enabled: Boolean = true,
    val profile: AudioProfile = AudioProfile.DEFAULT,
    /** False on devices/API levels where DynamicsProcessing cannot be created. */
    val supported: Boolean = true,
    /** True while an audio effect is attached to a live playback audio session. */
    val effectReady: Boolean = false,
) {
    val protectionActive: Boolean get() = enabled && supported && effectReady
}

/**
 * Phase-stable contract for the safety chain. UI and future automation code depend only on
 * this interface; the Media3/DynamicsProcessing implementation lives in `audio.safety`.
 */
interface AudioSafetyController {
    val state: StateFlow<AudioSafetyState>

    /** Called by the playback service with the ExoPlayer audio session id. */
    fun attach(audioSessionId: Int)

    /** Called when the playback service is destroyed. */
    fun detach()

    fun setEnabled(enabled: Boolean)

    fun setProfile(profile: AudioProfile)

    fun release()
}
