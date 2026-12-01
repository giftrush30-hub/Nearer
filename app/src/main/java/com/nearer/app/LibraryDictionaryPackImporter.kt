package com.nearer.app

import android.content.Context
import org.json.JSONObject
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Version-1 dictionary pack: ZIP containing manifest.json and entries.ndjson.
 * The manifest must contain schemaVersion=1, source, license, attribution,
 * entryCount and entriesSha256. Archive expansion and each record are bounded.
 */
internal class LibraryDictionaryPackImporter(private val context: Context) {
    fun import(uri: android.net.Uri): Int = importFrom(context, uri)

    companion object {
        fun importFrom(context: Context, uri: android.net.Uri): Int {
            val resolver = context.contentResolver
            val records = mutableListOf<DictionaryDefinition>()
            val seenEntries = mutableSetOf<String>()
            val seenHeadwords = mutableSetOf<String>()
            var expandedBytes = 0L
            var manifest: JSONObject? = null
            var entriesDigest: String? = null

            resolver.openInputStream(uri)?.use { input ->
                ZipInputStream(input.buffered()).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        require(!entry.isDirectory && !entry.name.startsWith("/") &&
                            entry.name.split('/').none { it == ".." || it.isBlank() }) {
                            "Dictionary pack contains an unsafe archive path."
                        }
                        require(seenEntries.add(entry.name)) { "Duplicate dictionary archive entry." }
                        when (entry.name) {
                            "manifest.json" -> {
                                require(manifest == null) { "Duplicate dictionary manifest." }
                                val bytes = zip.readBounded(MAX_MANIFEST_BYTES)
                                expandedBytes += bytes.size
                                require(expandedBytes <= MAX_EXPANDED_BYTES) { "Dictionary pack is larger than the allowed expanded size." }
                                manifest = JSONObject(decodeUtf8(bytes))
                            }
                            "entries.ndjson" -> {
                                require(entriesDigest == null) { "Duplicate dictionary entries file." }
                                val bytes = zip.readBounded((MAX_EXPANDED_BYTES - expandedBytes).coerceAtMost(Int.MAX_VALUE.toLong()).toInt())
                                expandedBytes += bytes.size
                                val decoded = decodeUtf8(bytes)
                                entriesDigest = MessageDigest.getInstance("SHA-256")
                                    .digest(bytes).joinToString("") { "%02x".format(it) }
                                var lineCount = 0
                                decoded.lineSequence().forEach { line ->
                                    if (line.isBlank()) return@forEach
                                    require(line.length <= MAX_RECORD_CHARS) { "Dictionary record exceeds the permitted size." }
                                    val item = JSONObject(line)
                                    val headword = item.getString("headword").trim()
                                    val definition = item.getString("definition").trim()
                                    require(headword.isNotBlank() && headword.length <= 100) { "Dictionary headword is empty or too long." }
                                    require(definition.isNotBlank() && definition.length <= 20_000) { "Dictionary definition is empty or too long." }
                                    require(seenHeadwords.add(headword.lowercase(java.util.Locale.ROOT))) {
                                        "Dictionary pack contains duplicate case-insensitive headwords."
                                    }
                                    records += DictionaryDefinition(
                                        headword,
                                        item.optString("pronunciation"),
                                        item.optString("partOfSpeech"),
                                        definition,
                                        item.optString("examples"),
                                        "", "", ""
                                    )
                                    lineCount++
                                    require(lineCount <= MAX_ENTRIES) { "Dictionary pack contains too many entries." }
                                }
                            }
                            else -> throw IllegalArgumentException("Dictionary pack contains an unsupported file: ${entry.name}")
                        }
                        zip.closeEntry()
                    }
                }
            } ?: throw IllegalArgumentException("Cannot open dictionary pack.")
            val meta = requireNotNull(manifest) { "Dictionary pack manifest is missing." }
            require(meta.optInt("schemaVersion", -1) == 1) { "Unsupported dictionary pack version." }
            val source = meta.getString("source")
            val license = meta.getString("license")
            val attribution = meta.getString("attribution")
            require(source.isNotBlank() && license.isNotBlank() && attribution.isNotBlank()) { "Dictionary pack provenance is required." }
            require(source.length <= 2_000 && license.length <= 2_000 && attribution.length <= 8_000) {
                "Dictionary pack provenance fields exceed the permitted size."
            }
            val declaredCount = meta.getInt("entryCount")
            require(declaredCount in 1..MAX_ENTRIES) { "Dictionary manifest entry count is outside the permitted range." }
            require(records.size == declaredCount) { "Dictionary entry count does not match the manifest." }
            require(entriesDigest.equals(meta.getString("entriesSha256"), ignoreCase = true)) {
                "Dictionary pack checksum does not match."
            }
            val database = LibraryDictionaryDatabase(context)
            return try {
                database.installPack(source, license, attribution, records.asSequence())
            } finally {
                database.close()
            }
        }

        private const val MAX_MANIFEST_BYTES = 64 * 1024
        private const val MAX_RECORD_CHARS = 256 * 1024
        private const val MAX_ENTRIES = 200_000
        private const val MAX_EXPANDED_BYTES = 64L * 1024L * 1024L

        private fun decodeUtf8(bytes: ByteArray): String = Charsets.UTF_8.newDecoder()
            .onMalformedInput(java.nio.charset.CodingErrorAction.REPORT)
            .onUnmappableCharacter(java.nio.charset.CodingErrorAction.REPORT)
            .decode(java.nio.ByteBuffer.wrap(bytes)).toString()

        private fun java.io.InputStream.readBounded(maxBytes: Int): ByteArray {
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = read(buffer)
                if (count < 0) break
                require(output.size() + count <= maxBytes) { "Dictionary archive entry exceeds the permitted expanded size." }
                output.write(buffer, 0, count)
            }
            return output.toByteArray()
        }

    }
}
