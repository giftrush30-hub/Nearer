package com.nearer.app

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File
import java.nio.ByteOrder
import kotlin.math.abs

/**
 * Rebuilds a small display waveform from the received audio itself.
 * Decoding is bounded to the voice-note duration and 48 output buckets.
 * Call from an IO thread; this never changes the original recording.
 */
internal object VoiceNoteWaveformDecoder {
    fun decode(file: File, durationMillis: Long): List<Float>? {
        if (!file.isFile || durationMillis !in 1L..600_000L) return null
        val extractor = MediaExtractor()
        var decoder: MediaCodec? = null
        var started = false
        return try {
            extractor.setDataSource(file.absolutePath)
            var audioTrack = -1
            var audioFormat: MediaFormat? = null
            for (index in 0 until extractor.trackCount) {
                val candidate = extractor.getTrackFormat(index)
                val mime = candidate.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    audioTrack = index
                    audioFormat = candidate
                    break
                }
            }
            if (audioTrack < 0) return null
            val selectedFormat = audioFormat ?: return null
            extractor.selectTrack(audioTrack)
            val mime = selectedFormat.getString(MediaFormat.KEY_MIME) ?: return null
            val codec = MediaCodec.createDecoderByType(mime)
            decoder = codec
            codec.configure(selectedFormat, null, null, 0)
            codec.start()
            started = true

            val peaks = IntArray(VoiceNoteWaveformPolicy.MAX_SAMPLES)
            val durationUs = durationMillis * 1_000L
            val info = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var outputBuffers = 0
            var decodedSamples = 0L
            var stalledIterations = 0

            while (!outputDone && outputBuffers < 100_000 && stalledIterations < 2_000) {
                var progressed = false
                if (!inputDone) {
                    val inputIndex = codec.dequeueInputBuffer(10_000)
                    if (inputIndex >= 0) {
                        val input = codec.getInputBuffer(inputIndex) ?: return null
                        input.clear()
                        val sampleSize = extractor.readSampleData(input, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                            progressed = true
                        } else {
                            val sampleTime = extractor.sampleTime.coerceAtLeast(0L)
                            codec.queueInputBuffer(inputIndex, 0, sampleSize, sampleTime, 0)
                            extractor.advance()
                            progressed = true
                        }
                    }
                }

                val outputIndex = codec.dequeueOutputBuffer(info, 10_000)
                if (outputIndex >= 0) {
                    if (info.size > 0) {
                        val output = codec.getOutputBuffer(outputIndex)
                        if (output != null) {
                            val data = output.duplicate().order(ByteOrder.nativeOrder())
                            data.position(info.offset)
                            data.limit(info.offset + info.size)
                            val pcmEncoding = runCatching {
                                codec.outputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                            }.getOrDefault(AudioFormat.ENCODING_PCM_16BIT)
                            val bucket = ((info.presentationTimeUs.coerceAtLeast(0L) * peaks.size) / durationUs)
                                .toInt().coerceIn(0, peaks.lastIndex)
                            if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                                val samples = data.slice().order(ByteOrder.nativeOrder()).asFloatBuffer()
                                while (samples.hasRemaining()) {
                                    val level = (abs(samples.get()).coerceIn(0f, 1f) * 32_767f).toInt()
                                    if (level > peaks[bucket]) peaks[bucket] = level
                                    decodedSamples++
                                }
                            } else {
                                val samples = data.slice().order(ByteOrder.nativeOrder()).asShortBuffer()
                                while (samples.hasRemaining()) {
                                    val level = abs(samples.get().toInt())
                                    if (level > peaks[bucket]) peaks[bucket] = level
                                    decodedSamples++
                                }
                            }
                        }
                    }
                    outputDone = info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0
                    codec.releaseOutputBuffer(outputIndex, false)
                    outputBuffers++
                    progressed = true
                } else if (outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    progressed = true
                    // The next output buffer uses the decoder's actual PCM format.
                }
                stalledIterations = if (progressed) 0 else stalledIterations + 1
            }

            if (!outputDone || decodedSamples == 0L) null
            else peaks.map(VoiceNoteWaveformPolicy::normalizeAmplitude)
        } catch (_: Exception) {
            null
        } finally {
            if (started) runCatching { decoder?.stop() }
            runCatching { decoder?.release() }
            runCatching { extractor.release() }
        }
    }
}
