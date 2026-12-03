package com.nearer.app

/** Keeps per-clip mesh-warp animation attached to the media clip when its timeline position changes. */
internal object StudioTimelineKeyframeRemapper {
    fun move(
        keyframes: Map<Int, List<StudioMeshWarpKeyframe>>,
        fromIndex: Int,
        toIndex: Int
    ): Map<Int, List<StudioMeshWarpKeyframe>> {
        if (fromIndex < 0 || toIndex < 0 || fromIndex == toIndex) return keyframes
        return keyframes.mapKeys { (index, _) ->
            when {
                index == fromIndex -> toIndex
                fromIndex < toIndex && index in (fromIndex + 1)..toIndex -> index - 1
                fromIndex > toIndex && index in toIndex until fromIndex -> index + 1
                else -> index
            }
        }
    }

    fun remove(
        keyframes: Map<Int, List<StudioMeshWarpKeyframe>>,
        removedIndex: Int
    ): Map<Int, List<StudioMeshWarpKeyframe>> {
        if (removedIndex < 0) return keyframes
        return buildMap {
            keyframes.forEach { (index, frames) ->
                when {
                    index == removedIndex -> Unit
                    index > removedIndex -> put(index - 1, frames)
                    else -> put(index, frames)
                }
            }
        }
    }

    fun split(
        keyframes: Map<Int, List<StudioMeshWarpKeyframe>>,
        splitIndex: Int,
        splitOffsetMs: Long
    ): Map<Int, List<StudioMeshWarpKeyframe>> {
        if (splitIndex < 0 || splitOffsetMs <= 0L) return keyframes
        return buildMap {
            keyframes.forEach { (index, frames) ->
                when {
                    index < splitIndex -> put(index, frames)
                    index > splitIndex -> put(index + 1, frames)
                    else -> {
                        val first = frames.filter { it.timeMs <= splitOffsetMs }
                        val second = frames.filter { it.timeMs > splitOffsetMs }
                            .map { it.copy(timeMs = it.timeMs - splitOffsetMs) }
                        if (first.isNotEmpty()) put(splitIndex, first)
                        if (second.isNotEmpty()) put(splitIndex + 1, second)
                    }
                }
            }
        }
    }

    fun duplicate(
        keyframes: Map<Int, List<StudioMeshWarpKeyframe>>,
        duplicatedIndex: Int
    ): Map<Int, List<StudioMeshWarpKeyframe>> {
        if (duplicatedIndex < 0) return keyframes
        return buildMap {
            keyframes.forEach { (index, frames) ->
                put(if (index > duplicatedIndex) index + 1 else index, frames)
                if (index == duplicatedIndex) put(duplicatedIndex + 1, frames.map { it.copy() })
            }
        }
    }
}
