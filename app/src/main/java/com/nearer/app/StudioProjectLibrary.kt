package com.nearer.app

import android.content.Context
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream

internal data class StudioProjectRecord(
    val id: String,
    val title: String,
    val kind: String,
    val updatedAtMs: Long,
    val payloadJson: String,
    val archived: Boolean = false
)

internal data class StudioProjectLibrary(val projects: List<StudioProjectRecord>)

internal enum class StudioProjectLibraryLoadStatus { EMPTY, READY, UNSUPPORTED_VERSION, CORRUPT }

internal data class StudioProjectLibraryLoadResult(
    val library: StudioProjectLibrary,
    val status: StudioProjectLibraryLoadStatus,
    val storedVersion: Int? = null
) {
    val canWrite: Boolean
        get() = status == StudioProjectLibraryLoadStatus.EMPTY || status == StudioProjectLibraryLoadStatus.READY
}

internal object StudioProjectLibraryCodec {
    private const val VERSION = 1
    private const val MAX_PROJECTS = 2_000
    private const val MAX_TITLE_LENGTH = 80
    private const val MAX_ID_LENGTH = 128

    fun encode(library: StudioProjectLibrary): String {
        val items = JSONArray()
        library.projects.asSequence().filter { isValid(it) }.distinctBy { it.id }.take(MAX_PROJECTS).forEach { project ->
            items.put(JSONObject()
                .put("id", project.id)
                .put("title", project.title.trim().take(MAX_TITLE_LENGTH))
                .put("kind", project.kind)
                .put("updatedAtMs", project.updatedAtMs.coerceAtLeast(0L))
                .put("payloadJson", project.payloadJson)
                .put("archived", project.archived))
        }
        return JSONObject().put("version", VERSION).put("projects", items).toString()
    }

    fun decodeResult(raw: String?): StudioProjectLibraryLoadResult {
        if (raw.isNullOrBlank()) {
            return StudioProjectLibraryLoadResult(StudioProjectLibrary(emptyList()), StudioProjectLibraryLoadStatus.EMPTY)
        }
        return try {
            val root = JSONObject(raw)
            if (!root.has("version")) {
                return StudioProjectLibraryLoadResult(StudioProjectLibrary(emptyList()), StudioProjectLibraryLoadStatus.CORRUPT)
            }
            val version = root.optInt("version", -1)
            if (version != VERSION) {
                return StudioProjectLibraryLoadResult(StudioProjectLibrary(emptyList()), StudioProjectLibraryLoadStatus.UNSUPPORTED_VERSION, version)
            }
            val items = root.optJSONArray("projects")
                ?: return StudioProjectLibraryLoadResult(StudioProjectLibrary(emptyList()), StudioProjectLibraryLoadStatus.CORRUPT, version)
            if (items.length() > MAX_PROJECTS) {
                return StudioProjectLibraryLoadResult(StudioProjectLibrary(emptyList()), StudioProjectLibraryLoadStatus.CORRUPT, version)
            }
            val parsed = buildList {
                for (index in 0 until items.length()) {
                    val item = items.optJSONObject(index) ?: continue
                    val project = StudioProjectRecord(
                        id = item.optString("id", "").trim(),
                        title = item.optString("title", "").trim(),
                        kind = item.optString("kind", "VIDEO").trim().ifBlank { "VIDEO" },
                        updatedAtMs = item.optLong("updatedAtMs", 0L).coerceAtLeast(0L),
                        payloadJson = item.optString("payloadJson", ""),
                        archived = item.optBoolean("archived", false)
                    )
                    if (isValid(project)) add(project.copy(title = project.title.take(MAX_TITLE_LENGTH)))
                }
            }
            val projects = parsed.distinctBy { it.id }
            val status = if (projects.size == items.length()) StudioProjectLibraryLoadStatus.READY
                else StudioProjectLibraryLoadStatus.CORRUPT
            StudioProjectLibraryLoadResult(StudioProjectLibrary(projects), status, version)
        } catch (_: Throwable) {
            StudioProjectLibraryLoadResult(StudioProjectLibrary(emptyList()), StudioProjectLibraryLoadStatus.CORRUPT)
        }
    }

