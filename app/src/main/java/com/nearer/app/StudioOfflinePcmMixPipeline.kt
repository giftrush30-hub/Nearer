package com.nearer.app

import android.content.Context
import android.net.Uri
import androidx.media3.common.util.UnstableApi
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

internal data class StudioOfflinePcmMixResult(
    val pcmFile: File,
    val sampleRate: Int,
    val frameCount: Long,
    val durationMs: Long,
    val peakBeforeLimiter: Float,
    val peakAfterLimiter: Float,
    val decodedSourceCount: Int
)

/**
 * End-to-end offline staging pipeline: decode each unique local source to disk-backed Float
 * PCM, then mix the timeline in bounded blocks into a new Float PCM file.
 *
 * The resulting file is an intermediate audio master, not an MP4/AAC export. A minimum
 * timeline duration allows silent movies to receive a valid, synchronized silent AAC track.
 */
internal object StudioOfflinePcmMixPipeline {
    @UnstableApi
    fun render(
        context: Context,
        cues: List<StudioAudioMixCue>,
        sampleRate: Int,
        workingDirectory: File,
        minimumDurationMs: Long = 0L,
        isCancelled: () -> Boolean = { false },
        onProgress: (String, Long, Long) -> Unit = { _, _, _ -> }
    ): StudioOfflinePcmMixResult {
        val validation = StudioAudioMixPlanner.validate(cues, sampleRate)
        require(validation.isValid) { validation.errors.joinToString() }
        require(workingDirectory.exists() || workingDirectory.mkdirs()) { "Could not create Studio audio work directory." }

        require(minimumDurationMs in 0L..StudioRenderPlanBuilder.MAX_DURATION_MS) {
            "Minimum audio duration is outside the supported 24-hour range."
        }
        val activeCues = cues.filterNot { it.muted }
        val timelineEndMs = maxOf(activeCues.maxOfOrNull { it.timelineEndMs } ?: 0L, minimumDurationMs)
        val totalFrames = studioAudioMillisecondsToFrames(timelineEndMs, sampleRate)
        require(totalFrames > 0L) { "The audio timeline is empty." }
        require(totalFrames <= sampleRate.toLong() * 60L * 60L * 24L) { "Audio render exceeds the 24-hour safety limit." }
        val estimatedBytes = totalFrames * 8L
        val usableBytes = workingDirectory.usableSpace
        require(estimatedBytes > 0L && estimatedBytes <= usableBytes) {
            "There is not enough free phone storage for the temporary audio master."
        }

        val decodedFiles = linkedMapOf<String, StudioDecodedPcmInfo>()
        val polishedFiles = linkedMapOf<Pair<String, StudioVocalProfile>, StudioDecodedPcmInfo>()
        val sources = linkedMapOf<String, StudioDecodedPcmFileSource>()
        val output = File.createTempFile("studio-audio-master-", ".f32", workingDirectory)
        try {
            activeCues.forEachIndexed { index, cue ->
                check(!isCancelled()) { "Audio render was cancelled." }
                val uri = cue.sourceUri
                val decoded = decodedFiles[uri] ?: run {
                    onProgress("Decoding audio", index.toLong(), activeCues.size.toLong())
                    StudioAndroidAudioDecoder.decodeToFloatPcm(
                        context, Uri.parse(uri), workingDirectory, sampleRate, isCancelled
                    ).also { info ->
                        decodedFiles[uri] = info
                        // Decoded sources and the final Float master coexist temporarily.
                        // Recheck free space after every new source instead of trusting only
                        // the initial master-file estimate.
                        require(workingDirectory.usableSpace >= estimatedBytes) {
                            "Phone storage is too low to finish the audio master safely."
                        }
                    }
                }
                val prepared = cue.vocalProfile?.let { profile ->
                    val key = uri to profile
                    polishedFiles[key] ?: run {
                        onProgress("Applying offline ${profile.title} voice polish", index.toLong(), activeCues.size.toLong())
                        StudioVocalPcmFileProcessor.process(
                            source = decoded,
                            outputDirectory = workingDirectory,
                            profile = profile,
                            isCancelled = isCancelled,
                            onProgress = { done, total -> onProgress("Applying offline ${profile.title} voice polish", done, total) }
                        ).also { polishedFiles[key] = it }
                    }
                } ?: decoded
                sources[cue.id] = sources[prepared.file.absolutePath]
                    ?: StudioDecodedPcmFileSource(prepared).also { sources[prepared.file.absolutePath] = it }
                onProgress("Preparing tracks", (index + 1).toLong(), activeCues.size.toLong())
            }

            var peakBefore = 0f
            var peakAfter = 0f
            var timelineFrame = 0L
            // Reuse one output block, one byte-encoding buffer and one bounded source window.
            // Long movies otherwise allocate several tens of kilobytes for every 85 ms block.
            val block = FloatArray(StudioPcmBlockMixer.MAX_BLOCK_FRAMES * 2)
            val bytes = ByteBuffer.allocate(block.size * 4).order(ByteOrder.LITTLE_ENDIAN)
            val workspace = StudioPcmMixWorkspace()
            BufferedOutputStream(FileOutputStream(output), 64 * 1024).use { stream ->
                while (timelineFrame < totalFrames) {
                    check(!isCancelled()) { "Audio render was cancelled." }
                    val blockFrames = minOf(
                        StudioPcmBlockMixer.MAX_BLOCK_FRAMES.toLong(),
                        totalFrames - timelineFrame
                    ).toInt()
                    val result = StudioPcmBlockMixer.mixBlock(
                        activeCues, sources, timelineFrame, blockFrames, sampleRate, block,
                        workspace = workspace
                    )
                    peakBefore = maxOf(peakBefore, result.peakBeforeLimiter)
                    peakAfter = maxOf(peakAfter, result.peakAfterLimiter)
                    bytes.clear()
                    for (index in 0 until blockFrames * 2) bytes.putFloat(block[index])
                    stream.write(bytes.array(), 0, bytes.position())
                    timelineFrame += blockFrames
                    onProgress("Mixing audio", timelineFrame, totalFrames)
                }
            }
            return StudioOfflinePcmMixResult(
                output, sampleRate, totalFrames, timelineEndMs, peakBefore, peakAfter, decodedFiles.size
            )
        } catch (failure: Throwable) {
            output.delete()
            throw failure
        } finally {
            sources.values.distinct().forEach { runCatching { it.close() } }
            polishedFiles.values.forEach { it.file.delete() }
            decodedFiles.values.forEach { it.file.delete() }
        }
    }
}
