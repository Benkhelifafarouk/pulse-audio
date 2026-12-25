package com.pulseaudio.app.audio.safety

import android.content.Context
import android.media.audiofx.DynamicsProcessing
import android.media.audiofx.Equalizer
import android.media.audiofx.LoudnessEnhancer
import android.os.Build
import androidx.annotation.RequiresApi
import com.pulseaudio.app.domain.audio.AudioProfile
import com.pulseaudio.app.domain.audio.AudioSafetyBackend
import com.pulseaudio.app.domain.audio.AudioSafetyController
import com.pulseaudio.app.domain.audio.AudioSafetyState
import com.pulseaudio.app.domain.audio.FallbackDspMapping
import com.pulseaudio.app.domain.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Audio-safety controller with a real fallback chain, scoped to Pulse Audio's own playback
 * session (the audio session id ExoPlayer renders through).
 *
 * Backend order when safety is enabled:
 *  1. DynamicsProcessing (API 28+): input gain, 6-band pre-EQ, 4-band multiband compressor and
 *     limiter, all built from [AudioProfile].
 *  2. Fallback DSP when DynamicsProcessing is missing or rejected by the device:
 *       a. Explicit session gain attenuation ([AudioSafetyState.sessionGainDb]) which
 *          `PlaybackService` applies to `ExoPlayer.volume` (scaled further by the current
 *          track's optional trim). This is always computed, on every backend.
 *       b. `android.media.audiofx.Equalizer` on the same session, mapping the profile's tonal
 *          intent onto the device's bands (bass trim for Night/Stealth, softened highs for
 *          Headphone Comfort, mid boost for Voice).
 *       c. `LoudnessEnhancer` where supported, for a mild output trim.
 *     A fallback that cannot attach an Equalizer still runs the session gain, so the switch is
 *     never a dead control.
 *
 * Software processing cannot guarantee that sound will not leak out of headphones or avoid
 * noise fines; the UI states this explicitly.
 */
