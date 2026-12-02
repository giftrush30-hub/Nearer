package com.nearer.app

import android.opengl.EGL14
import android.opengl.GLES20
import android.opengl.Matrix
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.Fence
import com.google.android.filament.EntityManager
import com.google.android.filament.LightManager
import com.google.android.filament.RenderTarget
import com.google.android.filament.Scene
import com.google.android.filament.Skybox
import com.google.android.filament.Texture
import com.google.android.filament.View
import com.google.android.filament.Viewport
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.Gltfio
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.Utils
import java.nio.ByteBuffer

/**
 * Renders an animated GLB into an imported GLES texture using Filament's off-screen RenderTarget.
 * It has no swapchain, SurfaceView, Bitmap, CPU pixel readback, or whole-movie frame buffer.
 *
 * Methods are confined to the creating GL/Filament thread and require its EGL context to remain
 * current. One output lease is allowed at a time: Media3 returns it with releaseFrame only after
 * its GPU read has completed. This bounded first bridge favors correctness; a multi-slot
 * asynchronous fence ring is a later throughput optimization.
 */
internal class StudioFilamentOffscreenFrameRenderer(
    private val actorId: String,
    private val width: Int,
    private val height: Int,
    private val transformSettings: StudioFilamentTransformSettings = StudioFilamentTransformSettings()
) : AutoCloseable {
    private val ownerThreadId = Thread.currentThread().id
    private var engine: Engine? = null
    private var renderer: com.google.android.filament.Renderer? = null
    private var scene: Scene? = null
    private var view: View? = null
    private var camera: Camera? = null
    private var cameraEntity = 0
    private var lightEntity = 0
    private var skybox: Skybox? = null
    private var texture: Texture? = null
    private var depthTexture: Texture? = null
    private var renderTarget: RenderTarget? = null
    private var materialProvider: UbershaderProvider? = null
    private var assetLoader: AssetLoader? = null
    private var resourceLoader: ResourceLoader? = null
    private var asset: FilamentAsset? = null
    private var animationIndices: Map<String, Int> = emptyMap()
    private var normalizedRootTransform: FloatArray? = null
    private var importedTextureId = 0
    private var outstandingToken: Long? = null
    private var nextToken = 1L
    private var closed = false

    init {
        require(actorId.isNotBlank() && actorId.length <= 128)
        require(width in 1..Studio3DOffscreenFramePlan.MAX_WIDTH)
        require(height in 1..Studio3DOffscreenFramePlan.MAX_HEIGHT)
        require(width.toLong() * height.toLong() <= Studio3DOffscreenFramePlan.MAX_PIXELS)
        require(width.toLong() * height.toLong() * Studio3DOffscreenFramePlan.BYTES_PER_PIXEL <=
            Studio3DOffscreenFramePlan.MAX_FRAME_BYTES)
        require(StudioFilamentTransformPlanner.validate(transformSettings).isEmpty())
        initialize()
    }

    /** Load a locally stored GLB; embedded GLB buffers and images need no network access. */
    fun loadGlb(bytes: ByteArray) {
        checkThread()
        checkUsable()
        require(bytes.isNotEmpty()) { "The selected 3D model is empty." }
        val validation = StudioGlbValidator.validate(bytes)
        require(validation.isValid) { validation.errors.joinToString(" ") }
        check(asset == null) { "A GLB is already loaded in this renderer." }

        val loaded = checkNotNull(assetLoader).createAsset(ByteBuffer.wrap(bytes))
            ?: error("Filament could not parse the selected GLB.")
        try {
            checkNotNull(resourceLoader).loadResources(loaded)
            loaded.releaseSourceData()
            checkNotNull(scene).addEntities(loaded.entities)
            asset = loaded
            val animator = loaded.instance.animator
            animationIndices = (0 until animator.animationCount).associate { index ->
                animator.getAnimationName(index).ifBlank { "Animation ${index + 1}" } to index
            }
            normalizeRoot(loaded)
        } catch (failure: Throwable) {
            // addEntities() may already have succeeded before normalization or animation
            // metadata validation fails. Detach those entities before destroying the asset;
            // otherwise the Scene can retain references to entities whose native asset has
            // already been released.
            runCatching { checkNotNull(scene).removeEntities(loaded.entities) }
                .exceptionOrNull()?.let(failure::addSuppressed)
            runCatching { checkNotNull(assetLoader).destroyAsset(loaded) }
                .exceptionOrNull()?.let(failure::addSuppressed)
            throw failure
        }
    }

    /** Render one timeline timestamp and return a GPU-only texture lease to the Media3 caller. */
    fun renderFrame(request: Studio3DOffscreenFrameRequest): Studio3DOffscreenGpuFrame {
        checkThread()
        checkUsable()
        checkNotNull(asset) { "Load a GLB model before rendering its animation." }
        require(request.width == width && request.height == height)
        require(request.presentationTimeUs >= 0L)
        require(request.frameIndex >= 0)
        require(request.rowStrideBytes == width * Studio3DOffscreenFramePlan.BYTES_PER_PIXEL)
        require(request.rgbaByteCount == width * height * Studio3DOffscreenFramePlan.BYTES_PER_PIXEL)
        check(outstandingToken == null) { "The previous 3D texture is still in use by Media3." }

        applyAnimation(request.animations)
        applyUserTransform()
        checkNotNull(renderer).renderStandaloneView(checkNotNull(view))
        // Filament owns a separate shared EGL context. Wait for a real GPU fence before handing
        // the imported texture to Media3; a command-queue flush alone is not GPU completion.
        val completionFence = checkNotNull(engine).createFence()
        val fenceStatus = Fence.waitAndDestroy(completionFence, Fence.Mode.FLUSH)
        check(fenceStatus == Fence.FenceStatus.CONDITION_SATISFIED) {
            "Filament did not complete the off-screen GPU frame."
        }

        val token = nextToken++
        check(token > 0L) { "3D frame token space exhausted." }
        outstandingToken = token
        return Studio3DOffscreenGpuFrame(
            token, actorId, importedTextureId, width, height, request.presentationTimeUs
        )
    }

    /** Release only after the downstream Media3 GPU consumer has completed its read. */
    fun releaseFrame(frame: Studio3DOffscreenGpuFrame) {
        checkThread()
        checkUsable()
        require(frame.actorId == actorId && frame.textureId == importedTextureId)
        check(outstandingToken == frame.token) { "Stale or duplicate 3D output texture release." }
        outstandingToken = null
    }

    override fun close() {
        if (closed) return
        checkThread()
        check(outstandingToken == null) {
            "Media3 still owns the off-screen 3D texture; release its frame lease before closing."
        }

        var failure: Throwable? = null
        fun attempt(action: () -> Unit) {
            try {
                action()
            } catch (caught: Throwable) {
                if (failure == null) failure = caught else failure?.addSuppressed(caught)
            }
        }

        // Keep tearing down after an individual failure so one bad native resource cannot leave
        // the remaining Filament objects and imported GL name permanently allocated.
        attempt { engine?.flushAndWait() }
        attempt {
            asset?.let { loaded ->
                scene?.removeEntities(loaded.entities)
                assetLoader?.destroyAsset(loaded)
                asset = null
            }
        }
        attempt { resourceLoader?.destroy(); resourceLoader = null }
        attempt { assetLoader?.destroy(); assetLoader = null }
        attempt { materialProvider?.destroy(); materialProvider = null }
        attempt { view?.let { engine?.destroyView(it) }; view = null }
        attempt { renderTarget?.let { engine?.destroyRenderTarget(it) }; renderTarget = null }
        attempt { depthTexture?.let { engine?.destroyTexture(it) }; depthTexture = null }
        attempt { texture?.let { engine?.destroyTexture(it) }; texture = null }
        attempt { scene?.let { engine?.destroyScene(it) }; scene = null }
        attempt { skybox?.let { engine?.destroySkybox(it) }; skybox = null }
        attempt { renderer?.let { engine?.destroyRenderer(it) }; renderer = null }
        attempt {
            if (cameraEntity != 0) {
                engine?.destroyCameraComponent(cameraEntity)
                EntityManager.get().destroy(cameraEntity)
                cameraEntity = 0
            }
        }
        attempt {
            if (lightEntity != 0) {
                engine?.lightManager?.destroy(lightEntity)
                EntityManager.get().destroy(lightEntity)
                lightEntity = 0
            }
        }
        attempt { engine?.destroy(); engine = null }
        if (engine == null) {
            attempt {
                if (importedTextureId != 0) {
                    GLES20.glDeleteTextures(1, intArrayOf(importedTextureId), 0)
                    importedTextureId = 0
                }
            }
        }
        closed = true
        failure?.let { throw it }
    }

    private fun initialize() {
        Utils.init()
        Gltfio.init()
        val sharedContext = EGL14.eglGetCurrentContext()
        check(sharedContext != EGL14.EGL_NO_CONTEXT) {
            "A current Media3 GLES context is required for zero-readback 3D export."
        }
        val ids = IntArray(1)
        GLES20.glGenTextures(1, ids, 0)
        importedTextureId = ids[0]
        check(importedTextureId != 0) { "Unable to allocate the Filament output texture." }
        try {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, importedTextureId)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0,
                GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            check(GLES20.glGetError() == GLES20.GL_NO_ERROR) { "Unable to allocate the RGBA8 output target." }
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
            GLES20.glFinish()

            val e = Engine.Builder().backend(Engine.Backend.OPENGL).sharedContext(sharedContext).build()
            engine = e
            renderer = e.createRenderer()
            scene = e.createScene()
            view = e.createView()
            cameraEntity = EntityManager.get().create()
            camera = e.createCamera(cameraEntity)
            lightEntity = EntityManager.get().create()
            LightManager.Builder(LightManager.Type.DIRECTIONAL)
                .direction(-0.35f, -1f, -0.45f).color(1f, 1f, 1f)
                .intensity(80_000f).castShadows(false).build(e, lightEntity)
            checkNotNull(scene).addEntity(lightEntity)
            skybox = Skybox.Builder().color(0f, 0f, 0f, 0f).build(e)
            checkNotNull(scene).setSkybox(checkNotNull(skybox))

            texture = Texture.Builder().width(width).height(height).levels(1)
                .sampler(Texture.Sampler.SAMPLER_2D).format(Texture.InternalFormat.RGBA8)
                .usage(Texture.Usage.COLOR_ATTACHMENT or Texture.Usage.SAMPLEABLE)
                .importTexture(importedTextureId.toLong()).build(e)
            depthTexture = Texture.Builder().width(width).height(height).levels(1)
                .sampler(Texture.Sampler.SAMPLER_2D).format(Texture.InternalFormat.DEPTH24)
                .usage(Texture.Usage.DEPTH_ATTACHMENT).build(e)
            renderTarget = RenderTarget.Builder()
                .texture(RenderTarget.AttachmentPoint.COLOR, checkNotNull(texture))
                .texture(RenderTarget.AttachmentPoint.DEPTH, checkNotNull(depthTexture))
                .build(e)

            checkNotNull(view).apply {
                setScene(checkNotNull(scene))
                setCamera(checkNotNull(camera))
                setRenderTarget(checkNotNull(renderTarget))
                setViewport(Viewport(0, 0, width, height))
                setPostProcessingEnabled(false)
                setBlendMode(View.BlendMode.TRANSLUCENT)
            }
            checkNotNull(camera).apply {
                setProjection(45.0, width.toDouble() / height.toDouble(), 0.1, 100.0, Camera.Fov.VERTICAL)
                lookAt(0.0, 0.0, 3.5, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0)
            }
            materialProvider = UbershaderProvider(e)
            assetLoader = AssetLoader(e, checkNotNull(materialProvider), EntityManager.get())
            resourceLoader = ResourceLoader(e)
        } catch (failure: Throwable) {
            runCatching { engine?.flushAndWait() }.exceptionOrNull()?.let(failure::addSuppressed)
            runCatching { cleanupPartial() }.exceptionOrNull()?.let(failure::addSuppressed)
            if (engine == null && importedTextureId != 0) {
                GLES20.glDeleteTextures(1, intArrayOf(importedTextureId), 0)
                importedTextureId = 0
            }
            throw failure
        }
    }

    private fun normalizeRoot(loaded: FilamentAsset) {
        val center = loaded.boundingBox.center
        val half = loaded.boundingBox.halfExtent
        val extent = 2f * maxOf(half[0], half[1], half[2])
        require(extent.isFinite() && extent > 0f) { "The GLB has invalid model bounds." }
        val scale = 2f / extent
        val root = FloatArray(16)
        Matrix.setIdentityM(root, 0)
        Matrix.scaleM(root, 0, scale, scale, scale)
        Matrix.translateM(root, 0, -center[0], -center[1], -center[2])
        normalizedRootTransform = root
        applyUserTransform()
    }

    private fun applyAnimation(samples: List<Studio3DAnimationExportSample>) {
        val loaded = checkNotNull(asset)
        val animator = loaded.instance.animator
        val matching = samples.filter { it.actorId == actorId }
        require(matching.size <= 1) { "Actor $actorId has overlapping animation samples." }
        val sample = matching.singleOrNull()
        if (animator.animationCount == 0) {
            require(sample == null) { "This GLB has no embedded animation named " + sample?.animationName }
            return
        }
        if (sample == null) animator.applyAnimation(0, 0f)
        else {
            val index = animationIndices[sample.animationName]
                ?: error("The GLB has no embedded animation named " + sample.animationName)
            require(sample.animationTimeUs >= 0L)
            animator.applyAnimation(index, sample.animationTimeUs / 1_000_000f)
        }
        animator.updateBoneMatrices()
    }

    private fun applyUserTransform() {
        val base = normalizedRootTransform ?: return
        val user = FloatArray(16)
        Matrix.setIdentityM(user, 0)
        Matrix.translateM(user, 0, 0f, transformSettings.verticalOffset, 0f)
        Matrix.rotateM(user, 0, transformSettings.rotationYDegrees, 0f, 1f, 0f)
        Matrix.scaleM(user, 0, transformSettings.scale, transformSettings.scale, transformSettings.scale)
        val combined = FloatArray(16)
        Matrix.multiplyMM(combined, 0, user, 0, base, 0)
        val root = checkNotNull(engine).transformManager.getInstance(checkNotNull(asset).root)
        check(root != 0)
        checkNotNull(engine).transformManager.setTransform(root, combined)
    }

    private fun cleanupPartial() {
        val e = engine ?: return
        asset?.let { scene?.removeEntities(it.entities); assetLoader?.destroyAsset(it) }
        resourceLoader?.destroy()
        assetLoader?.destroy()
        materialProvider?.destroy()
        view?.let(e::destroyView)
        renderTarget?.let(e::destroyRenderTarget)
        depthTexture?.let(e::destroyTexture)
        texture?.let(e::destroyTexture)
        scene?.let(e::destroyScene)
        skybox?.let(e::destroySkybox)
        renderer?.let(e::destroyRenderer)
        if (cameraEntity != 0) { e.destroyCameraComponent(cameraEntity); EntityManager.get().destroy(cameraEntity) }
        if (lightEntity != 0) { e.lightManager.destroy(lightEntity); EntityManager.get().destroy(lightEntity) }
        e.destroy()
        engine = null
        if (importedTextureId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(importedTextureId), 0)
            importedTextureId = 0
        }
    }

    private fun checkUsable() {
        check(!closed && engine != null && texture != null && renderTarget != null) {
            "Filament off-screen renderer is not available."
        }
    }

    private fun checkThread() {
        check(Thread.currentThread().id == ownerThreadId) {
            "Filament rendering must remain on its initializing GL thread."
        }
    }
}

internal data class Studio3DOffscreenGpuFrame(
    val token: Long,
    val actorId: String,
    val textureId: Int,
    val width: Int,
    val height: Int,
    val presentationTimeUs: Long
)
