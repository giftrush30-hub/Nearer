package com.nearer.app.bible

import java.io.Reader

/**
 * Streams newline-delimited JSON without allowing a single malformed record to
 * allocate an unbounded String. A final record without a trailing newline is valid.
 */
internal fun Reader.forEachBoundedLine(
    maxLineChars: Int = 256 * 1024,
    action: (String) -> Unit
) {
    require(maxLineChars > 0) { "Maximum record length must be positive." }
    val chunk = CharArray(8 * 1024)
    val line = StringBuilder(minOf(maxLineChars, 8 * 1024))

    while (true) {
        val count = read(chunk)
        if (count < 0) {
            if (line.isNotEmpty()) action(line.toString())
            return
        }

        for (index in 0 until count) {
            val character = chunk[index]
            if (character == '\n') {
                if (line.isNotEmpty() && line[line.length - 1] == '\r') {
                    line.setLength(line.length - 1)
                }
                action(line.toString())
                line.setLength(0)
            } else {
                require(line.length < maxLineChars) {
                    "NDJSON record exceeds the permitted $maxLineChars-character limit."
                }
                line.append(character)
            }
        }
    }
}
