package com.nearer.app

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.os.Build
import java.io.File

internal data class StudioMoviePlaybackAuditResult(
    val decodedVideoFrames: Int,
    val decodedAudioOutputBuffers: Int,
    val videoDurationUs: Long,
    val audioDurationUs: Long
)

/** Bounded decoder smoke test: three picture checkpoints and the first 600 ms of audio. */
internal object StudioMoviePlaybackAudit {
    private const val WINDOW_US = 600_000L
    private const val TIMEOUT_US = 10_000L
    private const val MAX_IDLE_POLLS = 500

    fun validate(
        file: File,
        requireAudioTrack: Boolean = true,
        validateAvSync: Boolean = true
    ): StudioMoviePlaybackAuditResult {
        require(file.isFile && file.length() > 0L) { "The final movie is missing or empty." }
        val extractor = MediaExtractor()
        val videoDuration: Long
        val audioDuration: Long
        val frameRate: Int
        var hasAudio = false
        try {
            extractor.setDataSource(file.absolutePath)
            val video = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("video/") == true
            } ?: error("The final movie has no video track.")
            val audio = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            }
            require(audio != null || !requireAudioTrack) { "The final movie has no audio track." }
            val videoFormat = extractor.getTrackFormat(video)
            videoDuration = videoFormat.durationUs()
            audioDuration = audio?.let { extractor.getTrackFormat(it).durationUs() } ?: 0L
            hasAudio = audio != null
            frameRate = StudioMovieFrameRateResolver.normalize(
                if (videoFormat.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                    runCatching { videoFormat.getInteger(MediaFormat.KEY_FRAME_RATE) }.getOrNull()
                } else null
            )
        } finally { extractor.release() }
        require(videoDuration > 0L && (!requireAudioTrack || audioDuration > 0L)) { "The final movie's audio or video duration could not be read." }
        if (validateAvSync && hasAudio) {
            val videoRange = sampleRange(file, "video/") ?: error("The final movie has no readable video sample range.")
            val audioRange = sampleRange(file, "audio/") ?: error("The final movie has no readable audio sample range.")
            val syncErrors = StudioMp4AvSyncPolicy.validate(
                videoRange.first, videoRange.second, audioRange.first, audioRange.second, frameRate
            )
            require(syncErrors.isEmpty()) { syncErrors.joinToString(" ") }
        }
        val frames = decodeVideoCheckpoints(file, videoDuration)
        val audioBuffers = if (audioDuration > 0L) decodeAudioWindow(file, audioDuration) else 0
        require(frames > 0) { "Android could not decode a video frame from the final movie." }
        if (requireAudioTrack) require(audioBuffers > 0) { "Android could not decode audio from the final movie." }
        return StudioMoviePlaybackAuditResult(frames, audioBuffers, videoDuration, audioDuration)
    }

    private fun sampleRange(file: File, mimePrefix: String): Pair<Long, Long>? {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(file.absolutePath)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith(mimePrefix) == true
            } ?: return null
            val durationUs = runCatching {
                extractor.getTrackFormat(track).getLong(MediaFormat.KEY_DURATION)
            }.getOrNull()?.takeIf { it > 0L }
            extractor.selectTrack(track)
            extractor.seekTo(0L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val first = extractor.sampleTime
            if (first < 0L) return null

            fun scanLastFromCurrentPosition(): Long? {
                var last = extractor.sampleTime
                if (last < 0L) return null
                while (true) {
                    extractor.advance()
                    val next = extractor.sampleTime
                    if (next < 0L) break
                    last = next
                }
                return last
            }

            // Do not walk every encoded sample just to find the final timestamp.
            // Jump to the final sync window, then inspect only the tail of the track.
            if (durationUs != null) {
                extractor.seekTo(
                    (durationUs - 1L).coerceAtLeast(0L),
                    MediaExtractor.SEEK_TO_CLOSEST_SYNC
                )
                val tailLast = scanLastFromCurrentPosition()
                if (tailLast != null && tailLast >= first) return first to tailLast
            }

            // Some extractors expose inaccurate duration/seek metadata. Preserve
            // compatibility by falling back to the original full scan in that case.
            extractor.seekTo(0L, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            val fallbackFirst = extractor.sampleTime
            val fallbackLast = scanLastFromCurrentPosition()
            return if (fallbackFirst >= 0L && fallbackLast != null && fallbackLast >= fallbackFirst) {
                fallbackFirst to fallbackLast
            } else null
        } finally { extractor.release() }
    }

    private fun decodeVideoCheckpoints(file: File, durationUs: Long): Int {
        val retriever = MediaMetadataRetriever()
        var decoded = 0
        try {
            retriever.setDataSource(file.absolutePath)
            listOf(0L, durationUs / 2L, (durationUs - 1L).coerceAtLeast(0L)).distinct().forEach { timeUs ->
                val frame = if (Build.VERSION.SDK_INT >= 27) {
                    retriever.getScaledFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC, 640, 360)
                } else retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                requireNotNull(frame) { "Android could not decode the movie picture near " + (timeUs / 1_000L) + " ms." }
                require(frame.width > 0 && frame.height > 0) { "The decoded movie frame has invalid dimensions." }
                frame.recycle()
                decoded++
            }
        } finally { retriever.release() }
        return decoded
    }

    private fun decodeAudioWindow(file: File, durationUs: Long): Int {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var started = false
        try {
            extractor.setDataSource(file.absolutePath)
            val track = (0 until extractor.trackCount).firstOrNull {
                extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
            } ?: error("The final movie has no decodable audio track.")
            val format = extractor.getTrackFormat(track)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: error("The final movie audio codec is missing.")
            extractor.selectTrack(track)
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()
            started = true
            var inputDone = false
            var outputDone = false
            var idlePolls = 0
            var outputBuffers = 0
            val info = MediaCodec.BufferInfo()
            val endUs = minOf(durationUs, WINDOW_US)
            while (!outputDone) {
                var progressed = false
                if (!inputDone) {
                    val inputIndex = codec.dequeueInputBuffer(TIMEOUT_US)
                    if (inputIndex >= 0) {
                        val input = codec.getInputBuffer(inputIndex) ?: error("The audio decoder supplied no input buffer.")
                        input.clear()
                        val size = extractor.readSampleData(input, 0)
                        val pts = extractor.sampleTime
                        if (size < 0 || pts >= endUs) {
                            codec.queueInputBuffer(inputIndex, 0, 0, endUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            val sampleFlags = if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) {
                                MediaCodec.BUFFER_FLAG_KEY_FRAME
                            } else 0
                            codec.queueInputBuffer(inputIndex, 0, size, pts, sampleFlags)
                            extractor.advance()
                        }
                        progressed = true
                    }
                }
                val outputIndex = codec.dequeueOutputBuffer(info, TIMEOUT_US)
                if (outputIndex >= 0) {
                    if (info.size > 0) outputBuffers++
                    outputDone = (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0
                    codec.releaseOutputBuffer(outputIndex, false)
                    progressed = true
                }
                idlePolls = if (progressed) 0 else idlePolls + 1
                check(idlePolls < MAX_IDLE_POLLS) { "The final movie audio decoder stopped making progress." }
            }
            return outputBuffers
        } finally {
            if (started) runCatching { codec?.stop() }
            runCatching { codec?.release() }
            extractor.release()
        }
    }

    private fun MediaFormat.durationUs(): Long =
        if (containsKey(MediaFormat.KEY_DURATION)) runCatching { getLong(MediaFormat.KEY_DURATION) }.getOrDefault(0L) else 0L
}
