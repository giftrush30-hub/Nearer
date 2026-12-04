package com.nearer.app

import java.nio.charset.StandardCharsets
import java.util.Base64

internal data class ReceivedFileCatalogEntry(
    val displayName: String,
    val relativePath: String,
    val sizeBytes: Long,
    val modifiedAt: Long,
    val isAppBundle: Boolean,
    val conversationId: String? = null,
    val voiceNoteDurationMillis: Long? = null,
    val voiceNoteWaveform: List<Float>? = null
)

/**
 * Small, versioned catalog for files stored in NeaRer's private received directory.
 * The catalog stores display metadata only; every restored path is checked against
 * the actual received directory and file length before it is shown.
 */
internal object ReceivedFileCatalogPolicy {
    const val MAX_ENTRIES = 200
    private const val HEADER_V1 = "nearer-received-v1"
    private const val HEADER_V2 = "nearer-received-v2"
    private const val HEADER_V3 = "nearer-received-v3"
    private const val HEADER = "nearer-received-v4"
    private const val MAX_ENCODED_LENGTH = 256 * 1024

    fun create(
        displayName: String,
        relativePath: String,
        sizeBytes: Long,
        modifiedAt: Long,
        isAppBundle: Boolean,
        conversationId: String? = null,
        voiceNoteDurationMillis: Long? = null,
        voiceNoteWaveform: List<Float>? = null
    ): ReceivedFileCatalogEntry? {
        val leafName = displayName.substringAfterLast('/').substringAfterLast('\\')
        val cleanedName = leafName.filterNot { Character.isISOControl(it) }.trim().take(140)
        val safeDisplayName = if (cleanedName.isBlank() || cleanedName == "." || cleanedName == "..") {
            "received-file"
        } else cleanedName
        if (relativePath.isBlank() || relativePath == "." || relativePath == ".." ||
            relativePath.contains('/') || relativePath.contains('\\') ||
            relativePath.length > 180 || sizeBytes < 0L || modifiedAt < 0L) return null
        val safeConversationId = conversationId?.filterNot { Character.isISOControl(it) }?.trim()
            ?.takeIf { it.isNotEmpty() && it.length <= 128 }
        val safeDuration = voiceNoteDurationMillis?.takeIf { it in 1L..600_000L }
        val safeWaveform = voiceNoteWaveform?.take(VoiceNoteWaveformPolicy.MAX_SAMPLES)
            ?.map { if (it.isFinite()) it.coerceIn(0.04f, 1f) else 0.04f }
            ?.takeIf { it.isNotEmpty() }
        return ReceivedFileCatalogEntry(safeDisplayName, relativePath, sizeBytes, modifiedAt, isAppBundle, safeConversationId, safeDuration, safeWaveform)
    }

    /** Recovers the original leaf name from legacy timestamp[-uuid]-name storage paths. */
    fun legacyDisplayName(storedName: String): String {
        val afterTimestamp = storedName.substringAfter('-', storedName)
        val possibleUuid = afterTimestamp.substringBefore('-')
        return if (possibleUuid.matches(Regex("[0-9a-fA-F]{8}"))) {
            afterTimestamp.substringAfter('-', afterTimestamp)
        } else afterTimestamp
    }

    fun encode(entries: List<ReceivedFileCatalogEntry>): String {
        val unique = LinkedHashMap<String, ReceivedFileCatalogEntry>()
        entries.forEach { entry ->
            val valid = create(entry.displayName, entry.relativePath, entry.sizeBytes, entry.modifiedAt, entry.isAppBundle, entry.conversationId, entry.voiceNoteDurationMillis, entry.voiceNoteWaveform)
                ?: return@forEach
            unique[valid.relativePath] = valid
        }
        return buildString {
            append(HEADER)
            unique.values.take(MAX_ENTRIES).forEach { entry ->
                append('\n')
                append(encodeField(entry.displayName)).append('|')
                append(encodeField(entry.relativePath)).append('|')
                append(entry.sizeBytes).append('|')
                append(entry.modifiedAt).append('|')
                append(if (entry.isAppBundle) '1' else '0').append('|')
                append(entry.conversationId?.let(::encodeField).orEmpty()).append('|')
                append(entry.voiceNoteDurationMillis?.toString().orEmpty()).append('|')
                append(entry.voiceNoteWaveform?.joinToString(",") { (it.coerceIn(0.04f, 1f) * 255f).toInt().toString() }?.let(::encodeField).orEmpty())
            }
        }
    }

