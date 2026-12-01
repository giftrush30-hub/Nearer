package com.nearer.app

import android.annotation.SuppressLint
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.cancellation.CancellationException

/**
 * Applies the existing Media3 vocal-polish processor to one disk-backed stereo Float PCM source.
 * Processing is block-streamed: neither the source recording nor the processed recording is
 * loaded fully into memory. The caller owns deletion of the returned temporary file.
 */
@UnstableApi
internal object StudioVocalPcmFileProcessor {
    private const val BYTES_PER_STEREO_FLOAT_FRAME = 8

    @SuppressLint("UsableSpace") // Conservatively require immediately free space for the extra temporary PCM copy.
    fun process(
        source: StudioDecodedPcmInfo,
        outputDirectory: File,
        profile: StudioVocalProfile,
        isCancelled: () -> Boolean = { false },
        onProgress: (Long, Long) -> Unit = { _, _ -> }
    ): StudioDecodedPcmInfo {
        require(source.sampleRate in StudioAudioMixPlanner.MIN_SAMPLE_RATE..StudioAudioMixPlanner.MAX_SAMPLE_RATE)
        require(source.frameCount > 0L) { "The voice source contains no audio frames." }
        require(source.frameCount <= Long.MAX_VALUE / BYTES_PER_STEREO_FLOAT_FRAME)
        val expectedBytes = source.frameCount * BYTES_PER_STEREO_FLOAT_FRAME
        require(source.file.isFile && source.file.length() >= expectedBytes) {
            "The decoded voice source is incomplete."
        }
        require(outputDirectory.exists() || outputDirectory.mkdirs()) {
            "Could not create the voice-processing work folder."
        }
        require(outputDirectory.usableSpace >= expectedBytes) {
            "There is not enough free storage for the processed voice track."
        }

        val outputFile = File.createTempFile("studio-voice-polished-", ".f32", outputDirectory)
        val processor = StudioVocalPolishProcessor(profile)
        var outputFrames = 0L

        fun writeProcessedBlock(stream: BufferedOutputStream): Long {
            val pcmOutput = processor.output
            val sampleCount = pcmOutput.remaining() / 2
            check(sampleCount % 2 == 0) { "The voice processor returned an incomplete stereo frame." }
            if (sampleCount == 0) return 0L
            val floatOutput = ByteBuffer.allocate(sampleCount * 4).order(ByteOrder.LITTLE_ENDIAN)
            while (pcmOutput.remaining() >= 2) {
                floatOutput.putFloat((pcmOutput.short / 32768f).coerceIn(-1f, 1f))
            }
            stream.write(floatOutput.array(), 0, floatOutput.position())
            return (sampleCount / 2).toLong()
        }

        try {
            val format = AudioProcessor.AudioFormat(source.sampleRate, 2, C.ENCODING_PCM_16BIT)
            val configured = processor.configure(format)
            require(configured.sampleRate == source.sampleRate && configured.channelCount == 2 &&
                configured.encoding == C.ENCODING_PCM_16BIT) {
                "The selected voice effect returned an unsupported PCM format."
            }
            processor.flush()

            val floatScratch = ByteArray(StudioPcmBlockMixer.MAX_BLOCK_FRAMES * BYTES_PER_STEREO_FLOAT_FRAME)
            RandomAccessFile(source.file, "r").use { input ->
                BufferedOutputStream(FileOutputStream(outputFile), 64 * 1024).use { stream ->
                    var remainingFrames = source.frameCount
                    while (remainingFrames > 0L) {
                        if (isCancelled()) throw CancellationException("Voice processing was cancelled.")
                        val frames = minOf(remainingFrames, StudioPcmBlockMixer.MAX_BLOCK_FRAMES.toLong()).toInt()
                        val byteCount = frames * BYTES_PER_STEREO_FLOAT_FRAME
                        input.readFully(floatScratch, 0, byteCount)
                        val floats = ByteBuffer.wrap(floatScratch, 0, byteCount).order(ByteOrder.LITTLE_ENDIAN)
                        val pcmInput = ByteBuffer.allocateDirect(frames * 4).order(ByteOrder.nativeOrder())
                        repeat(frames * 2) {
                            val raw = floats.float
                            val safe = if (raw.isFinite()) raw.coerceIn(-1f, 1f) else 0f
                            pcmInput.putShort((safe * 32767f).toInt().toShort())
                        }
                        pcmInput.flip()
                        while (pcmInput.hasRemaining()) {
                            val positionBefore = pcmInput.position()
                            processor.queueInput(pcmInput)
                            outputFrames += writeProcessedBlock(stream)
                            check(pcmInput.position() > positionBefore) {
                                "The voice processor stopped consuming its input buffer."
                            }
                        }
                        remainingFrames -= frames
                        onProgress(source.frameCount - remainingFrames, source.frameCount)
                    }

                    processor.queueEndOfStream()
                    while (!processor.isEnded) {
                        val drainedFrames = writeProcessedBlock(stream)
                        outputFrames += drainedFrames
                        check(drainedFrames > 0L || processor.isEnded) {
                            "The voice processor did not finish its output stream."
                        }
                    }
                }
            }

            require(outputFrames == source.frameCount) {
                "Voice processing changed the clip length unexpectedly."
            }
            return source.copy(file = outputFile)
        } catch (failure: Throwable) {
            outputFile.delete()
            throw failure
        } finally {
            processor.reset()
        }
    }
}
