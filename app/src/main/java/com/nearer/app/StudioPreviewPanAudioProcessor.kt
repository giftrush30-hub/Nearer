package com.nearer.app

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/**
 * Applies the mixer's left/right balance during clip preview.
 *
 * The processor is shared with the preview player and reads [pan] for each PCM buffer, so
 * moving the balance slider changes the sound without restarting playback. Mono clips are
 * expanded to stereo just like the offline mix processor. Other channel layouts pass through.
 */
@UnstableApi
internal class StudioPreviewPanAudioProcessor : BaseAudioProcessor() {
    @Volatile
    var pan: Float = 0f
    @Volatile
    var gain: Float = 1f
    @Volatile
    var durationMs: Long = 0L
    @Volatile
    var fadeInMs: Long = 0L
    @Volatile
    var fadeOutMs: Long = 0L

    private var frameCursor = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount !in 1..2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return AudioProcessor.AudioFormat(inputAudioFormat.sampleRate, 2, C.ENCODING_PCM_16BIT)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val channels = inputAudioFormat.channelCount
        val frameBytes = channels * 2
        val frames = inputBuffer.remaining() / frameBytes
        if (frames <= 0) return

        val output = replaceOutputBuffer(frames * 4)
        val (leftPan, rightPan) = studioAudioPanFactors(pan)
        val sampleRate = inputAudioFormat.sampleRate
        val totalFrames = studioAudioMillisecondsToFrames(durationMs, sampleRate)
        val fadeInFrames = studioAudioMillisecondsToFrames(fadeInMs, sampleRate)
        val fadeOutFrames = studioAudioMillisecondsToFrames(fadeOutMs, sampleRate)
        repeat(frames) { frameInBuffer ->
            val envelope = studioAudioGainAtFrame(
                frameCursor + frameInBuffer, totalFrames, gain, fadeInFrames, fadeOutFrames
            )
            if (channels == 1) {
                val mono = inputBuffer.short.toInt()
                output.putShort(applyPan(mono, envelope * leftPan))
                output.putShort(applyPan(mono, envelope * rightPan))
            } else {
                output.putShort(applyPan(inputBuffer.short.toInt(), envelope * leftPan))
                output.putShort(applyPan(inputBuffer.short.toInt(), envelope * rightPan))
            }
        }
        frameCursor += frames
        output.flip()
    }

    override fun onFlush() { frameCursor = 0L }

    override fun onReset() { frameCursor = 0L }

    private fun applyPan(sample: Int, gain: Float): Short =
        (sample * gain.coerceIn(0f, 1f))
            .roundToInt()
            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
            .toShort()
}
