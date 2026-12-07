package com.nearer.app

import android.opengl.EGL14
import android.opengl.GLES20
import android.opengl.Matrix
import com.google.android.filament.Camera
import com.google.android.filament.Engine
import com.google.android.filament.EntityManager
import com.google.android.filament.Fence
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
 * A single Filament engine/scene/target for a complete multi-character movie frame.
 *
 * All native operations are confined to the creating Media3 GL thread. Assets retain their own
 * FilamentInstance/Animator while sharing the same Scene, camera, light, render target and GPU
 * output texture. The returned lease is valid until releaseFrame() is called.
 */

/** Validation for the shared target: colour/depth memory is allocated once, not once per actor. */
internal object StudioFilamentSharedScenePolicy {
    const val BYTES_PER_PIXEL_WITH_DEPTH = 8
    const val MAX_TARGET_BYTES = 128L * 1024L * 1024L

    fun validateAggregateSourceBytes(totalBytes: Long): String? =
        StudioFilamentMultiActorFramePolicy.validateTotalGlbBytes(totalBytes)

    fun validate(width: Int, height: Int, actors: List<StudioFilamentMovieActor>): List<String> {
        val errors = mutableListOf<String>()
        if (width !in 1..Studio3DOffscreenFramePlan.MAX_WIDTH ||
            height !in 1..Studio3DOffscreenFramePlan.MAX_HEIGHT ||
            width.toLong() * height.toLong() > Studio3DOffscreenFramePlan.MAX_PIXELS) {
            errors += "Shared-scene output dimensions exceed the supported off-screen frame limits."
        }
        if (actors.isEmpty()) errors += "Add at least one 3D actor to the scene."
        if (actors.size > StudioFilamentMultiActorFramePolicy.MAX_ACTORS) {
            errors += "A shared scene can contain at most ${StudioFilamentMultiActorFramePolicy.MAX_ACTORS} actors."
        }
        if (actors.map { it.actorId }.distinct().size != actors.size ||
            actors.any { it.actorId.isBlank() || it.actorId.length > 128 }) {
            errors += "Every 3D actor must have a unique ID containing 1–128 characters."
        }
        if (actors.any { it.timelineStartMs < 0L || it.timelineEndMs <= it.timelineStartMs }) {
            errors += "Every character needs a valid positive movie visibility window."
        }
        if (actors.any { it.glbBytes.isEmpty() }) errors += "Every 3D actor needs a locally available GLB model."
        val sourceBudgetError = validateAggregateSourceBytes(actors.sumOf { it.glbBytes.size.toLong() })
        sourceBudgetError?.let(errors::add)
        // Fail before parsing or copying embedded image payloads from an oversized source roster.
        if (sourceBudgetError == null) {
            errors += StudioFilamentMultiActorFramePolicy.validateDecodedTextureMemory(actors)
        }
        actors.forEach { actor ->
            StudioFilamentTransformPlanner.validate(actor.transform).forEach { errors += "${actor.actorId}: $it" }
        }
        // Enforce the complete actor-compositing target budget before Filament allocates any
        // colour/depth or compositor textures. The older shared-scene-only estimate omitted the
        // reusable backdrop and Media3 output targets and could admit resolutions the compositor
        // cannot safely sustain.
        val actorAppearancePlan = StudioFilamentActorCompositingPlanner.plan(
            width = width,
            height = height,
            actors = actors.map { actor ->
                StudioFilamentActorAppearance(
                    actorId = actor.actorId,
                    zIndex = actor.zIndex,
                    opacity = actor.opacity,
                    blendMode = actor.blendMode,
                    maskCount = if (actor.mask.enabled) 1 else 0
                )
            }
        )
        errors += actorAppearancePlan.errors
        if (width > 0 && height > 0) {
            val targetBytes = width.toLong() * height.toLong() * BYTES_PER_PIXEL_WITH_DEPTH
            if (targetBytes > MAX_TARGET_BYTES) {
                errors += "The shared colour/depth target exceeds Studio's 128 MiB target budget."
            }
        }
        return errors
    }
}

