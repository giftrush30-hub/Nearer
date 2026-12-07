package com.nearer.app

import org.json.JSONArray
import org.json.JSONObject

internal data class StudioVideoClipState(
    val uri: String,
    val name: String,
    val durationMs: Long,
    val inMs: Long,
    val outMs: Long,
    val isImage: Boolean = false,
    val playbackSpeed: Float = 1f,
    val isFreezeFrame: Boolean = false
)

internal data class StudioVideoProjectState(
    val clips: List<StudioVideoClipState>,
    val backgroundAudioUri: String?,
    val backgroundAudioName: String
)

internal enum class StudioVideoProjectLoadStatus {
    EMPTY,
    READY,
    UNSUPPORTED_VERSION,
    CORRUPT
}

internal data class StudioVideoProjectLoadResult(
    val project: StudioVideoProjectState,
    val status: StudioVideoProjectLoadStatus,
    val storedVersion: Int? = null
) {
    /** Only an absent project or a project understood by this app may be edited and autosaved. */
    val canEdit: Boolean
        get() = status == StudioVideoProjectLoadStatus.EMPTY || status == StudioVideoProjectLoadStatus.READY
}

/** Versioned local timeline codec. Invalid clip entries are skipped safely. */
internal object StudioVideoProjectCodec {
    private const val VERSION = 4

    fun encode(project: StudioVideoProjectState): String {
        val root = JSONObject().put("version", VERSION)
            .put("backgroundAudioUri", project.backgroundAudioUri)
            .put("backgroundAudioName", project.backgroundAudioName)
        val clips = JSONArray()
        project.clips.take(12).forEach { clip ->
            clips.put(JSONObject()
                .put("uri", clip.uri)
                .put("name", clip.name)
                .put("durationMs", clip.durationMs.coerceAtLeast(0L))
                .put("inMs", clip.inMs.coerceAtLeast(0L))
                .put("outMs", clip.outMs.coerceAtLeast(0L))
                .put("isImage", clip.isImage)
                .put("playbackSpeed", clip.playbackSpeed.coerceIn(0.25f, 4f))
                .put("isFreezeFrame", clip.isFreezeFrame && clip.isImage))
        }
        return root.put("clips", clips).toString()
    }

    /**
     * Distinguishes a new project from damaged or newer project data.
     * Callers must not autosave when [StudioVideoProjectLoadResult.canEdit] is false:
     * decoding an unknown version as an empty project and saving it would destroy future edits.
     */
    fun decodeResult(raw: String?): StudioVideoProjectLoadResult {
        val empty = StudioVideoProjectState(emptyList(), null, "")
        if (raw.isNullOrBlank()) {
            return StudioVideoProjectLoadResult(empty, StudioVideoProjectLoadStatus.EMPTY)
        }
        return try {
            val root = JSONObject(raw)
            val version = if (root.has("version")) root.optInt("version", -1) else null
            if (version == null || version !in 1..VERSION) {
                return StudioVideoProjectLoadResult(empty, StudioVideoProjectLoadStatus.UNSUPPORTED_VERSION, version)
            }
            val items = root.optJSONArray("clips")
                ?: return StudioVideoProjectLoadResult(empty, StudioVideoProjectLoadStatus.CORRUPT, version)
            val clips = buildList {
                for (index in 0 until items.length()) {
                    val item = items.optJSONObject(index) ?: continue
                    val uri = item.optString("uri", "").takeIf { it.isNotBlank() } ?: continue
                    val duration = item.optLong("durationMs", 0L).coerceAtLeast(0L)
                    if (duration <= 500L) continue
                    val inMs = item.optLong("inMs", 0L).coerceIn(0L, duration - 500L)
                    val outMs = item.optLong("outMs", duration).coerceIn(inMs + 500L, duration)
                    add(StudioVideoClipState(uri, item.optString("name", "Video clip"), duration, inMs, outMs, item.optBoolean("isImage", false), item.optDouble("playbackSpeed", 1.0).toFloat().coerceIn(0.25f, 4f), item.optBoolean("isFreezeFrame", false) && item.optBoolean("isImage", false)))
                }
            }.take(12)
            StudioVideoProjectLoadResult(
                StudioVideoProjectState(
                    clips = clips,
                    backgroundAudioUri = root.optString("backgroundAudioUri", "").takeIf { it.isNotBlank() && it != "null" },
                    backgroundAudioName = root.optString("backgroundAudioName", "")
                ),
                StudioVideoProjectLoadStatus.READY,
                version
            )
        } catch (_: Throwable) {
            StudioVideoProjectLoadResult(empty, StudioVideoProjectLoadStatus.CORRUPT)
        }
    }

    /** Backwards-compatible convenience API for callers that only need a decoded value. */
    fun decode(raw: String?): StudioVideoProjectState = decodeResult(raw).project
}
