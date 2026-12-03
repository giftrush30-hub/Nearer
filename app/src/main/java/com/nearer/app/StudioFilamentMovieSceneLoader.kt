package com.nearer.app

import android.content.Context
import android.net.Uri

/** Loads every remembered local actor and its own transform/animation for preview and export. */
internal object StudioFilamentMovieSceneLoader {
    fun loadRemembered(
        context: Context,
        durationMs: Long,
        frameRate: Int = StudioMovieFrameRateResolver.DEFAULT_FRAME_RATE
    ): StudioFilamentMovieScene? {
        require(durationMs in 1L..Studio3DAnimationExportPlan.MAX_DURATION_MS) {
            "The movie duration is outside the supported 3D animation range."
        }
        val storedActors = StudioFilamentMovieActorStore.load(context)
        if (storedActors.isEmpty()) return null
        require(storedActors.size <= StudioFilamentMovieActorStore.MAX_ACTORS)

        val actors = mutableListOf<StudioFilamentMovieActor>()
        val tracks = mutableListOf<Studio3DAnimationExportTrack>()
        var remainingGlbBytes = StudioFilamentMultiActorFramePolicy.MAX_TOTAL_GLB_BYTES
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
            val metadata = StudioGlbAnimationMetadataReader.read(validation.jsonChunk)
            require(metadata.isValid) {
                "Character ${stored.index + 1}: ${metadata.errors.joinToString(" ")}"
            }
            val actorStartMs = (durationMs * stored.timelineStartFraction.toDouble()).toLong()
                .coerceIn(0L, durationMs - 1L)
            val actorEndMs = (durationMs * stored.timelineEndFraction.toDouble()).toLong()
                .coerceIn(actorStartMs + 1L, durationMs)
            val actor = StudioFilamentMovieActor(
                actorId = stored.actorId,
                glbBytes = bytes,
                zIndex = stored.index * 10,
                transform = StudioFilamentTransformSettings(
                    scale = stored.scale,
                    rotationYDegrees = stored.rotationYDegrees,
                    verticalOffset = stored.verticalOffset
                ),
                timelineStartMs = actorStartMs,
                timelineEndMs = actorEndMs,
                opacity = stored.opacity,
                mask = stored.mask,
                blendMode = stored.blendMode
            )
            actors += actor
            metadata.animations.getOrNull(stored.animationIndex)?.let { animation ->
                tracks += Studio3DAnimationExportTrack(
                    actorId = stored.actorId,
                    animationName = animation.name,
                    timelineStartMs = actorStartMs,
                    timelineEndMs = actorEndMs,
                    animationDurationMs = animation.durationMs,
                    playbackRate = 1f,
                    loop = true
                )
            }
        }
        return StudioFilamentMovieScene(
            durationMs = durationMs,
            frameRate = frameRate,
            actors = actors,
            animationTracks = tracks
        )
    }
}
