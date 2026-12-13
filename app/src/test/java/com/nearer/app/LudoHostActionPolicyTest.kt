package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LudoHostActionPolicyTest {
    private fun state() = LudoEngine.newGame(
        names = mapOf(LudoColor.RED to "Host", LudoColor.GREEN to "Guest"),
        playerColors = listOf(LudoColor.RED, LudoColor.GREEN)
    )

    @Test fun acceptsOnlyTheCurrentPlayersFreshRoll() {
        val game = state()
        assertTrue(LudoHostActionPolicy.canApply(game, LudoColor.RED, 4L, 4L, "roll", -1))
        assertFalse(LudoHostActionPolicy.canApply(game, LudoColor.GREEN, 4L, 4L, "roll", -1))
        assertFalse(LudoHostActionPolicy.canApply(game, LudoColor.RED, 3L, 4L, "roll", -1))
        assertFalse(LudoHostActionPolicy.canApply(game, LudoColor.RED, 5L, 4L, "roll", -1))
    }

    @Test fun rejectsDuplicateOrDelayedActionsAfterTheRevisionChanges() {
        val game = LudoEngine.rollDice(state(), 6)
        assertTrue(LudoHostActionPolicy.canApply(game, LudoColor.RED, 8L, 8L, "move", 0))
        assertFalse(LudoHostActionPolicy.canApply(game, LudoColor.RED, 7L, 8L, "move", 0))
        assertFalse(LudoHostActionPolicy.canApply(game, LudoColor.RED, 8L, 9L, "move", 0))
    }

    @Test fun rejectsActionsFromWrongPlayersAndUnknownActionTypes() {
        val game = LudoEngine.rollDice(state(), 6)
        assertFalse(LudoHostActionPolicy.canApply(game, LudoColor.GREEN, 2L, 2L, "move", 0))
        assertFalse(LudoHostActionPolicy.canApply(game, LudoColor.RED, 2L, 2L, "teleport", 0))
    }

    @Test fun validatesMoveAndPassAgainstTheActualBoard() {
        val game = LudoEngine.rollDice(state(), 2)
        assertFalse(LudoHostActionPolicy.canApply(game, LudoColor.RED, 1L, 1L, "move", 0))
        assertTrue(LudoHostActionPolicy.canApply(game, LudoColor.RED, 1L, 1L, "pass", -1))
        assertFalse(LudoHostActionPolicy.canApply(game, LudoColor.RED, 1L, 1L, "pass", 0))
    }

    @Test fun rejectsActionsAfterTheMatchHasFinished() {
        val game = state()
        val finishedPlayers = game.players.map { player ->
            if (player.color == LudoColor.RED) player.copy(tokens = List(4) { LudoToken(57) }) else player
        }
        val finished = game.copy(players = finishedPlayers, winner = LudoColor.RED)
        assertFalse(LudoHostActionPolicy.canApply(finished, LudoColor.RED, 1L, 1L, "roll", -1))
    }
}
