package com.nearer.app

/**
 * Maps the editor's back-to-front actor order onto small, bounded world-space depth planes.
 *
 * The Filament cameras look from +Z toward the origin. The first actor is placed farthest away;
 * later actors move toward the camera. This makes opaque-character overlap follow the editor's
 * persisted order without allocating one render target per actor.
 */
internal object StudioFilamentActorDepthPlanner {
    const val MAX_ACTORS = 7
    const val DEPTH_STEP = 0.06f

    fun offsetForRank(rank: Int, actorCount: Int): Float {
        require(actorCount in 1..MAX_ACTORS) { "A 3D scene supports 1..$MAX_ACTORS depth planes." }
        require(rank in 0 until actorCount) { "Actor depth rank is outside the scene roster." }
        return (rank - (actorCount - 1) / 2f) * DEPTH_STEP
    }
}
