package com.nearer.app

internal data class StudioMeshWarpKeyframe(
    val timeMs: Long,
    val pins: List<StudioMeshWarpPin>
)

/**
 * Pure, deterministic interpolation for manual mesh-warp control points.
 * Keyframe times are milliseconds from the start of this clip; callers pass item-local Media3 PTS.
 */
internal object StudioMeshWarpKeyframePlanner {
    const val MAX_KEYFRAMES = 128
    const val MAX_DURATION_MS = 86_400_000L

    fun validate(basePins: List<StudioMeshWarpPin>, keyframes: List<StudioMeshWarpKeyframe>): List<String> = buildList {
        if (keyframes.size > MAX_KEYFRAMES) add("Animated shape warp supports at most $MAX_KEYFRAMES keyframes.")
        if (keyframes.isNotEmpty() && basePins.isEmpty()) add("Animated shape warp requires at least one control point.")
        val baseIds = basePins.map { it.id }
        var previousTime = -1L
        keyframes.forEachIndexed { index, keyframe ->
            if (keyframe.timeMs !in 0L..MAX_DURATION_MS) add("Shape-warp keyframe time is outside the supported 24-hour range.")
            if (keyframe.timeMs <= previousTime) add("Shape-warp keyframe times must be strictly increasing.")
            previousTime = keyframe.timeMs
            if (keyframe.pins.map { it.id } != baseIds) {
                add("Every shape-warp keyframe must preserve the same ordered control-point IDs.")
            }
            if (keyframe.pins.size > 8) add("Keyframe $index exceeds the 8-control-point limit.")
        }
    }

    fun pinsAt(
        basePins: List<StudioMeshWarpPin>,
        keyframes: List<StudioMeshWarpKeyframe>,
        presentationTimeUs: Long
    ): List<StudioMeshWarpPin> {
        if (keyframes.isEmpty()) return basePins
        val timeMs = (presentationTimeUs.coerceAtLeast(0L) / 1_000L).coerceAtMost(MAX_DURATION_MS)
        val nextIndex = keyframes.indexOfFirst { it.timeMs >= timeMs }
        if (nextIndex == 0) return keyframes.first().pins
        if (nextIndex < 0) return keyframes.last().pins
        val previous = keyframes[nextIndex - 1]
        val next = keyframes[nextIndex]
        val progress = ((timeMs - previous.timeMs).toFloat() / (next.timeMs - previous.timeMs).toFloat()).coerceIn(0f, 1f)
        return previous.pins.zip(next.pins).map { (start, end) ->
            fun lerp(a: Float, b: Float) = a + (b - a) * progress
            start.copy(
                centerX = lerp(start.centerX, end.centerX),
                centerY = lerp(start.centerY, end.centerY),
                offsetX = lerp(start.offsetX, end.offsetX),
                offsetY = lerp(start.offsetY, end.offsetY),
                radius = lerp(start.radius, end.radius)
            )
        }
    }
}
