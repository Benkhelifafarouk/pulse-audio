package com.pulseaudio.app.domain.audio

/**
 * Pure mapping helpers for the fallback DSP chain. Keeping the band maths out of the Android
 * `Equalizer` wrapper lets the behaviour be unit-tested without an audio session.
 */
object FallbackDspMapping {

    /** Device EQ bands below this frequency use the bass gain, below the high split use mid. */
    const val ANCHOR_SPLIT_LOW_HZ = 400f
    const val ANCHOR_SPLIT_HIGH_HZ = 4_000f

    /** Largest attenuation the fallback chain ever asks for (dB). */
    const val MIN_SESSION_GAIN_DB = -24f

    /** Session attenuation in dB for [profile] when safety is [enabled]. */
    fun sessionGainDb(profile: AudioProfile, enabled: Boolean): Float =
        if (enabled) profile.fallbackSessionGainDb else 0f

    /** Linear ExoPlayer volume for [profile] when safety is [enabled]. */
    fun sessionVolume(profile: AudioProfile, enabled: Boolean): Float =
        if (enabled) profile.fallbackVolume else 1f

    /** Linear volume for an optional per-track trim in dB (clamped to -24..0). */
    fun trackVolume(trackGainDb: Float): Float =
        AudioProfile.dbToLinear(trackGainDb.coerceIn(MIN_SESSION_GAIN_DB, 0f))

    /**
     * Anchor index (0 = bass, 1 = mid, 2 = treble) for a device Equalizer band centered at
     * [centerHz].
     */
    fun anchorIndexFor(centerHz: Float): Int = when {
        centerHz < ANCHOR_SPLIT_LOW_HZ -> 0
        centerHz < ANCHOR_SPLIT_HIGH_HZ -> 1
        else -> 2
    }

    /**
     * Millibel level for a device band centered at [centerHz], clamped to the device range
     * [minMb]..[maxMb].
     */
    fun bandLevelMb(profile: AudioProfile, centerHz: Float, minMb: Int, maxMb: Int): Short {
        val anchor = anchorIndexFor(centerHz)
        val gainDb = profile.fallbackEqGainsDb.getOrElse(anchor) { 0f }
        val target = Math.round(gainDb * 100f)
        return target.coerceIn(minMb, maxMb).toShort()
    }
}
