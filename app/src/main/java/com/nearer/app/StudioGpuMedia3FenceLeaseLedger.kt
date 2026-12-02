package com.nearer.app

/**
 * Tracks how many outstanding GPU output fences may still sample each retained input texture.
 *
 * A secondary video frame can be selected for more than one primary output frame. Its producer
 * slot is safe to return only after every output fence that sampled it has completed.
 *
 * All methods are expected to be called by the compositor's serialized GL executor.
 */
internal class StudioGpuMedia3FenceLeaseLedger {
    private val outstandingUses = linkedMapOf<Long, Int>()

    fun retain(textureTokens: List<Long>) {
        require(textureTokens.isNotEmpty()) { "At least one texture token is required." }
        require(textureTokens.distinct().size == textureTokens.size) {
            "Texture tokens must be unique within one output fence."
        }
        require(textureTokens.all { it > 0L }) { "Texture tokens must be positive." }
        textureTokens.forEach { token ->
            val current = outstandingUses[token] ?: 0
            check(current < Int.MAX_VALUE) { "Texture token $token has too many outstanding GPU reads." }
        }
        textureTokens.forEach { token -> outstandingUses[token] = (outstandingUses[token] ?: 0) + 1 }
    }

    /** Completes one output fence and returns only tokens whose final GPU read has completed. */
    fun complete(textureTokens: List<Long>): List<Long> {
        require(textureTokens.distinct().size == textureTokens.size) {
            "Texture tokens must be unique within one output fence."
        }
        textureTokens.forEach { token ->
            check((outstandingUses[token] ?: 0) > 0) {
                "Texture token $token has no outstanding GPU read to complete."
            }
        }
        val nowSafe = mutableListOf<Long>()
        textureTokens.forEach { token ->
            val remaining = outstandingUses.getValue(token) - 1
            if (remaining == 0) {
                outstandingUses.remove(token)
                nowSafe += token
            } else {
                outstandingUses[token] = remaining
            }
        }
        return nowSafe
    }

    fun outstandingUseCount(textureToken: Long): Int = outstandingUses[textureToken] ?: 0

    /** Used only after glFinish during teardown, when all outstanding reads are complete. */
    fun drainAll(): List<Long> = outstandingUses.keys.toList().also { outstandingUses.clear() }
}
