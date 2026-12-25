package com.pulseaudio.app.domain.audio

import kotlinx.coroutines.flow.StateFlow

/**
 * Presets for the audio-safety chain. Gains are in dB, times in milliseconds.
 *
 * Every profile is honoured by two backends:
 *  - DynamicsProcessing (API 28+): input gain, 6-band pre-EQ, 4-band multiband compressor, limiter.
 *  - Fallback DSP: explicit ExoPlayer session gain ([softwareCeilingDb] + [inputGainDb]) plus a
 *    device Equalizer that mirrors the same tonal intent (bass trim, harsh-high softening, mid
 *    boost for voice).
 *
 * [voiceProfile] marks the speech-clarity preset (mid boost, gentle highs). It is what the legacy
 * "voice" key maps onto, so a stored 0.1.x choice still boosts mids on every backend.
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
    /** True for the speech-clarity preset (voice: boosted mids, softened sibilance). */
    val voiceProfile: Boolean = false,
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
    ),
    VOICE(
        key = "voice",
        softwareCeilingDb = -6f,
        bassTrimDb = -3.0f,
        inputGainDb = -2.0f,
        limiterThresholdDb = -3.0f,
        limiterRatio = 20f,
        limiterAttackMs = 4f,
        limiterReleaseMs = 90f,
        limiterPostGainDb = 0f,
        eqGainsDb = listOf(-2.0f, 0f, 4.0f, 3.0f, 0.5f, -1.5f),
        mbcRatio = 2.0f,
        mbcThresholdDb = -18f,
        mbcAttackMs = 20f,
        mbcReleaseMs = 220f,
        mbcPostGainDb = 0f,
        voiceProfile = true,
    );

    /**
     * Total session attenuation the fallback DSP asks ExoPlayer to apply, in dB (never positive).
     * It combines the profile's estimated ceiling with its input gain, capped at 24 dB so a
     * fallback never drives the session to complete silence.
     */
    val fallbackSessionGainDb: Float
        get() = (softwareCeilingDb + inputGainDb).coerceIn(MIN_FALLBACK_GAIN_DB, 0f)

    /** Linear ExoPlayer volume for this profile's fallback attenuation. */
    val fallbackVolume: Float get() = dbToLinear(fallbackSessionGainDb)

    /**
     * Three-band tonal shaping for the fallback Equalizer, in dB: [bass, mid, treble].
     * The bands mirror the intent of [eqGainsDb] on a device EQ that only exposes 3-5 bands.
     */
    val fallbackEqGainsDb: List<Float>
        get() = when (this) {
            // Trim bass on Night / Stealth, keep the rest neutral.
            NIGHT -> listOf(bassTrimDb, 0.5f, -1.0f)
            STEALTH -> listOf(bassTrimDb, 0f, -2.0f)
            // Soften harsh highs, trim the low end slightly.
            HEADPHONE_COMFORT -> listOf(bassTrimDb, 0.5f, -3.0f)
            // Boost mids and presence for speech clarity, cut rumble and sibilance.
            VOICE -> listOf(-3.0f, 4.0f, -1.5f)
            // Day stays flat.
            DAY -> listOf(0f, 0f, 0f)
        }

    companion object {
        val DEFAULT: AudioProfile = NIGHT

        /** Fallback attenuation never exceeds 24 dB (about 6 % of full scale). */
        const val MIN_FALLBACK_GAIN_DB = -24f

        /** Keys persisted by 0.1.0 builds, mapped onto the closest current preset. */
        private val LEGACY_KEYS: Map<String, AudioProfile> = mapOf(
            "flat" to DAY,
            "voice" to VOICE,
            "warm" to HEADPHONE_COMFORT,
            "bass" to DAY,
        )

        fun fromKey(key: String?): AudioProfile = when {
            key == null -> DEFAULT
            key in LEGACY_KEYS -> LEGACY_KEYS.getValue(key)
            else -> entries.firstOrNull { it.key == key } ?: DEFAULT
        }

        /** Converts a dB value to a linear amplitude multiplier. */
        fun dbToLinear(db: Float): Float = Math.pow(10.0, db / 20.0).toFloat()
    }
}

/** Which audio backend is currently attached to the playback session. */
enum class AudioSafetyBackend {
    /** Nothing is attached (safety disabled, or no playback session yet). */
    NONE,

    /** Hardware DynamicsProcessing (input gain, pre-EQ, multiband compressor, limiter). */
    DYNAMICS,

    /** Software fallback: ExoPlayer session gain + device Equalizer (+ LoudnessEnhancer). */
    FALLBACK,
}

data class AudioSafetyState(
    val enabled: Boolean = true,
    val profile: AudioProfile = AudioProfile.DEFAULT,
    /** True while an audio effect is attached to a live playback audio session. */
    val effectReady: Boolean = false,
    /** Backend currently attached to the session. */
    val backend: AudioSafetyBackend = AudioSafetyBackend.NONE,
    /** True when DynamicsProcessing exists on this device/API level. */
    val dynamicsAvailable: Boolean = true,
    /** True when the fallback device Equalizer was successfully attached. */
    val equalizerReady: Boolean = false,
    /** True when LoudnessEnhancer was successfully attached to the session. */
    val loudnessEnhancerReady: Boolean = false,
    /**
     * Explicit session attenuation (dB, <= 0) the player must apply. It is always populated when
     * [enabled] is true, on every backend, so the software ceiling never depends on a hardware
     * effect being available.
     */
    val sessionGainDb: Float = AudioProfile.DEFAULT.fallbackSessionGainDb,
) {
    /** Linear volume the player should apply (1.0 when safety is disabled). */
    val sessionVolume: Float
        get() = if (enabled) AudioProfile.dbToLinear(sessionGainDb) else 1f

    /** True when any backend (DynamicsProcessing or the software fallback) is attached. */
    val protectionActive: Boolean
        get() = enabled && effectReady && backend != AudioSafetyBackend.NONE

    /** True when DynamicsProcessing is not attached and the software fallback is doing the work. */
    val isFallback: Boolean
        get() = protectionActive && backend == AudioSafetyBackend.FALLBACK
}

/**
 * Phase-stable contract for the safety chain. UI and future automation code depend only on
 * this interface; the Media3/DynamicsProcessing + fallback implementation lives in `audio.safety`.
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
