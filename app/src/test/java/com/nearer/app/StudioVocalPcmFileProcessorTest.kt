package com.nearer.app

import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.file.Files
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@androidx.media3.common.util.UnstableApi
class StudioVocalPcmFileProcessorTest {
    @Test fun processesDiskBackedVoiceWithoutChangingFrameCountOrClipping() {
        val directory = Files.createTempDirectory("nearer-voice-polish").toFile()
        val frames = 8_192
        val original = File(directory, "original.f32")
        val sourceBytes = ByteBuffer.allocate(frames * 8).order(ByteOrder.LITTLE_ENDIAN)
        repeat(frames) { frame ->
            val sample = (0.42 * sin(2.0 * PI * 7_000.0 * frame / 48_000.0)).toFloat()
            sourceBytes.putFloat(sample).putFloat(sample)
        }
        FileOutputStream(original).use { it.write(sourceBytes.array()) }

        val source = StudioDecodedPcmInfo(
            file = original,
            sampleRate = 48_000,
            frameCount = frames.toLong(),
            sourceSampleRate = 48_000,
            sourceChannels = 2
        )
        val processed = StudioVocalPcmFileProcessor.process(
            source = source,
            outputDirectory = directory,
            profile = StudioVocalProfile.WARM_CONDENSER
        )

        assertEquals(frames.toLong(), processed.frameCount)
        assertEquals(frames * 8L, processed.file.length())
        val outputBytes = processed.file.readBytes()
        val output = ByteBuffer.wrap(outputBytes).order(ByteOrder.LITTLE_ENDIAN)
        var peak = 0f
        var changedSamples = 0
        repeat(frames * 2) { index ->
            val sample = output.float
            assertTrue(sample.isFinite())
            peak = maxOf(peak, abs(sample))
            val originalSample = sourceBytes.duplicate().order(ByteOrder.LITTLE_ENDIAN).getFloat(index * 4)
            if (abs(sample - originalSample) > 0.0005f) changedSamples++
        }
        assertTrue("The selected voice preset should process the source samples", changedSamples > frames)
        assertTrue("Processed samples must stay within normalized full scale", peak <= 1f)
        assertTrue("Original media must remain unchanged", original.length() == frames * 8L)

        processed.file.delete()
        original.delete()
        directory.deleteRecursively()
    }
}
