package com.nearer.app

/**
 * Rejects malformed or impossible state snapshots received from nearby Ludo peers.
 * The host remains authoritative; this policy only decides whether a snapshot is
 * structurally and logically safe to display.
 */
internal object LudoNetworkStatePolicy {
    /** A reconnect snapshot may restore state, but it must never reassign this phone's seat. */
    fun canApplySnapshot(state: LudoGameState, expectedLocalColor: LudoColor, assignedLocalColor: LudoColor): Boolean =
        expectedLocalColor == assignedLocalColor && state.players.any { it.color == assignedLocalColor }

    fun isValid(state: LudoGameState): Boolean {
        val players = state.players
        if (players.size !in 2..4) return false
        if (players.map { it.color }.distinct().size != players.size) return false
        if (state.currentPlayerIndex !in players.indices) return false
        if (state.turnNumber < 1L || state.consecutiveSixes !in 0..3) return false
        if (state.diceValue != null && state.diceValue !in 1..6) return false
        if (state.diceValue == 6 && state.consecutiveSixes !in 1..3) return false
        if (state.diceValue != null && state.diceValue != 6 && state.consecutiveSixes != 0) return false
        if (state.diceValue == null && state.consecutiveSixes == 3) return false
        // A six grants another roll, so the die is cleared while the six counter remains.

        if (players.any { player ->
                player.name.isBlank() || player.name.length > 20 || player.tokens.size != 4
            }) return false

        val completedPlayers = players.filter { player -> player.tokens.all(LudoToken::isFinished) }
        return when (val winner = state.winner) {
            null -> completedPlayers.isEmpty()
            else -> state.diceValue == null &&
                completedPlayers.size == 1 &&
                completedPlayers.single().color == winner
        }
    }
}