    fun decode(raw: String?): StudioProjectLibrary = decodeResult(raw).library

    private fun isValid(project: StudioProjectRecord): Boolean =
        project.id.isNotBlank() && project.id.length <= MAX_ID_LENGTH &&
            project.title.isNotBlank() && project.kind.isNotBlank() && project.payloadJson.isNotBlank()
}

internal class StudioProjectLibraryStore(context: Context) {
    private val baseFile = File(File(context.filesDir, "studio-projects").apply { mkdirs() }, "library.json")
    private val file = AtomicFile(baseFile)

    companion object {
        private val processLock = Any()
    }

    fun readResult(): StudioProjectLibraryLoadResult = synchronized(processLock) {
        try {
            file.openRead().bufferedReader(Charsets.UTF_8).use { reader ->
                val raw = reader.readText()
                if (raw.isBlank()) {
                    StudioProjectLibraryLoadResult(StudioProjectLibrary(emptyList()), StudioProjectLibraryLoadStatus.CORRUPT)
                } else {
                    StudioProjectLibraryCodec.decodeResult(raw)
                }
            }
        } catch (_: FileNotFoundException) {
            StudioProjectLibraryLoadResult(StudioProjectLibrary(emptyList()), StudioProjectLibraryLoadStatus.EMPTY)
        } catch (_: Throwable) {
            StudioProjectLibraryLoadResult(StudioProjectLibrary(emptyList()), StudioProjectLibraryLoadStatus.CORRUPT)
        }
    }

    fun read(): StudioProjectLibrary = readResult().library

    fun write(library: StudioProjectLibrary) = synchronized(processLock) {
        val existing = readResult()
        check(existing.canWrite) {
            "Saved movie catalogue is protected (${existing.status.name.lowercase()}). It was not overwritten."
        }
        writeUnchecked(library)
    }

    private fun writeUnchecked(library: StudioProjectLibrary) {
        var output: FileOutputStream? = null
        try {
            val stream = file.startWrite()
            output = stream
            stream.write(StudioProjectLibraryCodec.encode(library).toByteArray(Charsets.UTF_8))
            stream.fd.sync()
            file.finishWrite(stream)
        } catch (failure: Throwable) {
            output?.let(file::failWrite)
            throw failure
        }
    }

    fun upsert(project: StudioProjectRecord) = synchronized(processLock) {
        require(project.id.isNotBlank()) { "Project ID cannot be blank" }
        val existing = readResult()
        check(existing.canWrite) {
            "Saved movie catalogue is protected (${existing.status.name.lowercase()}). It was not overwritten."
        }
        val current = existing.library.projects.filterNot { it.id == project.id }
        writeUnchecked(StudioProjectLibrary((current + project).sortedByDescending { it.updatedAtMs }))
    }

    fun touch(projectId: String, updatedAtMs: Long = System.currentTimeMillis()) = synchronized(processLock) {
        val existing = readResult()
        check(existing.canWrite) {
            "Saved movie catalogue is protected (${existing.status.name.lowercase()}). It was not overwritten."
        }
        existing.library.projects.firstOrNull { it.id == projectId }?.let { project ->
            val current = existing.library.projects.filterNot { it.id == projectId }
            writeUnchecked(StudioProjectLibrary((current + project.copy(updatedAtMs = updatedAtMs.coerceAtLeast(0L)))
                .sortedByDescending { it.updatedAtMs }))
        }
    }

    fun remove(projectId: String) = synchronized(processLock) {
        val existing = readResult()
        check(existing.canWrite) {
            "Saved movie catalogue is protected (${existing.status.name.lowercase()}). It was not overwritten."
        }
        writeUnchecked(StudioProjectLibrary(existing.library.projects.filterNot { it.id == projectId }))
    }
}
