package com.nearer.app

import java.io.Reader

internal data class LibraryTextReadResult(
    val text: String,
    val truncated: Boolean
)

/**
 * Reads no more than [maxChars] characters and checks one extra character to
 * distinguish a complete file from a preview. The original document is untouched.
 */
internal fun readLibraryTextBounded(
    reader: Reader,
    maxChars: Int = 1_000_000
): LibraryTextReadResult {
    require(maxChars > 0) { "Maximum text preview length must be positive." }

    val output = StringBuilder(minOf(maxChars, 8192))
    val buffer = CharArray(minOf(maxChars, 8192))
    while (output.length < maxChars) {
        val count = reader.read(buffer, 0, minOf(buffer.size, maxChars - output.length))
        if (count < 0) return LibraryTextReadResult(output.toString(), truncated = false)
        if (count > 0) output.append(buffer, 0, count)
    }
    return LibraryTextReadResult(output.toString(), truncated = reader.read() != -1)
}
