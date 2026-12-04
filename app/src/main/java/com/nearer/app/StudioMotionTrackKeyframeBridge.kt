package com.nearer.app

/**
 * Turns a successful offline point track into animation keyframes for one manual shape-warp point.
 *
 * Long tracks are sampled evenly to fit the editor's keyframe limit. The first and last frames
 * are always kept, and other warp points retain their saved values.
 */
internal object StudioMotionTrackKeyframeBridge {
    fun createKeyframes(
        basePins: List<StudioMeshWarpPin>,
        trackedPinId: String,
        track: StudioMotionTrack,
        frameIntervalMs: Long
    ): List<StudioMeshWarpKeyframe> {
        require(basePins.isNotEmpty()) { "Add at least one shape-warp point first." }
        require(trackedPinId.isNotBlank()) { "Choose a shape-warp point to follow." }
        require(basePins.map { it.id }.toSet().size == basePins.size) { "Shape-warp point IDs must be unique." }
        require(basePins.any { it.id == trackedPinId }) { "The selected shape-warp point no longer exists." }
        require(frameIntervalMs in 1L..1_000L) { "The video frame interval is not supported." }
        require(track.lostAtFrame == null && track.points.size >= 2 && track.points.all { it.isTracked }) {
            "Tracking stopped before the full clip was followed. Track the point again before applying it."
        }
        require(track.points.first().frameIndex == 0) { "The track must begin at the first frame." }

        track.points.forEachIndexed { index, point ->
            require(point.frameIndex == index) { "Tracking frames must be in order with no gaps." }
            require(point.x.isFinite() && point.y.isFinite() && point.x in 0f..1f && point.y in 0f..1f) {
                "A tracked position is outside the picture."
            }
            require(point.confidence.isFinite() && point.confidence in 0f..1f) {
                "A tracking confidence value is invalid."
            }
        }
        val lastTimeMs = Math.multiplyExact(track.points.last().frameIndex.toLong(), frameIntervalMs)
        require(lastTimeMs <= StudioMeshWarpKeyframePlanner.MAX_DURATION_MS) {
            "This track is longer than the supported animation."
        }

        val maxKeyframes = StudioMeshWarpKeyframePlanner.MAX_KEYFRAMES
        val selectedPoints = if (track.points.size <= maxKeyframes) {
            track.points
        } else {
            // Integer arithmetic keeps samples evenly spaced and always includes both endpoints.
            (0 until maxKeyframes).map { sample ->
                val sourceIndex = (sample.toLong() * (track.points.lastIndex).toLong() /
                    (maxKeyframes - 1).toLong()).toInt()
                track.points[sourceIndex]
            }
        }
        val keyframes = selectedPoints.map { point ->
            val timeMs = Math.multiplyExact(point.frameIndex.toLong(), frameIntervalMs)
            val movedPins = basePins.map { pin ->
                if (pin.id == trackedPinId) pin.copy(centerX = point.x, centerY = point.y) else pin
            }
            StudioMeshWarpKeyframe(timeMs, movedPins)
        }
        val errors = StudioMeshWarpKeyframePlanner.validate(basePins, keyframes)
        require(errors.isEmpty()) { errors.joinToString(" ") }
        return keyframes
    }
}
