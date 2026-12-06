package com.nearer.app

/** Ensures preview and final export are built from the same actor/animation/appearance recipe. */
internal object StudioMovieSceneParityPolicy {
    fun fingerprint(scene: StudioFilamentMovieScene): String {
        val actorSignature = scene.actors.sortedWith(compareBy<StudioFilamentMovieActor> { it.zIndex }.thenBy { it.actorId })
            .joinToString(";") { actor ->
                listOf(
                    actor.actorId, actor.glbBytes.contentHashCode(), actor.zIndex,
                    actor.transform, actor.timelineStartMs, actor.timelineEndMs,
                    actor.opacity, actor.mask, actor.blendMode
                ).joinToString("|")
            }
        val animationSignature = scene.animationTracks.joinToString(";") { it.toString() }
        return listOf(scene.durationMs, scene.frameRate, actorSignature, animationSignature).joinToString("#")
    }

    fun validate(previewFingerprint: String?, exportScene: StudioFilamentMovieScene): List<String> {
        if (previewFingerprint == null) return emptyList()
        return if (previewFingerprint == fingerprint(exportScene)) emptyList()
        else listOf("The 3D preview and export scene settings no longer match. Reopen the preview before exporting.")
    }
}
