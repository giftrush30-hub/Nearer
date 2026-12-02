package com.nearer.app

import androidx.media3.common.ColorInfo
import androidx.media3.common.OverlaySettings
import androidx.media3.common.util.UnstableApi

@UnstableApi
internal data class StudioGpuMedia3BlendLayerConfig(
    val inputId: Int,
    val zIndex: Int,
    val opacity: Float = 1f,
    val blendModeCode: Int = StudioGpuBlendModeCode.NORMAL,
    val transform: StudioGpuOverlayTransform = StudioGpuOverlayTransform()
) {
    companion object {
        fun fromOverlaySettings(
            inputId: Int,
            zIndex: Int,
            overlaySettings: OverlaySettings,
            blendModeCode: Int = StudioGpuBlendModeCode.NORMAL
        ): StudioGpuMedia3BlendLayerConfig {
            val backgroundAnchor = overlaySettings.backgroundFrameAnchor
            val overlayAnchor = overlaySettings.overlayFrameAnchor
            val scale = overlaySettings.scale
            return StudioGpuMedia3BlendLayerConfig(
                inputId = inputId,
                zIndex = zIndex,
                opacity = overlaySettings.alphaScale,
                blendModeCode = blendModeCode,
                transform = StudioGpuOverlayTransform(
                    backgroundAnchorX = backgroundAnchor.first,
                    backgroundAnchorY = backgroundAnchor.second,
                    overlayAnchorX = overlayAnchor.first,
                    overlayAnchorY = overlayAnchor.second,
                    scaleX = scale.first,
                    scaleY = scale.second,
                    rotationDegrees = overlaySettings.rotationDegrees
                )
            )
        }
    }
}

internal data class StudioGpuMedia3PlannedLayer(
    val inputId: Int,
    val textureToken: Long,
    val textureId: Int,
    val producerSyncObject: Long?,
    val opacity: Float,
    val blendModeCode: Int,
    val zIndex: Int,
    val transformationMatrix: FloatArray
)

internal enum class StudioGpuMedia3BatchTimestampPolicy {
    /** Every input frame must be within the existing 1 ms synchronization tolerance. */
    STRICT_SYNCHRONIZED,
    /** Secondary frames may be nearest-neighbour samples; primary input defines output cadence. */
    PRIMARY_CADENCE_NEAREST_SECONDARY
}

internal data class StudioGpuMedia3BlendBatchPlan(
    val presentationTimeUs: Long,
    val layers: List<StudioGpuMedia3PlannedLayer>,
    val errors: List<String>
) {
    val isValid: Boolean get() = errors.isEmpty()
    val textureTokens: List<Long> get() = layers.map { it.textureToken }
    val renderLayers: List<StudioGpuBlendPassLayer>
        get() = layers.map {
            StudioGpuBlendPassLayer(it.textureId, it.opacity, it.blendModeCode, it.transformationMatrix)
        }
}

