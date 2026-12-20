package com.pulseaudio.app.audio.service

import android.content.Context
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink

/**
 * Pins ExoPlayer's audio sink to a known audio session id. That lets
 * [com.pulseaudio.app.audio.safety.Media3AudioSafetyController] attach a DynamicsProcessing
 * effect to the exact session the player renders through.
 */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
class SessionRenderersFactory(
    context: Context,
    private val audioSessionId: Int,
) : DefaultRenderersFactory(context) {

    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioTrackPlaybackParams: Boolean,
    ): AudioSink {
        return DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(enableFloatOutput)
            .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
            .build()
            .apply { setAudioSessionId(audioSessionId) }
    }
}
