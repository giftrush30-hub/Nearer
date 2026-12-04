package com.nearer.app

import android.opengl.GLES20

/**
 * Runs the exact per-actor appearance pass used by movie export on a preview GL surface.
 *
 * The caller owns the current EGL/GLES context and its destination framebuffer. It must clear or
 * draw the preview backdrop before calling renderFrame. This is intentional: blend modes need
 * the same backdrop pixels as the movie timeline, not an invented transparent/black background.
 *
 * All methods must be called on the GL thread that constructs this class. The shared Filament
 * renderer and the appearance compositor then use that same current context.
 */
@androidx.media3.common.util.UnstableApi
internal class StudioFilamentAppearancePreviewRenderer(
    private val width: Int,
    private val height: Int,
    actors: List<StudioFilamentMovieActor>
) : AutoCloseable {
    private val ownerThreadId = Thread.currentThread().id
    private val sceneRenderer = StudioFilamentSharedSceneRenderer(width, height, actors)
    private val appearanceCompositor = try {
        StudioFilamentActorAppearanceGlCompositor(width, height)
    } catch (failure: Throwable) {
        runCatching { sceneRenderer.close() }
            .exceptionOrNull()?.let(failure::addSuppressed)
        throw failure
    }
    private var closed = false

    /**
     * Composite all visible 3D actors over the pixels already present in the bound framebuffer.
     * Animation samples and presentation time are passed through the same frame planner as export.
     */
    fun renderFrame(request: Studio3DOffscreenFrameRequest) {
        checkThread()
        check(!closed) { "The 3D appearance preview renderer is closed." }
        require(request.width == width && request.height == height) {
            "Preview frame dimensions must match the configured renderer."
        }
        sceneRenderer.renderActorPasses(request) { _, actor, textureId ->
            appearanceCompositor.composite(textureId, actor)
        }
        val error = GLES20.glGetError()
        check(error == GLES20.GL_NO_ERROR) {
            "GLES error while rendering the 3D appearance preview: 0x${error.toString(16)}"
        }
    }

    override fun close() {
        checkThread()
        if (closed) return
        var failure: Throwable? = null
        try {
            appearanceCompositor.close()
        } catch (caught: Throwable) {
            failure = caught
        }
        try {
            sceneRenderer.close()
        } catch (caught: Throwable) {
            if (failure == null) failure = caught else failure?.addSuppressed(caught)
        }
        closed = true
        failure?.let { throw it }
    }

    private fun checkThread() {
        check(Thread.currentThread().id == ownerThreadId) {
            "The 3D appearance preview renderer must stay on its creating GL thread."
        }
    }
}