/** Pure bridge from a synchronized Media3 frame batch to the GLES renderer's ordered inputs. */
@UnstableApi
internal object StudioGpuMedia3BlendBatchPlanner {
    fun plan(
        batch: StudioGpuFrameBatch,
        configs: List<StudioGpuMedia3BlendLayerConfig>,
        leasesByToken: Map<Long, StudioGpuMedia3InputLease>,
        outputWidth: Int = 1920,
        outputHeight: Int = 1080,
        timestampPolicy: StudioGpuMedia3BatchTimestampPolicy =
            StudioGpuMedia3BatchTimestampPolicy.STRICT_SYNCHRONIZED,
        primaryInputId: Int? = null
    ): StudioGpuMedia3BlendBatchPlan {
        val errors = mutableListOf<String>()
        if (batch.framesByInput.size !in 1..StudioGpuBlendPlanner.MAX_SIMULTANEOUS_LAYERS) {
            errors += "A GPU blend batch must contain 1..8 synchronized inputs."
        }
        if (batch.presentationTimeUs < 0L) errors += "Batch presentation timestamp cannot be negative."
        if (outputWidth <= 0 || outputHeight <= 0) errors += "Output dimensions must be positive."
        if (timestampPolicy == StudioGpuMedia3BatchTimestampPolicy.PRIMARY_CADENCE_NEAREST_SECONDARY) {
            if (primaryInputId == null || primaryInputId !in batch.framesByInput) {
                errors += "Nearest-secondary timestamp policy requires the primary input to be present."
            } else if (batch.framesByInput[primaryInputId]?.presentationTimeUs != batch.presentationTimeUs) {
                errors += "Primary input timestamp must define the output batch cadence."
            }
        }
        val batchColorInfos = batch.framesByInput.values.mapNotNull { leasesByToken[it.textureToken]?.colorInfo }.distinct()
        if (batchColorInfos.size > 1) errors += "All GPU blend inputs must use the same ColorInfo."
        if (batchColorInfos.any { ColorInfo.isTransferHdr(it) }) {
            errors += "HDR input is not supported by the current SDR GLES blend shader."
        }
        if (batchColorInfos.any { it.lumaBitdepth > 8 || it.chromaBitdepth > 8 }) {
            errors += "The current RGBA8 GLES blend targets do not preserve input bit depth above 8 bits."
        }
        val frameIds = batch.framesByInput.keys
        batch.framesByInput.forEach { (mapInputId, frame) ->
            if (frame.inputId != mapInputId) errors += "Frame input ID does not match its batch map key."
            if (frame.textureToken <= 0L) errors += "Input $mapInputId has an invalid texture token."
            if (frame.presentationTimeUs < 0L) errors += "Input $mapInputId has a negative presentation timestamp."
        }
        if (frameIds.size != frameIds.toSet().size) errors += "Batch input IDs must be unique."
        val configIds = configs.map { it.inputId }
        if (configIds.size != configIds.toSet().size) errors += "Layer configuration input IDs must be unique."
        if (configIds.toSet() != frameIds) errors += "Layer configurations must match every synchronized batch input exactly."

        val planned = mutableListOf<StudioGpuMedia3PlannedLayer>()
        configs.forEach { config ->
            if (!config.opacity.isFinite() || config.opacity < 0f) {
                errors += "Input ${config.inputId} alpha scale must be finite and non-negative."
            }
            if (config.blendModeCode !in StudioGpuBlendShaderProgram.MODE_NORMAL..StudioGpuBlendShaderProgram.MODE_LIGHTEN) {
                errors += "Input ${config.inputId} has an unsupported blend mode."
            }
            val frame = batch.framesByInput[config.inputId] ?: return@forEach
            val lease = leasesByToken[frame.textureToken]
            if (lease == null) {
                errors += "Input ${config.inputId} has no retained Media3 texture lease."
                return@forEach
            }
            if (lease.inputId != config.inputId) errors += "Input ${config.inputId} lease identity does not match."
            if (lease.textureId <= 0 || lease.width <= 0 || lease.height <= 0) {
                errors += "Input ${config.inputId} has invalid texture metadata."
            }
            if (lease.presentationTimeUs != frame.presentationTimeUs) {
                errors += "Input ${config.inputId} lease timestamp does not match its synchronized frame."
            }
            if (timestampPolicy == StudioGpuMedia3BatchTimestampPolicy.STRICT_SYNCHRONIZED) {
                // Subtract larger minus smaller after non-negative validation to avoid Long overflow.
                val delta = if (frame.presentationTimeUs >= batch.presentationTimeUs) {
                    frame.presentationTimeUs - batch.presentationTimeUs
                } else {
                    batch.presentationTimeUs - frame.presentationTimeUs
                }
                if (delta > StudioGpuBlendPlanner.TIMESTAMP_TOLERANCE_US) {
                    errors += "Input ${config.inputId} is outside the 1 ms batch timestamp tolerance."
                }
            }
            val transformPlan = StudioGpuOverlayTransformPlanner.plan(
                overlayWidth = lease.width,
                overlayHeight = lease.height,
                backgroundWidth = outputWidth,
                backgroundHeight = outputHeight,
                transform = config.transform
            )
            if (!transformPlan.isValid) {
                errors += transformPlan.errors.map { "Input ${config.inputId}: $it" }
                return@forEach
            }
            planned += StudioGpuMedia3PlannedLayer(
                inputId = config.inputId,
                textureToken = frame.textureToken,
                textureId = lease.textureId,
                producerSyncObject = lease.producerSyncObject,
                opacity = config.opacity,
                blendModeCode = config.blendModeCode,
                zIndex = config.zIndex,
                transformationMatrix = checkNotNull(transformPlan.matrix)
            )
        }
        if (planned.map { it.textureToken }.distinct().size != planned.size) {
            errors += "Each synchronized input must own a distinct texture lease token."
        }
        if (planned.map { it.textureId }.distinct().size != planned.size) {
            errors += "Synchronized inputs cannot alias the same producer texture ID."
        }
        if (errors.isNotEmpty()) return StudioGpuMedia3BlendBatchPlan(batch.presentationTimeUs, emptyList(), errors.distinct())
        return StudioGpuMedia3BlendBatchPlan(
            batch.presentationTimeUs,
            planned.sortedWith(compareBy<StudioGpuMedia3PlannedLayer> { it.zIndex }.thenBy { it.inputId }),
            emptyList()
        )
    }
}


/** Matches Media3 DefaultVideoCompositor's rule that the first registered input is on top. */
internal object StudioGpuMedia3ZOrder {
    fun defaultSourceOverZIndex(inputId: Int): Int {
        require(inputId >= 0) { "Input ID must be non-negative." }
        return -inputId
    }
}