class Media3AudioSafetyController(
    context: Context,
    private val settingsRepository: SettingsRepository,
) : AudioSafetyController {

    @Suppress("unused")
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(AudioSafetyState())
    override val state: StateFlow<AudioSafetyState> = _state.asStateFlow()

    private var audioSessionId: Int? = null
    private var dynamicsEffect: DynamicsProcessing? = null
    private var equalizer: Equalizer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null

    init {
        scope.launch {
            val saved = settingsRepository.settings.first()
            _state.update {
                it.copy(
                    enabled = saved.audioSafetyEnabled,
                    profile = saved.audioProfile,
                    sessionGainDb = saved.audioProfile.fallbackSessionGainDb,
                )
            }
            rebuildEffect()
        }
    }

    override fun attach(audioSessionId: Int) {
        this.audioSessionId = audioSessionId
        rebuildEffect()
    }

    override fun detach() {
        audioSessionId = null
        releaseEffects()
        _state.update {
            it.copy(
                effectReady = false,
                backend = AudioSafetyBackend.NONE,
                equalizerReady = false,
                loudnessEnhancerReady = false,
            )
        }
    }

    override fun setEnabled(enabled: Boolean) {
        if (_state.value.enabled == enabled) return
        _state.update { it.copy(enabled = enabled, sessionGainDb = sessionGainFor(_state.value.profile, enabled)) }
        rebuildEffect()
        scope.launch { settingsRepository.setAudioSafetyEnabled(enabled) }
    }

    override fun setProfile(profile: AudioProfile) {
        if (_state.value.profile == profile) return
        _state.update {
            it.copy(profile = profile, sessionGainDb = sessionGainFor(profile, it.enabled))
        }
        rebuildEffect()
        scope.launch { settingsRepository.setAudioProfile(profile) }
    }

    override fun release() {
        releaseEffects()
        scope.cancel()
    }

    private fun sessionGainFor(profile: AudioProfile, enabled: Boolean): Float =
        FallbackDspMapping.sessionGainDb(profile, enabled)

    private fun rebuildEffect() {
        val current = _state.value
        val sessionId = audioSessionId
        releaseEffects()

        // The explicit session gain is always derived from the profile, independent of whether a
        // hardware effect exists. PlaybackService applies it to ExoPlayer.volume.
        val gainDb = sessionGainFor(current.profile, current.enabled)

        if (sessionId == null || !current.enabled) {
            _state.update {
                it.copy(
                    sessionGainDb = gainDb,
                    effectReady = false,
                    backend = AudioSafetyBackend.NONE,
                    equalizerReady = false,
                    loudnessEnhancerReady = false,
                    dynamicsAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P,
                )
            }
            return
        }

        // 1. Preferred backend: DynamicsProcessing.
        val dynamics = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            attachDynamics(sessionId, current.profile, current.enabled)
        } else {
            null
        }
        if (dynamics != null) {
            dynamicsEffect = dynamics
            _state.update {
                it.copy(
                    sessionGainDb = gainDb,
                    effectReady = true,
                    backend = AudioSafetyBackend.DYNAMICS,
                    dynamicsAvailable = true,
                    equalizerReady = false,
                    loudnessEnhancerReady = false,
                )
            }
            return
        }

        // 2. Fallback DSP: Equalizer bands + optional LoudnessEnhancer + explicit session gain.
        val fallbackEqualizer = attachEqualizer(sessionId, current.profile)
        val fallbackLoudness = attachLoudnessEnhancer(sessionId)
        equalizer = fallbackEqualizer
        loudnessEnhancer = fallbackLoudness
        _state.update {
            it.copy(
                sessionGainDb = gainDb,
                effectReady = true,
                backend = AudioSafetyBackend.FALLBACK,
                dynamicsAvailable = false,
                equalizerReady = fallbackEqualizer != null,
                loudnessEnhancerReady = fallbackLoudness != null,
            )
        }
    }

    private fun releaseEffects() {
        dynamicsEffect?.let { active ->
            runCatching { active.enabled = false }
            runCatching { active.release() }
        }
        dynamicsEffect = null
        equalizer?.let { active ->
            runCatching { active.enabled = false }
            runCatching { active.release() }
        }
        equalizer = null
        loudnessEnhancer?.let { active ->
            runCatching { active.enabled = false }
            runCatching { active.release() }
        }
        loudnessEnhancer = null
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun attachDynamics(sessionId: Int, profile: AudioProfile, enabled: Boolean): DynamicsProcessing? {
        val created = runCatching {
            DynamicsProcessing(
                sessionId,
                DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
                buildConfig(profile),
            )
        }.getOrNull() ?: return null
        val enabledApplied = runCatching { created.enabled = enabled }.isSuccess
        if (!enabledApplied) {
            runCatching { created.release() }
            return null
        }
        return created
    }

    /**
     * Maps [AudioProfile.fallbackEqGainsDb] (bass, mid, treble in dB) onto the device Equalizer's
     * actual bands: each device band is assigned the gain of the anchor band it is closest to
     * (80 Hz / 1 kHz / 8 kHz). Levels are clamped to the device's own millibel range.
     */
    private fun attachEqualizer(sessionId: Int, profile: AudioProfile): Equalizer? {
        val created = runCatching { Equalizer(0, sessionId) }.getOrNull() ?: return null
        val applied = runCatching { applyEqualizerBands(created, profile) }
        if (applied.isFailure) {
            runCatching { created.release() }
            return null
        }
        return created
    }

    private fun applyEqualizerBands(eq: Equalizer, profile: AudioProfile) {
        val range = eq.bandLevelRange
        val minMb = range[0].toInt()
        val maxMb = range[1].toInt()
        val bandCount = eq.numberOfBands.toInt()
        for (band in 0 until bandCount) {
            val centerHz = eq.getCenterFreq(band.toShort()).toFloat() / 1000f
            eq.setBandLevel(band.toShort(), FallbackDspMapping.bandLevelMb(profile, centerHz, minMb, maxMb))
        }
        eq.enabled = true
    }

    /**
     * LoudnessEnhancer is used as a gentle output trim only (never a boost): it is set to the
     * profile's fallback attenuation where the device supports it, so the tonal EQ and the
     * ExoPlayer volume scaling are backed by a third session-scoped effect.
     */
    private fun attachLoudnessEnhancer(sessionId: Int): LoudnessEnhancer? {
        val created = runCatching { LoudnessEnhancer(sessionId) }.getOrNull() ?: return null
        val applied = runCatching {
            created.setTargetGain(LOUDNESS_ENHANCER_TARGET_GAIN_MB)
            created.enabled = true
        }
        if (applied.isFailure) {
            runCatching { created.release() }
            return null
        }
        return created
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun buildConfig(profile: AudioProfile): DynamicsProcessing.Config {
        val preEq = DynamicsProcessing.Eq(true, true, EQ_FREQUENCIES.size).apply {
            EQ_FREQUENCIES.forEachIndexed { index, frequency ->
                setBand(
                    index,
                    DynamicsProcessing.EqBand(
                        true,
                        frequency,
                        profile.eqGainsDb.getOrElse(index) { 0f },
                    ),
                )
            }
        }

        val mbc = DynamicsProcessing.Mbc(true, true, MBC_FREQUENCIES.size).apply {
            MBC_FREQUENCIES.forEachIndexed { index, frequency ->
                setBand(
                    index,
                    DynamicsProcessing.MbcBand(
                        true,
                        frequency,
                        profile.mbcAttackMs,
                        profile.mbcReleaseMs,
                        profile.mbcRatio,
                        profile.mbcThresholdDb,
                        MBC_KNEE_WIDTH_DB,
                        MBC_NOISE_GATE_THRESHOLD_DB,
                        MBC_EXPANDER_RATIO,
                        0f,
                        profile.mbcPostGainDb,
                    ),
                )
            }
        }

        val limiter = DynamicsProcessing.Limiter(
            true,
            true,
            LIMITER_LINK_GROUP,
            profile.limiterAttackMs,
            profile.limiterReleaseMs,
            profile.limiterRatio,
            profile.limiterThresholdDb,
            profile.limiterPostGainDb,
        )

        return DynamicsProcessing.Config.Builder(
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            CHANNEL_COUNT,
            true,
            EQ_FREQUENCIES.size,
            true,
            MBC_FREQUENCIES.size,
            false,
            0,
            true,
        )
            .setInputGainAllChannelsTo(profile.inputGainDb)
            .setPreEqAllChannelsTo(preEq)
            .setMbcAllChannelsTo(mbc)
            .setLimiterAllChannelsTo(limiter)
            .build()
    }

    private companion object {
        const val CHANNEL_COUNT = 2
        const val LIMITER_LINK_GROUP = 0
        const val MBC_KNEE_WIDTH_DB = 6f
        const val MBC_NOISE_GATE_THRESHOLD_DB = -70f
        const val MBC_EXPANDER_RATIO = 1f

        /**
         * LoudnessEnhancer target gain in millibels. A small negative value trims output a little
         * further without silencing playback; the main attenuation stays in ExoPlayer.volume.
         */
        const val LOUDNESS_ENHANCER_TARGET_GAIN_MB = -300

        val EQ_FREQUENCIES = floatArrayOf(80f, 250f, 1_000f, 4_000f, 8_000f, 12_000f)
        val MBC_FREQUENCIES = floatArrayOf(120f, 500f, 2_000f, 6_000f)
    }
}