internal class StudioFilamentSharedSceneRenderer(
    private val width: Int,
    private val height: Int,
    actors: List<StudioFilamentMovieActor>
) : AutoCloseable {
    private data class LoadedActor(
        val spec: StudioFilamentMovieActor,
        val asset: FilamentAsset,
        val animationIndices: Map<String, Int>,
        val normalizedRoot: FloatArray,
        val compositePass: StudioFilamentActorCompositePass,
        var attached: Boolean
    )

    private val ownerThreadId = Thread.currentThread().id
    private val orderedActors = actors.sortedWith(compareBy<StudioFilamentMovieActor> { it.zIndex }.thenBy { it.actorId })
    private val actorPasses = StudioFilamentActorCompositingPlanner.passesFor(
        orderedActors.map { StudioFilamentActorAppearance(it.actorId, it.zIndex, it.opacity, it.blendMode, if (it.mask.enabled) 1 else 0) }
    ).associateBy { it.actorId }
    private val actorsById = linkedMapOf<String, LoadedActor>()
    private var engine: Engine? = null
    private var renderer: com.google.android.filament.Renderer? = null
    private var scene: Scene? = null
    private var view: View? = null
    private var camera: Camera? = null
    private var cameraEntity = 0
    private var lightEntity = 0
    private var skybox: Skybox? = null
    private var colorTexture: Texture? = null
    private var depthTexture: Texture? = null
    private var renderTarget: RenderTarget? = null
    private var materialProvider: UbershaderProvider? = null
    private var assetLoader: AssetLoader? = null
    private var resourceLoader: ResourceLoader? = null
    private var importedTextureId = 0
    private var outstandingToken: Long? = null
    private var nextToken = 1L
    private var closed = false

    init {
        val errors = StudioFilamentSharedScenePolicy.validate(width, height, actors)
        require(errors.isEmpty()) { errors.joinToString(" ") }
        initialize()
        try {
            orderedActors.forEach(::loadActorTransactionally)
        } catch (failure: Throwable) {
            runCatching { close() }.exceptionOrNull()?.let(failure::addSuppressed)
            throw failure
        }
    }

    /** Render all visible actors at one PTS into the same transparent RGBA8 target. */
    fun renderFrame(request: Studio3DOffscreenFrameRequest): StudioFilamentSharedSceneTextureLease {
        checkThread()
        checkUsable()
        require(request.width == width && request.height == height)
        require(request.presentationTimeUs >= 0L && request.frameIndex >= 0)
        require(request.rowStrideBytes == width * Studio3DOffscreenFramePlan.BYTES_PER_PIXEL)
        require(request.rgbaByteCount == width * height * Studio3DOffscreenFramePlan.BYTES_PER_PIXEL)
        check(outstandingToken == null) { "Release the previous shared-scene frame before rendering another." }

        val framePlan = StudioFilamentSharedSceneFramePlanner.compile(
            actors = orderedActors,
            presentationTimeUs = request.presentationTimeUs,
            animationSamples = request.animations
        )
        require(framePlan.isValid) { framePlan.errors.joinToString(" ") }
        val plannedFrame = checkNotNull(framePlan.frame)
        val visibleActorIds = plannedFrame.actorsBackToFront.mapTo(hashSetOf()) { it.actorId }

        // Visit every actor so actors leaving their timeline window are detached from the Scene.
        // Animation samples come from the same deterministic planner used by the legacy adapter.
        orderedActors.forEach { spec ->
            val loaded = actorsById.getValue(spec.actorId)
            val visible = spec.actorId in visibleActorIds
            setActorAttached(loaded, visible)
            if (visible) {
                applyAnimation(loaded, plannedFrame.animationByActorId[spec.actorId])
                applyTransform(loaded)
            }
        }

        // Sweep gltfio's internal component managers for assets destroyed in earlier frames.
        checkNotNull(assetLoader).gc()
        checkNotNull(renderer).renderStandaloneView(checkNotNull(view))
        val fence = checkNotNull(engine).createFence()
        val fenceStatus = Fence.waitAndDestroy(fence, Fence.Mode.FLUSH)
        check(fenceStatus == Fence.FenceStatus.CONDITION_SATISFIED) {
            "Filament did not complete the shared-scene GPU frame."
        }

        val token = nextToken++
        check(token > 0L) { "Shared-scene frame lease token space exhausted." }
        outstandingToken = token
        return StudioFilamentSharedSceneTextureLease(token, importedTextureId, width, height, request.frameIndex, request.presentationTimeUs)
    }

    /**
     * Render each active actor into the reusable transparent target and consume it before the
     * next actor overwrites that target. The callback runs on this renderer's owner GL thread.
     */
    fun renderActorPasses(
        request: Studio3DOffscreenFrameRequest,
        consume: (StudioFilamentActorCompositePass, StudioFilamentMovieActor, Int) -> Unit
    ) {
        checkThread()
        checkUsable()
        require(request.width == width && request.height == height)
        require(request.presentationTimeUs >= 0L && request.frameIndex >= 0)
        require(request.rowStrideBytes == width * Studio3DOffscreenFramePlan.BYTES_PER_PIXEL)
        require(request.rgbaByteCount == width * height * Studio3DOffscreenFramePlan.BYTES_PER_PIXEL)
        check(outstandingToken == null) { "Release the previous shared-scene frame before rendering another." }
        val compilation = StudioFilamentSharedSceneFramePlanner.compile(
            actors = orderedActors,
            presentationTimeUs = request.presentationTimeUs,
            animationSamples = request.animations
        )
        require(compilation.isValid) { compilation.errors.joinToString(" ") }
        val frame = checkNotNull(compilation.frame)
        val activeIds = frame.actorsBackToFront.mapTo(hashSetOf()) { it.actorId }

        orderedActors.forEach { spec ->
            val loaded = actorsById.getValue(spec.actorId)
            val visible = spec.actorId in activeIds
            setActorAttached(loaded, visible)
            if (visible) {
                applyAnimation(loaded, frame.animationByActorId[spec.actorId])
                applyTransform(loaded)
            }
        }

        checkNotNull(assetLoader).gc()
        val sharedView = checkNotNull(view)
        val sharedRenderer = checkNotNull(renderer)
        val sharedEngine = checkNotNull(engine)
        try {
            frame.actorsBackToFront.forEach { plannedActor ->
                val loaded = actorsById.getValue(plannedActor.actorId)
                // Filament renders through a shared EGL context and may change framebuffer
                // bindings. Preserve Media3's currently-bound output target so the following
                // compositor callback copies and draws into the intended composition surface.
                val outputFramebuffer = IntArray(1)
                GLES20.glGetIntegerv(GLES20.GL_FRAMEBUFFER_BINDING, outputFramebuffer, 0)
                try {
                    sharedView.setVisibleLayers(0xFF, loaded.compositePass.visibilityBit)
                    sharedRenderer.renderStandaloneView(sharedView)
                    val fence = sharedEngine.createFence()
                    val status = Fence.waitAndDestroy(fence, Fence.Mode.FLUSH)
                    check(status == Fence.FenceStatus.CONDITION_SATISFIED) {
                        "Filament did not complete actor ${plannedActor.actorId}'s isolated GPU pass."
                    }
                } finally {
                    // Restore Media3's target even if Filament rendering or fence completion
                    // fails; otherwise the export pipeline may continue drawing into Filament's
                    // off-screen target after this effect reports the frame failure.
                    GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, outputFramebuffer[0])
                }
                // The consumer must finish sampling before the shared target is reused.
                consume(loaded.compositePass, loaded.spec, importedTextureId)
                GLES20.glFinish()
            }
        } finally {
            val allLayers = actorPasses.values.fold(0) { mask, pass -> mask or pass.visibilityBit }
            sharedView.setVisibleLayers(0xFF, allLayers)
        }
    }

    fun releaseFrame(frame: StudioFilamentSharedSceneTextureLease) {
        checkThread()
        checkUsable()
        check(frame.textureId == importedTextureId && frame.width == width && frame.height == height)
        check(outstandingToken == frame.token) { "Stale or duplicate shared-scene frame release." }
        outstandingToken = null
    }

    override fun close() {
        if (closed) return
        checkThread()
        check(outstandingToken == null) { "Release the shared-scene GPU frame before closing Filament." }
        var failure: Throwable? = null
        fun attempt(action: () -> Unit) {
            try { action() } catch (caught: Throwable) {
                if (failure == null) failure = caught else failure?.addSuppressed(caught)
            }
        }

        attempt { engine?.flushAndWait() }
        actorsById.values.toList().asReversed().forEach { loaded ->
            attempt {
                if (loaded.attached) {
                    scene?.removeEntities(loaded.asset.entities)
                    scene?.removeEntities(loaded.asset.lightEntities)
                }
                assetLoader?.destroyAsset(loaded.asset)
                loaded.attached = false
            }
        }
        actorsById.clear()
        attempt { assetLoader?.gc() }
        attempt { resourceLoader?.destroy(); resourceLoader = null }
        attempt { assetLoader?.destroy(); assetLoader = null }
        attempt { materialProvider?.destroy(); materialProvider = null }
        attempt { view?.let { engine?.destroyView(it) }; view = null }
        attempt { renderTarget?.let { engine?.destroyRenderTarget(it) }; renderTarget = null }
        attempt { depthTexture?.let { engine?.destroyTexture(it) }; depthTexture = null }
        attempt { colorTexture?.let { engine?.destroyTexture(it) }; colorTexture = null }
        attempt { scene?.let { engine?.destroyScene(it) }; scene = null }
        attempt { skybox?.let { engine?.destroySkybox(it) }; skybox = null }
        attempt { renderer?.let { engine?.destroyRenderer(it) }; renderer = null }
        attempt {
            if (cameraEntity != 0) {
                engine?.destroyCameraComponent(cameraEntity)
                EntityManager.get().destroy(cameraEntity)
                cameraEntity = 0
                camera = null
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
        if (engine == null && importedTextureId != 0) {
            attempt { GLES20.glDeleteTextures(1, intArrayOf(importedTextureId), 0); importedTextureId = 0 }
        }
        closed = true
        failure?.let { throw it }
    }

    private fun loadActorTransactionally(spec: StudioFilamentMovieActor) {
        val bytes = spec.glbBytes
        require(bytes.isNotEmpty()) { "Actor ${spec.actorId} has an empty GLB." }
        val validation = StudioGlbValidator.validate(bytes)
        require(validation.isValid) { validation.errors.joinToString(" ") }
        val loaded = checkNotNull(assetLoader).createAsset(ByteBuffer.wrap(bytes))
            ?: error("Filament could not parse actor ${spec.actorId}.")
        var attached = false
        try {
            checkNotNull(resourceLoader).loadResources(loaded)
            loaded.releaseSourceData()
            val center = loaded.boundingBox.center
            val half = loaded.boundingBox.halfExtent
            val extent = 2f * maxOf(half[0], half[1], half[2])
            require(extent.isFinite() && extent > 0f) { "Actor ${spec.actorId} has invalid model bounds." }
            val normalized = FloatArray(16)
            Matrix.setIdentityM(normalized, 0)
            val normalizationScale = 2f / extent
            Matrix.scaleM(normalized, 0, normalizationScale, normalizationScale, normalizationScale)
            Matrix.translateM(normalized, 0, -center[0], -center[1], -center[2])
            val animator = loaded.instance.animator
            val names = (0 until animator.animationCount).associate { index ->
                animator.getAnimationName(index).ifBlank { "Animation ${index + 1}" } to index
            }
            val compositePass = actorPasses.getValue(spec.actorId)
            applyActorIsolation(loaded, compositePass)
            checkNotNull(scene).addEntities(loaded.entities)
            attached = true
            checkNotNull(scene).addEntities(loaded.lightEntities)
            val entry = LoadedActor(spec, loaded, names, normalized, compositePass, attached)
            actorsById[spec.actorId] = entry
            applyTransform(entry)
        } catch (failure: Throwable) {
            if (attached) {
                runCatching { checkNotNull(scene).removeEntities(loaded.entities) }
                    .exceptionOrNull()?.let(failure::addSuppressed)
                runCatching { checkNotNull(scene).removeEntities(loaded.lightEntities) }
                    .exceptionOrNull()?.let(failure::addSuppressed)
            }
            runCatching { checkNotNull(assetLoader).destroyAsset(loaded) }
                .exceptionOrNull()?.let(failure::addSuppressed)
            throw failure
        }
    }


    /**
     * Change Scene membership as one logical operation. Filament entity and light membership
     * are separate calls; never mark an actor attached until both succeed, and roll back a
     * partial change so the next frame cannot mistake a half-attached actor for a complete one.
     */
    private fun setActorAttached(loaded: LoadedActor, shouldAttach: Boolean) {
        if (loaded.attached == shouldAttach) return
        val currentScene = checkNotNull(scene)
        if (shouldAttach) {
            currentScene.addEntities(loaded.asset.entities)
            try {
                currentScene.addEntities(loaded.asset.lightEntities)
                loaded.attached = true
            } catch (failure: Throwable) {
                runCatching { currentScene.removeEntities(loaded.asset.lightEntities) }
                    .exceptionOrNull()?.let(failure::addSuppressed)
                runCatching { currentScene.removeEntities(loaded.asset.entities) }
                    .exceptionOrNull()?.let(failure::addSuppressed)
                throw failure
            }
        } else {
            currentScene.removeEntities(loaded.asset.lightEntities)
            try {
                currentScene.removeEntities(loaded.asset.entities)
                loaded.attached = false
            } catch (failure: Throwable) {
                runCatching { currentScene.addEntities(loaded.asset.entities) }
                    .exceptionOrNull()?.let(failure::addSuppressed)
                runCatching { currentScene.addEntities(loaded.asset.lightEntities) }
                    .exceptionOrNull()?.let(failure::addSuppressed)
                throw failure
            }
        }
    }

    /** Isolate each imported actor's renderables and embedded lights for future per-actor passes. */
    private fun applyActorIsolation(asset: FilamentAsset, pass: StudioFilamentActorCompositePass) {
        val renderableManager = checkNotNull(engine).renderableManager
        asset.entities.forEach { entity ->
            val instance = renderableManager.getInstance(entity)
            if (instance != 0) {
                renderableManager.setLayerMask(instance, 0xFF, pass.visibilityBit)
                (0..7).forEach { channel ->
                    renderableManager.setLightChannel(instance, channel, channel == pass.lightChannel)
                }
            }
        }
        val lightManager = checkNotNull(engine).lightManager
        asset.lightEntities.forEach { entity ->
            val instance = lightManager.getInstance(entity)
            if (instance != 0) {
                (0..7).forEach { channel ->
                    lightManager.setLightChannel(instance, channel, channel == pass.lightChannel)
                }
            }
        }
    }

    private fun applyAnimation(loaded: LoadedActor, sample: Studio3DAnimationExportSample?) {
        val animator = loaded.asset.instance.animator
        if (animator.animationCount == 0) {
            require(sample == null) { "Actor ${loaded.spec.actorId} has no embedded animation ${sample?.animationName}." }
            return
        }
        if (sample == null) animator.applyAnimation(0, 0f) else {
            val index = loaded.animationIndices[sample.animationName]
                ?: error("Actor ${loaded.spec.actorId} has no embedded animation named ${sample.animationName}.")
            require(sample.animationTimeUs >= 0L)
            animator.applyAnimation(index, sample.animationTimeUs / 1_000_000f)
        }
        animator.updateBoneMatrices()
    }

    private fun applyTransform(loaded: LoadedActor) {
        val settings = loaded.spec.transform
        val user = FloatArray(16)
        Matrix.setIdentityM(user, 0)
        val rank = orderedActors.indexOfFirst { it.actorId == loaded.spec.actorId }
        check(rank >= 0) { "Actor ${loaded.spec.actorId} is missing from the shared render order." }
        val depthOffset = StudioFilamentActorDepthPlanner.offsetForRank(rank, orderedActors.size)
        Matrix.translateM(user, 0, 0f, settings.verticalOffset, depthOffset)
        Matrix.rotateM(user, 0, settings.rotationYDegrees, 0f, 1f, 0f)
        Matrix.scaleM(user, 0, settings.scale, settings.scale, settings.scale)
        val combined = FloatArray(16)
        Matrix.multiplyMM(combined, 0, user, 0, loaded.normalizedRoot, 0)
        val instance = checkNotNull(engine).transformManager.getInstance(loaded.asset.root)
        check(instance != 0) { "Actor ${loaded.spec.actorId} has no transform root." }
        checkNotNull(engine).transformManager.setTransform(instance, combined)
    }

    private fun initialize() {
        Utils.init()
        Gltfio.init()
        val sharedContext = EGL14.eglGetCurrentContext()
        check(sharedContext != EGL14.EGL_NO_CONTEXT) { "A current Media3 GLES context is required for zero-readback 3D export." }
        // Media3 may enter configure() with a non-zero active texture unit and an input
        // texture already bound. Allocate the imported target on unit 0, then restore the exact
        // binding and active unit so Filament setup does not steal Media3's texture state.
        val previousActiveTexture = IntArray(1).also {
            GLES20.glGetIntegerv(GLES20.GL_ACTIVE_TEXTURE, it, 0)
        }[0]
        val previousTextureBinding = IntArray(1)
        try {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glGetIntegerv(GLES20.GL_TEXTURE_BINDING_2D, previousTextureBinding, 0)
            val ids = IntArray(1)
            GLES20.glGenTextures(1, ids, 0)
            importedTextureId = ids[0]
            check(importedTextureId != 0) { "Unable to allocate the shared-scene output texture." }
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, importedTextureId)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, width, height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
            check(GLES20.glGetError() == GLES20.GL_NO_ERROR) { "Unable to allocate the shared-scene RGBA8 output target." }
            GLES20.glFinish()
        } catch (failure: Throwable) {
            if (importedTextureId != 0) {
                runCatching { GLES20.glDeleteTextures(1, intArrayOf(importedTextureId), 0) }
                    .exceptionOrNull()?.let(failure::addSuppressed)
                importedTextureId = 0
            }
            throw failure
        } finally {
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, previousTextureBinding[0])
            GLES20.glActiveTexture(previousActiveTexture)
        }

        try {
            val e = Engine.Builder().backend(Engine.Backend.OPENGL).sharedContext(sharedContext).build()
            engine = e
            renderer = e.createRenderer().also { filamentRenderer ->
                // Every isolated actor pass must start from a known transparent colour target.
                // OPAQUE view composition avoids Filament's extra translucent-view intermediate
                // path on custom render targets; transparent GLB materials still blend within
                // the view using their material blend mode, and depth remains attached.
                val clearOptions = com.google.android.filament.Renderer.ClearOptions().apply {
                    clearColor = doubleArrayOf(0.0, 0.0, 0.0, 0.0)
                    clear = true
                    discard = true
                }
                filamentRenderer.setClearOptions(clearOptions)
            }
            scene = e.createScene()
            view = e.createView()
            cameraEntity = EntityManager.get().create()
            camera = e.createCamera(cameraEntity)
            lightEntity = EntityManager.get().create()
            LightManager.Builder(LightManager.Type.DIRECTIONAL)
                .direction(-0.35f, -1f, -0.45f).color(1f, 1f, 1f)
                .intensity(80_000f).castShadows(false).build(e, lightEntity)
            val sharedLight = e.lightManager.getInstance(lightEntity)
            (0..7).forEach { channel -> e.lightManager.setLightChannel(sharedLight, channel, true) }
            checkNotNull(scene).addEntity(lightEntity)
            skybox = Skybox.Builder().color(0f, 0f, 0f, 0f).build(e)
            checkNotNull(scene).setSkybox(checkNotNull(skybox))
            colorTexture = Texture.Builder().width(width).height(height).levels(1)
                .sampler(Texture.Sampler.SAMPLER_2D).format(Texture.InternalFormat.RGBA8)
                .usage(Texture.Usage.COLOR_ATTACHMENT or Texture.Usage.SAMPLEABLE)
                .importTexture(importedTextureId.toLong()).build(e)
            depthTexture = Texture.Builder().width(width).height(height).levels(1)
                .sampler(Texture.Sampler.SAMPLER_2D).format(Texture.InternalFormat.DEPTH24)
                .usage(Texture.Usage.DEPTH_ATTACHMENT).build(e)
            renderTarget = RenderTarget.Builder()
                .texture(RenderTarget.AttachmentPoint.COLOR, checkNotNull(colorTexture))
                .texture(RenderTarget.AttachmentPoint.DEPTH, checkNotNull(depthTexture)).build(e)
            checkNotNull(view).apply {
                setScene(checkNotNull(scene))
                setCamera(checkNotNull(camera))
                setRenderTarget(checkNotNull(renderTarget))
                val allActorLayers = actorPasses.values.fold(0) { mask, pass -> mask or pass.visibilityBit }
                setVisibleLayers(0xFF, allActorLayers)
                setViewport(Viewport(0, 0, width, height))
                setPostProcessingEnabled(false)
                setBlendMode(View.BlendMode.OPAQUE)
            }
            checkNotNull(camera).apply {
                setProjection(45.0, width.toDouble() / height.toDouble(), 0.1, 100.0, Camera.Fov.VERTICAL)
                lookAt(0.0, 0.0, 3.5, 0.0, 0.0, 0.0, 0.0, 1.0, 0.0)
            }
            materialProvider = UbershaderProvider(e)
            assetLoader = AssetLoader(e, checkNotNull(materialProvider), EntityManager.get())
            resourceLoader = ResourceLoader(e)
        } catch (failure: Throwable) {
            runCatching { cleanupPartial() }.exceptionOrNull()?.let(failure::addSuppressed)
            if (engine == null && importedTextureId != 0) {
                GLES20.glDeleteTextures(1, intArrayOf(importedTextureId), 0)
                importedTextureId = 0
            }
            throw failure
        }
    }

    private fun cleanupPartial() {
        val e = engine ?: return
        actorsById.values.toList().asReversed().forEach { loaded ->
            runCatching {
                if (loaded.attached) {
                    scene?.removeEntities(loaded.asset.entities)
                    scene?.removeEntities(loaded.asset.lightEntities)
                }
                assetLoader?.destroyAsset(loaded.asset)
            }
        }
        actorsById.clear()
        runCatching { assetLoader?.gc() }
        runCatching { resourceLoader?.destroy() }
        runCatching { assetLoader?.destroy() }
        runCatching { materialProvider?.destroy() }
        view?.let { runCatching { e.destroyView(it) } }
        renderTarget?.let { runCatching { e.destroyRenderTarget(it) } }
        depthTexture?.let { runCatching { e.destroyTexture(it) } }
        colorTexture?.let { runCatching { e.destroyTexture(it) } }
        scene?.let { runCatching { e.destroyScene(it) } }
        skybox?.let { runCatching { e.destroySkybox(it) } }
        renderer?.let { runCatching { e.destroyRenderer(it) } }
        if (cameraEntity != 0) { runCatching { e.destroyCameraComponent(cameraEntity) }; EntityManager.get().destroy(cameraEntity) }
        if (lightEntity != 0) { runCatching { e.lightManager.destroy(lightEntity) }; EntityManager.get().destroy(lightEntity) }
        runCatching { e.destroy() }
        engine = null
        if (importedTextureId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(importedTextureId), 0)
            importedTextureId = 0
        }
    }

    private fun checkUsable() {
        check(!closed && engine != null && scene != null && renderTarget != null) { "Shared Filament scene is not available." }
    }

    private fun checkThread() {
        check(Thread.currentThread().id == ownerThreadId) { "Shared Filament scene operations must run on the initializing GL thread." }
    }
}

internal data class StudioFilamentSharedSceneTextureLease(
    val token: Long,
    val textureId: Int,
    val width: Int,
    val height: Int,
    val frameIndex: Int,
    val presentationTimeUs: Long
)
