package com.pulseaudio.app.audio.safety

import android.content.Context
import android.media.audiofx.DynamicsProcessing
import android.os.Build
import androidx.annotation.RequiresApi
import com.pulseaudio.app.domain.audio.AudioProfile
import com.pulseaudio.app.domain.audio.AudioSafetyController
import com.pulseaudio.app.domain.audio.AudioSafetyState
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
 * DynamicsProcessing-backed implementation of [AudioSafetyController].
 *
 * DynamicsProcessing exists from API 28. On older devices (API 26-27) or devices whose audio
 * HAL rejects the effect, [AudioSafetyState.supported] becomes false and playback continues
 * untouched. Effect creation is best-effort and never crashes playback.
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
    private var effect: DynamicsProcessing? = null

    init {
        scope.launch {
            val saved = settingsRepository.settings.first()
            _state.update {
                it.copy(enabled = saved.audioSafetyEnabled, profile = saved.audioProfile)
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
        releaseEffect()
        _state.update { it.copy(effectReady = false) }
    }

    override fun setEnabled(enabled: Boolean) {
        if (_state.value.enabled == enabled) return
        _state.update { it.copy(enabled = enabled) }
        rebuildEffect()
        scope.launch { settingsRepository.setAudioSafetyEnabled(enabled) }
    }

    override fun setProfile(profile: AudioProfile) {
        if (_state.value.profile == profile) return
        _state.update { it.copy(profile = profile) }
        rebuildEffect()
        scope.launch { settingsRepository.setAudioProfile(profile) }
    }

    override fun release() {
        releaseEffect()
        scope.cancel()
    }

    private fun rebuildEffect() {
        val sessionId = audioSessionId
        releaseEffect()

        if (sessionId == null) {
            // Session not attached yet; keep the capability flag optimistic on API 28+.
            _state.update { it.copy(effectReady = false, supported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) }
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            _state.update { it.copy(effectReady = false, supported = false) }
            return
        }

        val current = _state.value
        val created = runCatching { createEffect(sessionId, current.profile) }.getOrNull()
        if (created == null) {
            _state.update { it.copy(effectReady = false, supported = false) }
            return
        }
        val enabledApplied = runCatching { created.enabled = current.enabled }.isSuccess
        if (!enabledApplied) {
            runCatching { created.release() }
            _state.update { it.copy(effectReady = false, supported = false) }
            return
        }
        effect = created
        _state.update { it.copy(effectReady = true, supported = true) }
    }

    private fun releaseEffect() {
        effect?.let { active ->
            runCatching { active.enabled = false }
            runCatching { active.release() }
        }
        effect = null
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun createEffect(sessionId: Int, profile: AudioProfile): DynamicsProcessing {
        val config = buildConfig(profile)
        return DynamicsProcessing(
            sessionId,
            DynamicsProcessing.VARIANT_FAVOR_FREQUENCY_RESOLUTION,
            config,
        )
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

        val EQ_FREQUENCIES = floatArrayOf(80f, 250f, 1_000f, 4_000f, 8_000f, 12_000f)
        val MBC_FREQUENCIES = floatArrayOf(120f, 500f, 2_000f, 6_000f)
    }
}
