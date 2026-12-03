package com.nearer.app

import android.content.Context
import android.net.Uri

/** Loads every remembered local actor and its own transform/animation for preview and export. */
internal object StudioFilamentMovieSceneLoader {
    fun loadRemembered(
        context: Context,
        durationMs: Long,
        frameRate: Int = StudioMovieFrameRateResolver.DEFAULT_FRAME_RATE,
        projectId: String = "workspace"
    ): StudioFilamentMovieScene? {
        require(durationMs in 1L..Studio3DAnimationExportPlan.MAX_DURATION_MS) {
            "The movie duration is outside the supported 3D animation range."
        }
        val storedActors = StudioFilamentMovieActorStore.load(context, projectId)
        if (storedActors.isEmpty()) return null
        require(storedActors.size <= StudioFilamentMovieActorStore.MAX_ACTORS)

        val actors = mutableListOf<StudioFilamentMovieActor>()
        val tracks = mutableListOf<Studio3DAnimationExportTrack>()
        var remainingGlbBytes = StudioFilamentMultiActorFramePolicy.MAX_TOTAL_GLB_BYTES
        var remainingDecodedTextureBytes = StudioGlbTextureMemoryEstimator.MAX_TOTAL_DECODED_BYTES
        storedActors.forEach { stored ->
            val uri = Uri.parse(stored.uri)
            require(remainingGlbBytes > 0L) {
                "The combined GLB source files exceed Studio's 96 MiB import-data limit."
            }
            val bytes = readLocalGlb(
                context, uri,
                remainingGlbBytes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            )
            remainingGlbBytes -= bytes.size.toLong()
            val validation = StudioGlbValidator.validate(bytes)
            require(validation.isValid) {
                "Character ${stored.index + 1}: ${validation.errors.joinToString(" ")}"
            }
            val textureEstimate = StudioGlbTextureMemoryEstimator.estimate(bytes)
            require(textureEstimate.isValid) {
                "Character ${stored.index + 1}: ${textureEstimate.errors.joinToString(" ")}"
            }
            remainingDecodedTextureBytes -= textureEstimate.decodedBytes
            require(remainingDecodedTextureBytes >= 0L) {
                "The combined 3D characters exceed Studio's 192 MiB decoded-texture budget. Use smaller textures or fewer characters."
            }
            val metadata = StudioGlbAnimationMetadataReader.read(validation.jsonChunk)
            require(metadata.isValid) {
                "Character ${stored.index + 1}: ${metadata.errors.joinToString(" ")}"
            }
            val visibilityStartMs = (durationMs * stored.visibilityStartFraction.toDouble()).toLong()
                .coerceIn(0L, durationMs - 1L)
            val visibilityEndMs = (durationMs * stored.visibilityEndFraction.toDouble()).toLong()
                .coerceIn(visibilityStartMs + 1L, durationMs)
            val actor = StudioFilamentMovieActor(
                actorId = stored.actorId,
                glbBytes = bytes,
                zIndex = stored.index * 10,
                transform = StudioFilamentTransformSettings(
                    scale = stored.scale,
                    rotationYDegrees = stored.rotationYDegrees,
                    verticalOffset = stored.verticalOffset
                ),
                timelineStartMs = visibilityStartMs,
                timelineEndMs = visibilityEndMs,
                opacity = stored.opacity,
                mask = stored.mask,
                blendMode = stored.blendMode
            )
            actors += actor
            metadata.animations.getOrNull(stored.animationIndex)?.let { animation ->
                val animationStartMs = stored.animationStartMs.coerceAtMost(durationMs - 1L)
                val animationEndMs = stored.animationEndMs.coerceAtMost(durationMs)
                if (animationEndMs > animationStartMs) tracks += Studio3DAnimationExportTrack(
                    actorId = stored.actorId,
                    animationName = animation.name,
                    timelineStartMs = animationStartMs,
                    timelineEndMs = animationEndMs,
                    animationDurationMs = animation.durationMs,
                    playbackRate = 1f,
                    loop = true
                )
            }
        }
        return StudioFilamentMovieScene(
            durationMs = durationMs,
            // Sample the animation clock at the maximum supported cadence. The old fixed 30 fps
            // quantized 60 fps exports to every other pose; the Media3 frame PTS still determines
            // the requested frame, so 24/30 fps exports remain timestamp-driven too.
            frameRate = frameRate,
            actors = actors,
            animationTracks = tracks
        )
    }
}