    fun decode(encoded: String?): List<ReceivedFileCatalogEntry> {
        if (encoded.isNullOrBlank() || encoded.length > MAX_ENCODED_LENGTH) return emptyList()
        val lines = encoded.lineSequence().take(MAX_ENTRIES + 1).toList()
        val header = lines.firstOrNull()
        if (header != HEADER && header != HEADER_V1 && header != HEADER_V2 && header != HEADER_V3) return emptyList()
        val entries = LinkedHashMap<String, ReceivedFileCatalogEntry>()
        lines.drop(1).forEach { line ->
            val fields = line.split('|')
            if (fields.size != when (header) { HEADER -> 8; HEADER_V3 -> 7; HEADER_V2 -> 6; else -> 5 }) return@forEach
            val name = decodeField(fields[0]) ?: return@forEach
            val path = decodeField(fields[1]) ?: return@forEach
            val size = fields[2].toLongOrNull() ?: return@forEach
            val modified = fields[3].toLongOrNull() ?: return@forEach
            val bundle = when (fields[4]) { "1" -> true; "0" -> false; else -> return@forEach }
            val conversationId = if (header == HEADER || header == HEADER_V2 || header == HEADER_V3) fields[5].takeIf { it.isNotBlank() }?.let(::decodeField) else null
            val duration = if (header == HEADER || header == HEADER_V3) fields[6].toLongOrNull() else null
            val waveform = if (header == HEADER) fields[7].takeIf { it.isNotBlank() }?.let(::decodeField)
                ?.split(',')?.take(VoiceNoteWaveformPolicy.MAX_SAMPLES)?.mapNotNull { it.toIntOrNull()?.takeIf { value -> value in 0..255 }?.div(255f) } else null
            val entry = create(name, path, size, modified, bundle, conversationId, duration, waveform) ?: return@forEach
            entries[entry.relativePath] = entry
        }
        return entries.values.take(MAX_ENTRIES)
    }

    /**
     * Reconciles a background folder scan with files already present in memory and the
     * latest persisted metadata. A matching latest entry wins, then the scan snapshot,
     * then the current file metadata. Input order is retained and duplicate paths collapse.
     */
    fun reconcileRestoreEntries(
        currentEntries: List<ReceivedFileCatalogEntry>,
        scannedEntries: List<ReceivedFileCatalogEntry>,
        latestEntries: List<ReceivedFileCatalogEntry>
    ): List<ReceivedFileCatalogEntry> {
        val scannedByPath = scannedEntries.associateBy { it.relativePath }
        val latestByPath = latestEntries.associateBy { it.relativePath }
        val reconciled = LinkedHashMap<String, ReceivedFileCatalogEntry>()
        currentEntries.forEach { current ->
            val latest = latestByPath[current.relativePath]?.takeIf { it.sizeBytes == current.sizeBytes }
            val scanned = scannedByPath[current.relativePath]?.takeIf { it.sizeBytes == current.sizeBytes }
            val selected = latest ?: scanned ?: current
            val valid = create(
                selected.displayName, selected.relativePath, selected.sizeBytes,
                selected.modifiedAt, selected.isAppBundle, selected.conversationId, selected.voiceNoteDurationMillis, selected.voiceNoteWaveform
            ) ?: return@forEach
            reconciled[valid.relativePath] = valid
        }
        return reconciled.values.take(MAX_ENTRIES)
    }

    private fun encodeField(value: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(StandardCharsets.UTF_8))

    private fun decodeField(value: String): String? = runCatching {
        String(Base64.getUrlDecoder().decode(value), StandardCharsets.UTF_8)
    }.getOrNull()
}

/** Storage-space comparison kept pure so boundary conditions are covered by JVM tests. */
internal object ReceivedFileStoragePolicy {
    fun hasEnoughSpace(requiredBytes: Long, availableBytes: Long): Boolean =
        requiredBytes >= 0L && availableBytes >= 0L && requiredBytes <= availableBytes
}
