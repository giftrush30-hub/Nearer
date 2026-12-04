package com.nearer.app

/**
 * Turns a successful offline point track into animation keyframes for one manual shape-warp point.
 *
 * The caller chooses the tracked point and clip frame interval. Other warp points keep their
 * existing values, so tracking one area cannot unexpectedly move the rest of the picture.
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
        require(track.points.size <= StudioMeshWarpKeyframePlanner.MAX_KEYFRAMES) {
            "This track has too many points for one animation. Use a shorter clip."
        }

        val selectedPin = basePins.first { it.id == trackedPinId }
        val keyframes = track.points.mapIndexed { index, point ->
            require(point.frameIndex == index) { "Tracking frames must be in order with no gaps." }
            require(point.x.isFinite() && point.y.isFinite() && point.x in 0f..1f && point.y in 0f..1f) {
                "A tracked position is outside the picture."
            }
            require(point.confidence.isFinite() && point.confidence in 0f..1f) {
                "A tracking confidence value is invalid."
            }
            val timeMs = Math.multiplyExact(point.frameIndex.toLong(), frameIntervalMs)
            require(timeMs <= StudioMeshWarpKeyframePlanner.MAX_DURATION_MS) {
                "This track is longer than the supported animation."
            }
            val movedPins = basePins.map { pin ->
                if (pin.id == trackedPinId) pin.copy(centerX = point.x, centerY = point.y) else pin
            }
            StudioMeshWarpKeyframe(timeMs, movedPins)
        }
        require(keyframes.first().pins.any { it.id == selectedPin.id }) 
        val errors = StudioMeshWarpKeyframePlanner.validate(basePins, keyframes)
        require(errors.isEmpty()) { errors.joinToString(" ") }
        return keyframes
    }
}
