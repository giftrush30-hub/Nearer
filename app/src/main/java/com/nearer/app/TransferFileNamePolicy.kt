package com.nearer.app

import java.util.Locale

/**
 * Converts peer- or provider-supplied names into safe, portable local file names.
 *
 * Never trust a remote filename as a filesystem path. Keep only its final path
 * component, replace unsupported/control characters, and bound its length.
 */
internal object TransferFileNamePolicy {
    fun safeName(raw: String): String {
        val leaf = raw.substringAfterLast('/').substringAfterLast('\\')
        val cleaned = leaf
            .replace(Regex("[^A-Za-z0-9._ ()-]"), "_")
            .trim()
            .take(100)
        return if (cleaned.isBlank() || cleaned == "." || cleaned == "..") "shared-file" else cleaned
    }

    /**
     * Keeps every selected file when different folders contain the same name.
     * Names are compared without case so they remain distinct on common
     * case-insensitive destination file systems.
     */
    fun uniqueNames(rawNames: List<String>): List<String> {
        val used = mutableSetOf<String>()
        return rawNames.map { raw ->
            val safe = safeName(raw)
            val key = safe.lowercase(Locale.ROOT)
            if (key !in used) {
                used.add(key)
                safe
            } else {
                val extensionStart = safe.lastIndexOf('.').takeIf { it > 0 } ?: safe.length
                val base = safe.substring(0, extensionStart)
                val extension = safe.substring(extensionStart)
                var suffixNumber = 2
                var candidate: String
                var candidateKey: String
                do {
                    val suffix = " ($suffixNumber)"
                    val keptExtension = extension.take((100 - suffix.length).coerceAtLeast(0))
                    val baseRoom = (100 - suffix.length - keptExtension.length).coerceAtLeast(1)
                    candidate = base.take(baseRoom) + suffix + keptExtension
                    candidateKey = candidate.lowercase(Locale.ROOT)
                    suffixNumber++
                } while (candidateKey in used)
                used.add(candidateKey)
                candidate
            }
        }
    }
}
