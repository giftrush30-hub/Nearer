package com.nearer.app

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Applies the Sound Desk's live track controls to the selected clip preview.
 *
 * The processor keeps its filter and room-delay state between PCM buffers. Control values are
 * volatile so Compose can update them while ExoPlayer is playing without rebuilding the player.
 * The delay line is allocated only when the audio format is configured; queueInput performs no
 * per-frame allocations.
 */
@UnstableApi
internal class StudioPreviewPanAudioProcessor : BaseAudioProcessor() {
    @Volatile var pan: Float = 0f
    @Volatile var gain: Float = 1f
    @Volatile var durationMs: Long = 0L
    @Volatile var fadeInMs: Long = 0L
    @Volatile var fadeOutMs: Long = 0L
    @Volatile var lowGainDb: Float = 0f
    @Volatile var midGainDb: Float = 0f
    @Volatile var highGainDb: Float = 0f
    @Volatile var reverbMix: Float = 0f

    private var frameCursor = 0L
    private var lowAlpha = 0f
    private var highAlpha = 0f
    private var leftLow = 0f
    private var rightLow = 0f
    private var leftUpper = 0f
    private var rightUpper = 0f
    private var roomDelay = FloatArray(0)
    private var delayFrames = 0
    private var delayCursor = 0

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        if (inputAudioFormat.encoding != C.ENCODING_PCM_16BIT || inputAudioFormat.channelCount !in 1..2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        val rate = inputAudioFormat.sampleRate.coerceAtLeast(8_000)
        lowAlpha = exp((-2.0 * PI * 250.0 / rate).toFloat())
        highAlpha = exp((-2.0 * PI * 3_500.0 / rate).toFloat())
        delayFrames = (rate / 8).coerceAtLeast(1) // 125 ms room reflection
        roomDelay = FloatArray(delayFrames * 2)
        resetDspState()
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
        val low = 10.0.pow(lowGainDb.coerceIn(-12f, 12f).toDouble() / 20.0).toFloat()
        val mid = 10.0.pow(midGainDb.coerceIn(-12f, 12f).toDouble() / 20.0).toFloat()
        val high = 10.0.pow(highGainDb.coerceIn(-12f, 12f).toDouble() / 20.0).toFloat()
        val wet = reverbMix.coerceIn(0f, 0.35f)
        val dry = 1f - wet

        repeat(frames) { frameInBuffer ->
            val sourceLeft: Float
            val sourceRight: Float
            if (channels == 1) {
                val mono = inputBuffer.short.toInt() / 32768f
                sourceLeft = mono
                sourceRight = mono
            } else {
                sourceLeft = inputBuffer.short.toInt() / 32768f
                sourceRight = inputBuffer.short.toInt() / 32768f
            }

            val leftLowPass = updateLowPass(sourceLeft, true)
            val rightLowPass = updateLowPass(sourceRight, false)
            val leftUpperPass = updateUpperPass(sourceLeft, true)
            val rightUpperPass = updateUpperPass(sourceRight, false)
            val leftMidBand = leftUpperPass - leftLowPass
            val rightMidBand = rightUpperPass - rightLowPass
            val leftHighBand = sourceLeft - leftUpperPass
            val rightHighBand = sourceRight - rightUpperPass
            val shapedLeft = leftLowPass * low + leftMidBand * mid + leftHighBand * high
            val shapedRight = rightLowPass * low + rightMidBand * mid + rightHighBand * high

            val delayedIndex = delayCursor * 2
            val delayedLeft = roomDelay[delayedIndex]
            val delayedRight = roomDelay[delayedIndex + 1]
            // A quiet feedback return creates a short, bounded room tail without runaway gain.
            roomDelay[delayedIndex] = (shapedLeft + delayedLeft * 0.18f).coerceIn(-2f, 2f)
            roomDelay[delayedIndex + 1] = (shapedRight + delayedRight * 0.18f).coerceIn(-2f, 2f)
            delayCursor = (delayCursor + 1) % delayFrames

            val frame = frameCursor + frameInBuffer
            val envelope = studioAudioGainAtFrame(frame, totalFrames, gain, fadeInFrames, fadeOutFrames)
            val left = (shapedLeft * dry + delayedLeft * wet) * envelope * leftPan
            val right = (shapedRight * dry + delayedRight * wet) * envelope * rightPan
            output.putShort(toPcm16(left))
            output.putShort(toPcm16(right))
        }
        frameCursor += frames
        output.flip()
    }

    private fun updateLowPass(sample: Float, left: Boolean): Float {
        if (left) {
            leftLow += (1f - lowAlpha) * (sample - leftLow)
            return leftLow
        }
        rightLow += (1f - lowAlpha) * (sample - rightLow)
        return rightLow
    }

    private fun updateUpperPass(sample: Float, left: Boolean): Float {
        if (left) {
            leftUpper += (1f - highAlpha) * (sample - leftUpper)
            return leftUpper
        }
        rightUpper += (1f - highAlpha) * (sample - rightUpper)
        return rightUpper
    }

    private fun toPcm16(sample: Float): Short =
        (sample.coerceIn(-1f, 1f) * 32767f).roundToInt()
            .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()

    private fun resetDspState() {
        frameCursor = 0L
        leftLow = 0f
        rightLow = 0f
        leftUpper = 0f
        rightUpper = 0f
        roomDelay.fill(0f)
        delayCursor = 0
    }

    override fun onFlush() = resetDspState()

    override fun onReset() = resetDspState()
}
