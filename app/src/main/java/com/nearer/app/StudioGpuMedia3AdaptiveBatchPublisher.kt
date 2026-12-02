package com.nearer.app

import android.opengl.GLES20
import androidx.media3.common.VideoCompositorSettings
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.GlTextureProducer

/**
 * Reconfigures the GPU renderer and bounded output pool when the actual synchronized input
 * frame dimensions change. A resize is deferred while Media3 still owns an output slot.
 */
@UnstableApi
internal class StudioGpuMedia3AdaptiveBatchPublisher(
    private val leases: StudioGpuMedia3LeaseRegistry,
    private val fences: StudioGpuMedia3FenceLifecycle,
    private val settingsAt: () -> VideoCompositorSettings,
    private val textureOutputListener: GlTextureProducer.Listener,
    private val outputCapacity: Int
) : StudioGpuMedia3BatchPublisher, AutoCloseable {
    private val ownerThreadId = Thread.currentThread().id
    private var renderer: StudioGpuBlendPassRenderer? = null
    private var outputPool: StudioGpuMedia3OutputTexturePool? = null
    private var pipeline: StudioGpuMedia3FrameOutputPipeline? = null
    private var configuredSize: Size? = null
    private var closed = false

    override fun renderAndPublish(
        batch: StudioGpuFrameBatch,
        layerConfigs: List<StudioGpuMedia3BlendLayerConfig>
    ): StudioGpuMedia3PublishResult {
        checkThread()
        check(!closed) { "Adaptive GPU batch publisher is closed." }
        val inputSizes = batch.framesByInput.toSortedMap().values.map { frame ->
            val lease = checkNotNull(leases.get(frame.textureToken)) {
                "Missing Media3 texture lease for token ${frame.textureToken}."
            }
            Size(lease.width, lease.height)
        }
        val outputSize = StudioGpuMedia3OutputSizePlanner.plan(settingsAt(), inputSizes)
        if (!configure(outputSize)) return StudioGpuMedia3PublishResult.OUTPUT_BACK_PRESSURE
        return checkNotNull(pipeline).renderAndPublish(batch, layerConfigs)
    }

    fun releaseOutputTexture(presentationTimeUs: Long) {
        checkThread()
        outputPool?.releaseOutputTexture(presentationTimeUs)
    }

    fun inUseSlotCount(): Int {
        checkThread()
        return outputPool?.inUseSlotCount() ?: 0
    }

    fun flush() {
        checkThread()
        outputPool?.flush()
    }

    override fun close() {
        checkThread()
        if (closed) return
        check(inUseSlotCount() == 0) {
            "Cannot close adaptive publisher while Media3 still owns output textures."
        }
        releaseConfiguredResources()
        closed = true
    }

    private fun configure(size: Size): Boolean {
        if (configuredSize == size) return true
        if ((outputPool?.inUseSlotCount() ?: 0) > 0) return false

        val memoryErrors = StudioGpuMedia3PipelineMemoryPolicy.validate(
            size.width, size.height, outputCapacity
        ) + StudioGpuMedia3OutputPoolPolicy.validate(size.width, size.height, outputCapacity)
        if (memoryErrors.isNotEmpty()) {
            throw StudioGpuMedia3UnsupportedOutputSizeException(memoryErrors.joinToString(" "))
        }
        val maxTextureSize = IntArray(1)
        GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, maxTextureSize, 0)
        if (size.width > maxTextureSize[0] || size.height > maxTextureSize[0]) {
            throw StudioGpuMedia3UnsupportedOutputSizeException(
                "Requested output ${size.width}x${size.height} exceeds GLES texture limit ${maxTextureSize[0]}."
            )
        }

        releaseConfiguredResources()
        val nextRenderer = StudioGpuBlendPassRenderer()
        var nextOutputPool: StudioGpuMedia3OutputTexturePool? = null
        try {
            nextRenderer.initialize(size.width, size.height)
            val createdOutputPool = StudioGpuMedia3OutputTexturePool(
                size.width, size.height, outputCapacity, textureOutputListener
            )
            nextOutputPool = createdOutputPool
            val processor = StudioGpuMedia3BlendBatchProcessor(leases, fences, nextRenderer)
            val nextPipeline = StudioGpuMedia3FrameOutputPipeline(
                processor, createdOutputPool, size.width, size.height
            )
            renderer = nextRenderer
            outputPool = createdOutputPool
            pipeline = nextPipeline
            configuredSize = size
            return true
        } catch (failure: Throwable) {
            runCatching { nextOutputPool?.close() }
            runCatching { nextRenderer.close() }
            throw failure
        }
    }

    private fun releaseConfiguredResources() {
        check((outputPool?.inUseSlotCount() ?: 0) == 0) {
            "Cannot resize GPU renderer while Media3 owns output textures."
        }
        outputPool?.close()
        renderer?.close()
        outputPool = null
        renderer = null
        pipeline = null
        configuredSize = null
    }

    private fun checkThread() {
        check(ownerThreadId == Thread.currentThread().id) {
            "Adaptive GPU batch publisher must only be accessed from its serialized GL thread."
        }
    }
}


@UnstableApi
internal class StudioGpuMedia3UnsupportedOutputSizeException(message: String) : IllegalStateException(message)
