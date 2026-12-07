package com.nearer.app

import android.content.Context
import androidx.media3.common.audio.ToInt16PcmAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink

/**
 * Keeps the audio preview's PCM processor in ExoPlayer's normal playback pipeline.
 * Float/encoded formats are converted to PCM16 before the live stereo balance processor.
 */
@UnstableApi
internal class StudioPreviewAudioRenderersFactory(
    context: Context,
    private val panProcessor: StudioPreviewPanAudioProcessor
) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioOutputPlaybackParams: Boolean
    ): AudioSink {
        return DefaultAudioSink.Builder(context)
            .setEnableFloatOutput(false)
            .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
            .setAudioProcessors(arrayOf(ToInt16PcmAudioProcessor(), panProcessor))
            .build()
    }
}
