package com.nearer.app

import android.opengl.Matrix
import com.google.android.filament.EntityManager
import com.google.android.filament.gltfio.AssetLoader
import com.google.android.filament.gltfio.FilamentAsset
import com.google.android.filament.gltfio.ResourceLoader
import com.google.android.filament.gltfio.UbershaderProvider
import com.google.android.filament.utils.ModelViewer
import java.nio.ByteBuffer

/**
 * Multi-asset interactive preview hosted by ModelViewer's SurfaceView / camera controls.
 *
 * ModelViewer supplies the Surface swap-chain, camera, touch manipulator and render loop, but its
 * convenience loadModelGlb API intentionally replaces the previous asset. This session instead
 * owns one additional gltfio loader pair on the same Engine and adds every actor to ModelViewer's
 * Scene. The viewer's own asset remains empty, so its single-model animation helper is disabled.
 *
 * All methods are called on the UI / Filament owner thread. The session must be closed before the
 * ModelViewer is destroyed or its SurfaceView is detached.
 */
internal class StudioFilamentMultiActorPreviewSession(
    private val viewer: ModelViewer
) : AutoCloseable {
    private data class LoadedActor(
        val spec: StudioFilamentStoredActor,
        val asset: FilamentAsset,
        val normalizedRoot: FloatArray,
        var attached: Boolean
    )

    private val ownerThreadId = Thread.currentThread().id
    private val engine = viewer.engine
    private val scene = viewer.scene
    private val materialProvider = UbershaderProvider(engine)
    private val assetLoader = AssetLoader(engine, materialProvider, EntityManager.get())
    private val resourceLoader = ResourceLoader(engine)
    private var loadedActors: List<LoadedActor> = emptyList()
    private val playbackClock = StudioFilamentPreviewClock()
    private var closed = false

    init {
        viewer.autoPlayAnimations = false
    }

    /**
     * Replaces the roster atomically: all new assets are parsed and resource-loaded before old
     * actors are removed. If any import fails, the old scene remains intact.
     */
    fun replaceActors(sources: List<Pair<StudioFilamentStoredActor, ByteArray>>) {
        checkThread()
        checkUsable()
        require(sources.size <= StudioFilamentMovieActorStore.MAX_ACTORS) {
            "A preview scene can contain at most seven characters."
        }
        require(sources.map { it.first.uri }.distinct().size == sources.size) {
            "A character can appear only once in the same preview scene."
        }
        val totalBytes = sources.sumOf { it.second.size.toLong() }
        require(totalBytes <= StudioFilamentMultiActorFramePolicy.MAX_TOTAL_GLB_BYTES) {
            "The combined character files exceed the 96 MiB scene import limit."
        }
        val textureEstimates = sources.map { (_, bytes) -> StudioGlbTextureMemoryEstimator.estimate(bytes) }
        val textureErrors = textureEstimates.flatMap { it.errors }
        require(textureErrors.isEmpty()) {
            "The preview scene cannot safely estimate every embedded texture: ${textureErrors.joinToString(" ")}"
        }
        val estimatedTextureBytes = textureEstimates.sumOf { it.decodedBytes }
        require(StudioGlbTextureMemoryEstimator.validateAggregate(estimatedTextureBytes) == null) {
            StudioGlbTextureMemoryEstimator.validateAggregate(estimatedTextureBytes)
                ?: "The combined preview textures exceed Studio's memory budget."
        }

        // Keep already-loaded assets when the roster is reordered or one character is added.
        // This avoids re-decoding every GLB and briefly doubling the whole scene's GPU residency.
        val existingByUri = loadedActors.associateBy { it.spec.uri }
        val nextActors = mutableListOf<LoadedActor>()
        val newlyLoaded = mutableListOf<LoadedActor>()
        try {
            sources.forEach { (spec, bytes) ->
                val existing = existingByUri[spec.uri]
                if (existing != null) {
                    nextActors += existing.copy(spec = spec)
                } else {
                    require(bytes.isNotEmpty()) { "Character ${spec.index + 1} is empty." }
                    val validation = StudioGlbValidator.validate(bytes)
                    require(validation.isValid) { validation.errors.joinToString(" ") }
                    val asset = assetLoader.createAsset(ByteBuffer.wrap(bytes))
                        ?: error("Filament could not open character ${spec.index + 1}.")
                    var entitiesAttached = false
                    var lightsAttached = false
                    try {
                        resourceLoader.loadResources(asset)
                        asset.releaseSourceData()
                        val normalized = normalizedRoot(asset)
                        applyActorTransform(asset, normalized, spec, sources.size)
                        val visibleAtStart = StudioFilamentPreviewVisibilityPolicy.isVisibleAt(spec, 0L)
                        if (visibleAtStart) {
                            scene.addEntities(asset.entities)
                            entitiesAttached = true
                            scene.addEntities(asset.lightEntities)
                            lightsAttached = true
                        }
                        val loaded = LoadedActor(spec, asset, normalized, visibleAtStart)
                        newlyLoaded += loaded
                        nextActors += loaded
                    } catch (failure: Throwable) {
                        if (lightsAttached) runCatching { scene.removeEntities(asset.lightEntities) }
                        if (entitiesAttached) runCatching { scene.removeEntities(asset.entities) }
                        runCatching { assetLoader.destroyAsset(asset) }
                        throw failure
                    }
                }
            }
        } catch (failure: Throwable) {
            newlyLoaded.asReversed().forEach { loaded ->
                if (loaded.attached) {
                    runCatching { scene.removeEntities(loaded.asset.lightEntities) }
                    runCatching { scene.removeEntities(loaded.asset.entities) }
                }
                runCatching { assetLoader.destroyAsset(loaded.asset) }
            }
            throw failure
        }

        val retainedUris = nextActors.mapTo(hashSetOf()) { it.spec.uri }
        val removed = loadedActors.filterNot { it.spec.uri in retainedUris }
        loadedActors = nextActors.toList()
        if (removed.isNotEmpty()) {
            // A previous viewer.render() may still be executing on the GPU. Wait before releasing
            // any actor buffers/textures that an in-flight frame could still reference.
            engine.flushAndWait()
        }
        removed.asReversed().forEach { loaded ->
            if (loaded.attached) {
                scene.removeEntities(loaded.asset.entities)
                scene.removeEntities(loaded.asset.lightEntities)
            }
            assetLoader.destroyAsset(loaded.asset)
        }
        loadedActors.forEach { loaded ->
            applyActorTransform(loaded.asset, loaded.normalizedRoot, loaded.spec, loadedActors.size)
        }
        // Loading or adding a character must not restart the movie clock. Otherwise an actor
        // added halfway through playback makes every existing actor jump back to its start.
    }

    /** Apply live editor changes without reloading model geometry or textures. */
    fun updateActors(specs: List<StudioFilamentStoredActor>) {
        checkThread()
        checkUsable()
        val byUri = specs.associateBy { it.uri }
        loadedActors = loadedActors.map { loaded ->
            val updated = byUri[loaded.spec.uri] ?: loaded.spec
            applyActorTransform(loaded.asset, loaded.normalizedRoot, updated, loadedActors.size)
            loaded.copy(spec = updated)
        }
    }

    fun animationCount(actorIndex: Int): Int =
        loadedActors.firstOrNull { it.spec.index == actorIndex }?.asset?.instance?.animator?.animationCount ?: 0

    /** Advance every actor independently, then render the complete shared Scene once. */
    fun render(frameTimeNanos: Long, playing: Boolean): Boolean {
        checkThread()
        checkUsable()
        val elapsedMs = playbackClock.advance(frameTimeNanos, playing) / 1_000_000L
        loadedActors.forEach { loaded ->
            setActorAttached(loaded, StudioFilamentPreviewVisibilityPolicy.isVisibleAt(loaded.spec, elapsedMs))
            val animator = loaded.asset.instance.animator
            if (animator.animationCount == 0) return@forEach
            val selectedIndex = loaded.spec.animationIndex.coerceIn(0, animator.animationCount - 1)
            val withinAnimationWindow = elapsedMs >= loaded.spec.animationStartMs &&
                elapsedMs < loaded.spec.animationEndMs
            val index = if (withinAnimationWindow) selectedIndex else 0
            val duration = animator.getAnimationDuration(index)
            val activeElapsedMs = (elapsedMs - loaded.spec.animationStartMs).coerceAtLeast(0L)
            val localTime = if (withinAnimationWindow && duration.isFinite() && duration > 0f) {
                (activeElapsedMs / 1_000f) % duration
            } else {
                0f
            }
            animator.applyAnimation(index, localTime)
            animator.updateBoneMatrices()
        }
        // ModelViewer only collects its own AssetLoader; this session owns a second loader.
        assetLoader.gc()
        return viewer.render(frameTimeNanos)
    }

    override fun close() {
        if (closed) return
        checkThread()
        var failure: Throwable? = null
        fun attempt(action: () -> Unit) {
            try {
                action()
            } catch (caught: Throwable) {
                if (failure == null) failure = caught else failure?.addSuppressed(caught)
            }
        }
        // ModelViewer.render() submits work asynchronously. Drain it before destroying assets
        // that may still be referenced by the last submitted frame.
        attempt { engine.flushAndWait() }
        loadedActors.asReversed().forEach { loaded ->
            if (loaded.attached) {
                attempt { scene.removeEntities(loaded.asset.entities) }
                attempt { scene.removeEntities(loaded.asset.lightEntities) }
            }
            attempt { assetLoader.destroyAsset(loaded.asset) }
        }
        loadedActors = emptyList()
        attempt { assetLoader.gc() }
        attempt { resourceLoader.destroy() }
        attempt { assetLoader.destroy() }
        attempt { materialProvider.destroyMaterials() }
        attempt { materialProvider.destroy() }
        closed = true
        failure?.let { throw it }
    }

    /** Keep character geometry and its embedded lights in sync with its movie visibility. */
    private fun setActorAttached(loaded: LoadedActor, shouldAttach: Boolean) {
        if (loaded.attached == shouldAttach) return
        if (shouldAttach) {
            scene.addEntities(loaded.asset.entities)
            try {
                scene.addEntities(loaded.asset.lightEntities)
                loaded.attached = true
            } catch (failure: Throwable) {
                runCatching { scene.removeEntities(loaded.asset.lightEntities) }
                    .exceptionOrNull()?.let(failure::addSuppressed)
                runCatching { scene.removeEntities(loaded.asset.entities) }
                    .exceptionOrNull()?.let(failure::addSuppressed)
                throw failure
            }
        } else {
            scene.removeEntities(loaded.asset.lightEntities)
            try {
                scene.removeEntities(loaded.asset.entities)
                loaded.attached = false
            } catch (failure: Throwable) {
                runCatching { scene.addEntities(loaded.asset.entities) }
                    .exceptionOrNull()?.let(failure::addSuppressed)
                runCatching { scene.addEntities(loaded.asset.lightEntities) }
                    .exceptionOrNull()?.let(failure::addSuppressed)
                throw failure
            }
        }
    }

    private fun normalizedRoot(asset: FilamentAsset): FloatArray {
        val center = asset.boundingBox.center
        val half = asset.boundingBox.halfExtent
        val extent = 2f * maxOf(half[0], half[1], half[2])
        require(extent.isFinite() && extent > 0f) { "The selected character has invalid model bounds." }
        return FloatArray(16).also { matrix ->
            Matrix.setIdentityM(matrix, 0)
            // ModelViewer's default orbit manipulator targets (0, 0, -4), and its own
            // transformToUnitCube() uses the same default center. Match that camera space.
            Matrix.translateM(matrix, 0, 0f, 0f, -4f)
            val scale = 2f / extent
            Matrix.scaleM(matrix, 0, scale, scale, scale)
            Matrix.translateM(matrix, 0, -center[0], -center[1], -center[2])
        }
    }

    private fun applyActorTransform(
        asset: FilamentAsset,
        normalizedRoot: FloatArray,
        spec: StudioFilamentStoredActor,
        actorCount: Int
    ) {
        val settings = StudioFilamentTransformSettings(
            scale = spec.scale,
            rotationYDegrees = spec.rotationYDegrees,
            verticalOffset = spec.verticalOffset
        )
        require(StudioFilamentTransformPlanner.validate(settings).isEmpty()) {
            "Character ${spec.index + 1} has invalid transform settings."
        }
        val user = FloatArray(16)
        Matrix.setIdentityM(user, 0)
        val depthOffset = StudioFilamentActorDepthPlanner.offsetForRank(spec.index, actorCount)
        Matrix.translateM(user, 0, 0f, settings.verticalOffset, depthOffset)
        Matrix.rotateM(user, 0, settings.rotationYDegrees, 0f, 1f, 0f)
        Matrix.scaleM(user, 0, settings.scale, settings.scale, settings.scale)
        val combined = FloatArray(16)
        Matrix.multiplyMM(combined, 0, user, 0, normalizedRoot, 0)
        val root = engine.transformManager.getInstance(asset.root)
        check(root != 0) { "Filament did not create a root transform for character ${spec.index + 1}." }
        engine.transformManager.setTransform(root, combined)
    }

    private fun checkThread() {
        check(Thread.currentThread().id == ownerThreadId) {
            "All multi-character preview operations must run on the Filament owner thread."
        }
    }

    private fun checkUsable() {
        check(!closed) { "The multi-character preview session has been closed." }
    }
}
