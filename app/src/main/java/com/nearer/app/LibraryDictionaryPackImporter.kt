package com.nearer.app

import android.content.Context
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Version-1 dictionary pack: ZIP containing manifest.json and entries.ndjson.
 * The manifest must contain schemaVersion=1, source, license, attribution,
 * entryCount and entriesSha256. Archive expansion and each record are bounded.
 */
internal class LibraryDictionaryPackImporter(context: Context) {
    private val database = LibraryDictionaryDatabase(context)

    fun import(uri: android.net.Uri): Int {
        val resolver = database.readableDatabase // Force database initialization before archive parsing.
        resolver.close()
        val context = databaseContext(uri) // Kept separate so URI streams are opened by ContentResolver.
        return context
    }

    private fun databaseContext(uri: android.net.Uri): Int = throw UnsupportedOperationException(
        "Use importFrom(context, uri) to provide the Android content resolver."
    )

    companion object {
        fun importFrom(context: Context, uri: android.net.Uri): Int {
            val database = LibraryDictionaryDatabase(context)
            val resolver = context.contentResolver
            val manifestBytes = java.io.ByteArrayOutputStream()
            val records = mutableListOf<DictionaryDefinition>()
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
                        when (entry.name) {
                            "manifest.json" -> {
                                require(manifest == null) { "Duplicate dictionary manifest." }
                                val bytes = zip.readBounded(MAX_MANIFEST_BYTES)
                                expandedBytes += bytes.size
                                manifest = JSONObject(bytes.toString(Charsets.UTF_8))
                            }
                            "entries.ndjson" -> {
                                require(entriesDigest == null) { "Duplicate dictionary entries file." }
                                val digest = MessageDigest.getInstance("SHA-256")
                                val reader = BufferedReader(InputStreamReader(zip, Charsets.UTF_8))
                                var lineCount = 0
                                while (true) {
                                    val line = reader.readLineBounded(MAX_RECORD_CHARS) ?: break
                                    if (line.isBlank()) continue
                                    val bytes = (line + "\n").toByteArray(Charsets.UTF_8)
                                    expandedBytes += bytes.size
                                    require(expandedBytes <= MAX_EXPANDED_BYTES) { "Dictionary pack is larger than the allowed expanded size." }
                                    digest.update(bytes)
                                    val item = JSONObject(line)
                                    records += DictionaryDefinition(
                                        item.getString("headword"),
                                        item.optString("pronunciation"),
                                        item.optString("partOfSpeech"),
                                        item.getString("definition"),
                                        item.optString("examples"),
                                        "", "", ""
                                    )
                                    lineCount++
                                    require(lineCount <= MAX_ENTRIES) { "Dictionary pack contains too many entries." }
                                }
                                entriesDigest = digest.digest().joinToString("") { "%02x".format(it) }
                                zip.closeEntry()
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
            require(records.size == meta.getInt("entryCount")) { "Dictionary entry count does not match the manifest." }
            require(entriesDigest.equals(meta.getString("entriesSha256"), ignoreCase = true)) {
                "Dictionary pack checksum does not match."
            }
            return database.installPack(source, license, attribution, records.asSequence())
        }

        private const val MAX_MANIFEST_BYTES = 64 * 1024
        private const val MAX_RECORD_CHARS = 256 * 1024
        private const val MAX_ENTRIES = 200_000
        private const val MAX_EXPANDED_BYTES = 64L * 1024L * 1024L

        private fun java.io.InputStream.readBounded(maxBytes: Int): ByteArray {
            val output = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            while (true) {
                val count = read(buffer)
                if (count < 0) break
                require(output.size() + count <= maxBytes) { "Dictionary manifest is too large." }
                output.write(buffer, 0, count)
            }
            return output.toByteArray()
        }

        private fun BufferedReader.readLineBounded(maxChars: Int): String? {
            val out = StringBuilder()
            while (true) {
                val c = read()
                if (c < 0) return if (out.isEmpty()) null else out.toString()
                if (c == '\n'.code) {
                    if (out.isNotEmpty() && out.last() == '\r') out.setLength(out.length - 1)
                    return out.toString()
                }
                require(out.length < maxChars) { "Dictionary record exceeds the permitted size." }
                out.append(c.toChar())
            }
        }
    }
}
