package com.nearer.app

import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * Reads a local GLB with a hard byte ceiling before it reaches the validator and native Filament.
 * Known-size provider streams are read into one exact-sized array to avoid a second full-file copy.
 */
internal object StudioGlbBoundedReader {
    const val DEFAULT_MAX_BYTES = 64 * 1024 * 1024
    private const val READ_BUFFER_BYTES = 64 * 1024

    /** Rejects a provider-reported size before reading; -1 means the provider does not know. */
    fun rejectKnownSize(reportedBytes: Long, maxBytes: Int = DEFAULT_MAX_BYTES) {
        require(maxBytes > 0) { "GLB import byte limit must be positive." }
        if (reportedBytes > maxBytes.toLong()) throw tooLarge(maxBytes)
    }

    fun read(
        input: InputStream,
        maxBytes: Int = DEFAULT_MAX_BYTES,
        expectedBytes: Long? = null,
        onChunkRead: () -> Unit = {}
    ): ByteArray {
        require(maxBytes > 0) { "GLB import byte limit must be positive." }
        if (expectedBytes != null) {
            require(expectedBytes >= 0L) { "Expected GLB size cannot be negative." }
            if (expectedBytes > maxBytes.toLong()) throw tooLarge(maxBytes)
            if (expectedBytes == 0L) throw IllegalArgumentException("The selected GLB file is empty.")
            return readKnownSize(input, expectedBytes.toInt(), maxBytes, onChunkRead)
        }
        val output = ByteArrayOutputStream(minOf(maxBytes, READ_BUFFER_BYTES))
        val buffer = ByteArray(READ_BUFFER_BYTES)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) {
                val single = input.read()
                if (single < 0) break
                if (total == maxBytes) throw tooLarge(maxBytes)
                output.write(single)
                total++
                onChunkRead()
                continue
            }
            if (count > maxBytes - total) throw tooLarge(maxBytes)
            output.write(buffer, 0, count)
            total += count
            onChunkRead()
        }
        if (total == 0) throw IllegalArgumentException("The selected GLB file is empty.")
        return output.toByteArray()
    }

    private fun readKnownSize(
        input: InputStream,
        expectedBytes: Int,
        maxBytes: Int,
        onChunkRead: () -> Unit
    ): ByteArray {
        val result = ByteArray(expectedBytes)
        var offset = 0
        while (offset < expectedBytes) {
            val count = input.read(result, offset, expectedBytes - offset)
            if (count < 0) throw IllegalArgumentException("The selected GLB changed or ended before its reported size.")
            if (count == 0) {
                val single = input.read()
                if (single < 0) throw IllegalArgumentException("The selected GLB changed or ended before its reported size.")
                result[offset++] = single.toByte()
                onChunkRead()
            } else {
                offset += count
                onChunkRead()
            }
        }
        if (input.read() >= 0) throw tooLarge(maxBytes)
        return result
    }

    private fun tooLarge(maxBytes: Int): IllegalArgumentException {
        val limit = if (maxBytes % (1024 * 1024) == 0) {
            (maxBytes / (1024 * 1024)).toString() + " MiB"
        } else maxBytes.toString() + " bytes"
        return IllegalArgumentException("This GLB is larger than the " + limit + " mobile import limit. Choose a smaller model.")
    }
}
