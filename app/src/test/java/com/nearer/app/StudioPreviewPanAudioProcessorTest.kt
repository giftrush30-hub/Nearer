package com.nearer.app

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(UnstableApi::class)
class StudioPreviewPanAudioProcessorTest {
    private fun render(
        processor: StudioPreviewPanAudioProcessor,
        samples: ShortArray,
        channels: Int
    ): ShortArray {
        processor.configure(AudioProcessor.AudioFormat(48_000, channels, C.ENCODING_PCM_16BIT))
        processor.flush()
        val input = ByteBuffer.allocateDirect(samples.size * 2).order(ByteOrder.nativeOrder())
        samples.forEach { input.putShort(it) }
        input.flip()
        processor.queueInput(input)
        val output = processor.output
        val result = ShortArray(output.remaining() / 2) { output.short }
        processor.reset()
        return result
    }

    @Test fun hardLeftAndRightPanKeepChosenSideAndMuteTheOther() {
        val input = shortArrayOf(12_000, 12_000, -8_000, -8_000)
        val processor = StudioPreviewPanAudioProcessor()

        processor.pan = -1f
        val left = render(processor, input, channels = 2)
        assertEquals(12_000, left[0].toInt())
        assertEquals(0, left[1].toInt())
        assertEquals(-8_000, left[2].toInt())
        assertEquals(0, left[3].toInt())

        processor.pan = 1f
        val right = render(processor, input, channels = 2)
        assertEquals(0, right[0].toInt())
        assertEquals(12_000, right[1].toInt())
        assertEquals(0, right[2].toInt())
        assertEquals(-8_000, right[3].toInt())
    }

    @Test fun monoPreviewBecomesStereoAndKeepsCentreBalance() {
        val processor = StudioPreviewPanAudioProcessor()
        processor.pan = 0f
        val output = render(processor, shortArrayOf(1_000, -2_000, 3_000), channels = 1)

        assertEquals(6, output.size)
        assertEquals(1_000, output[0].toInt())
        assertEquals(1_000, output[1].toInt())
        assertEquals(-2_000, output[2].toInt())
        assertEquals(-2_000, output[3].toInt())
        assertEquals(3_000, output[4].toInt())
        assertEquals(3_000, output[5].toInt())
    }

    @Test fun changingPanChangesTheNextAudioBufferWithoutRecreatingProcessor() {
        val processor = StudioPreviewPanAudioProcessor()
        processor.pan = -1f
        val left = render(processor, shortArrayOf(9_000, 9_000), channels = 2)
        processor.pan = 1f
        val right = render(processor, shortArrayOf(9_000, 9_000), channels = 2)

        assertEquals(9_000, left[0].toInt())
        assertEquals(0, left[1].toInt())
        assertEquals(0, right[0].toInt())
        assertEquals(9_000, right[1].toInt())
    }
    @Test fun liveGainIsAppliedToClipPreviewSamples() {
        val processor = StudioPreviewPanAudioProcessor()
        processor.gain = 0.5f
        val output = render(processor, shortArrayOf(10_000, 10_000), channels = 2)
        assertEquals(5_000, output[0].toInt())
        assertEquals(5_000, output[1].toInt())
    }

    @Test fun fadeInEnvelopeStartsQuietAndRisesDuringClipPreview() {
        val processor = StudioPreviewPanAudioProcessor()
        processor.durationMs = 1_000L
        processor.fadeInMs = 1_000L
        val samples = ShortArray(48_000 * 2) { 10_000 }
        val output = render(processor, samples, channels = 2)
        assertEquals(0, output[0].toInt())
        assertEquals(0, output[1].toInt())
        assertEquals(7_071, output[24_000 * 2].toInt())
        assertEquals(7_071, output[24_000 * 2 + 1].toInt())
    }


    @Test fun liveLowBandBoostChangesThePreviewTone() {
        val processor = StudioPreviewPanAudioProcessor()
        processor.lowGainDb = 6f
        val samples = ShortArray(48_000 * 2) { 10_000 }
        val output = render(processor, samples, channels = 2)
        // After the low-pass settles, a +6 dB low shelf is approximately twice the amplitude.
        assertTrue(output[output.size - 2].toInt() > 18_000)
        assertTrue(output[output.size - 1].toInt() > 18_000)
    }

    @Test fun roomPreviewReturnsAQuietDelayedReflection() {
        val processor = StudioPreviewPanAudioProcessor()
        processor.reverbMix = 0.35f
        val samples = ShortArray(6_001 * 2)
        samples[0] = 12_000
        samples[1] = 12_000
        val output = render(processor, samples, channels = 2)
        // The room reflection returns after the fixed 125 ms delay at 48 kHz.
        assertTrue(output[6_000 * 2].toInt() > 3_000)
        assertTrue(output[6_000 * 2 + 1].toInt() > 3_000)
    }


    private fun stereoTone(frequencyHz: Double, frames: Int = 48_000): ShortArray {
        val samples = ShortArray(frames * 2)
        repeat(frames) { frame ->
            val sample = (5_000.0 * kotlin.math.sin(2.0 * Math.PI * frequencyHz * frame / 48_000.0)).toInt().toShort()
            samples[frame * 2] = sample
            samples[frame * 2 + 1] = sample
        }
        return samples
    }

    private fun rms(samples: ShortArray, startFrame: Int): Double {
        var sum = 0.0
        var count = 0
        for (frame in startFrame until samples.size / 2) {
            val left = samples[frame * 2].toDouble()
            val right = samples[frame * 2 + 1].toDouble()
            sum += left * left + right * right
            count += 2
        }
        return kotlin.math.sqrt(sum / count)
    }

    @Test fun middleBandBoostChangesOneKilohertzTone() {
        val input = stereoTone(1_000.0)
        val processor = StudioPreviewPanAudioProcessor().apply { midGainDb = 6f }
        val output = render(processor, input, channels = 2)
        assertTrue(rms(output, 12_000) > rms(input, 12_000) * 1.8)
    }

    @Test fun highBandBoostChangesEightKilohertzTone() {
        val input = stereoTone(8_000.0)
        val processor = StudioPreviewPanAudioProcessor().apply { highGainDb = 6f }
        val output = render(processor, input, channels = 2)
        assertTrue(rms(output, 12_000) > rms(input, 12_000) * 1.8)
    }


}
