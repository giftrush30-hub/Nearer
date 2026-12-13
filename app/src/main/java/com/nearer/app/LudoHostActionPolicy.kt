package com.nearer.app

/**
 * Checks a remote player's action against the host's latest authoritative turn.
 * Revision matching prevents delayed or repeated packets from applying twice.
 */
internal object LudoHostActionPolicy {
    fun canApply(
        state: LudoGameState,
        senderColor: LudoColor,
        packetRevision: Long,
        currentRevision: Long,
        action: String,
        token: Int
    ): Boolean {
        if (packetRevision < 0L || packetRevision != currentRevision) return false
        if (state.isFinished || state.currentPlayer.color != senderColor) return false

        return when (action) {
            "roll" -> state.diceValue == null && token == -1
            "move" -> token in LudoEngine.legalMoves(state)
            "pass" -> state.diceValue != null && token == -1 && LudoEngine.legalMoves(state).isEmpty()
            else -> false
        }
    }
}
