package com.nearer.app

import java.io.ByteArrayOutputStream
import java.io.InputStream

/**
 * Reads a local GLB with a hard byte ceiling before it reaches the validator and native Filament.
 * The limit prevents an unexpectedly huge/provider-backed file from exhausting app memory.
 */
internal object StudioGlbBoundedReader {
    const val DEFAULT_MAX_BYTES = 64 * 1024 * 1024
    private const val READ_BUFFER_BYTES = 64 * 1024

    /** Rejects a provider-reported size before reading; -1 means the provider does not know. */
    fun rejectKnownSize(reportedBytes: Long, maxBytes: Int = DEFAULT_MAX_BYTES) {
        require(maxBytes > 0) { "GLB import byte limit must be positive." }
        if (reportedBytes > maxBytes.toLong()) throw tooLarge(maxBytes)
    }

    fun read(input: InputStream, maxBytes: Int = DEFAULT_MAX_BYTES): ByteArray {
        require(maxBytes > 0) { "GLB import byte limit must be positive." }
        val output = ByteArrayOutputStream(minOf(maxBytes, READ_BUFFER_BYTES))
        val buffer = ByteArray(READ_BUFFER_BYTES)
        var total = 0

        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count == 0) {
                val single = input.read()
                if (single < 0) break
                if (total == maxBytes) {
                    throw tooLarge(maxBytes)
                }
                output.write(single)
                total++
                continue
            }
            if (count > maxBytes - total) {
                throw IllegalArgumentException("This GLB is larger than the 64 MiB mobile import limit. Choose a smaller model.")
            }
            output.write(buffer, 0, count)
            total += count
        }

        if (total == 0) throw IllegalArgumentException("The selected GLB file is empty.")
        return output.toByteArray()
    }

    private fun tooLarge(maxBytes: Int): IllegalArgumentException {
        val limit = if (maxBytes % (1024 * 1024) == 0) {
            (maxBytes / (1024 * 1024)).toString() + " MiB"
        } else {
            maxBytes.toString() + " bytes"
        }
        return IllegalArgumentException(
            "This GLB is larger than the " + limit + " mobile import limit. Choose a smaller model."
        )
    }
}
