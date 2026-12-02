package com.nearer.app

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil

internal data class StudioGlbAnimationMetadata(
    val name: String,
    val durationMs: Long
)

internal data class StudioGlbAnimationMetadataResult(
    val animations: List<StudioGlbAnimationMetadata>,
    val errors: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty()
}

/**
 * Reads animation names and source durations from embedded glTF animation sampler accessors.
 * It uses only the already-validated local GLB JSON chunk; no model is sent to a service.
 */
internal object StudioGlbAnimationMetadataReader {
    fun read(jsonChunk: String?): StudioGlbAnimationMetadataResult {
        if (jsonChunk.isNullOrBlank()) {
            return StudioGlbAnimationMetadataResult(emptyList(), listOf("The GLB has no readable JSON metadata."))
        }
        val root = runCatching { JSONObject(jsonChunk) }.getOrElse {
            return StudioGlbAnimationMetadataResult(emptyList(), listOf("The GLB animation metadata is malformed."))
        }
        val animations = root.optJSONArray("animations") ?: JSONArray()
        val accessors = root.optJSONArray("accessors") ?: JSONArray()
        val names = mutableSetOf<String>()
        val result = mutableListOf<StudioGlbAnimationMetadata>()
        val errors = mutableListOf<String>()

        for (animationIndex in 0 until animations.length()) {
            val animation = animations.optJSONObject(animationIndex)
            if (animation == null) {
                errors += "GLB animation ${animationIndex + 1} is malformed."
                continue
            }
            val name = animation.optString("name").takeIf { it.isNotBlank() }
                ?: "Animation ${animationIndex + 1}"
            if (!names.add(name)) {
                errors += "The GLB contains duplicate animation name '$name'; rename animations before export."
                continue
            }
            val samplers = animation.optJSONArray("samplers")
            if (samplers == null || samplers.length() == 0) {
                errors += "Animation '$name' has no readable sampler data."
                continue
            }
            var maximumSeconds = 0.0
            var foundInputAccessor = false
            for (samplerIndex in 0 until samplers.length()) {
                val sampler = samplers.optJSONObject(samplerIndex) ?: continue
                val inputAccessorIndex = sampler.optInt("input", -1)
                if (inputAccessorIndex !in 0 until accessors.length()) continue
                val accessor = accessors.optJSONObject(inputAccessorIndex) ?: continue
                val maxValues = accessor.optJSONArray("max") ?: continue
                val maxSeconds = maxValues.optDouble(0, Double.NaN)
                if (!maxSeconds.isFinite() || maxSeconds <= 0.0) continue
                maximumSeconds = maxOf(maximumSeconds, maxSeconds)
                foundInputAccessor = true
            }
            if (!foundInputAccessor) {
                errors += "Animation '$name' does not expose a valid input-time accessor range."
                continue
            }
            val durationMs = ceil(maximumSeconds * 1_000.0).toLong()
            if (durationMs !in 1L..Studio3DAnimationExportPlan.MAX_DURATION_MS) {
                errors += "Animation '$name' has an unsupported source duration."
                continue
            }
            result += StudioGlbAnimationMetadata(name, durationMs)
        }
        return StudioGlbAnimationMetadataResult(result, errors)
    }
}
