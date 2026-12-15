package com.nearer.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LudoNetworkStatePolicyTest {
    private fun validState(): LudoGameState = LudoEngine.newGame(
        names = mapOf(LudoColor.RED to "You", LudoColor.GREEN to "Friend"),
        playerColors = listOf(LudoColor.RED, LudoColor.GREEN)
    )

    @Test fun acceptsNormalTwoToFourPlayerNetworkSnapshots() {
        for (count in 2..4) {
            val colors = LudoColor.entries.take(count)
            val state = LudoEngine.newGame(
                names = colors.associateWith { it.name },
                playerColors = colors
            )
            assertTrue(LudoNetworkStatePolicy.isValid(state))
        }
    }

    @Test fun acceptsAValidSixRollAndItsBonusRollState() {
        val rolled = LudoEngine.rollDice(validState(), 6)
        assertTrue(LudoNetworkStatePolicy.isValid(rolled))
        val bonusRollReady = LudoEngine.moveToken(rolled, 0).state
        assertTrue(bonusRollReady.diceValue == null)
        assertTrue(bonusRollReady.consecutiveSixes == 1)
        assertTrue(LudoNetworkStatePolicy.isValid(bonusRollReady))
    }

    @Test fun rejectsWrongPlayerCountDuplicateColorsAndInvalidTurn() {
        val valid = validState()
        assertFalse(LudoNetworkStatePolicy.isValid(valid.copy(players = valid.players.take(1))))
        assertFalse(LudoNetworkStatePolicy.isValid(valid.copy(players = listOf(valid.players[0], valid.players[0]))))
        assertFalse(LudoNetworkStatePolicy.isValid(valid.copy(currentPlayerIndex = 2)))
        assertFalse(LudoNetworkStatePolicy.isValid(valid.copy(turnNumber = 0)))
    }

    @Test fun rejectsInvalidDiceAndSixCounterCombinations() {
        val valid = validState()
        assertFalse(LudoNetworkStatePolicy.isValid(valid.copy(diceValue = 0)))
        assertFalse(LudoNetworkStatePolicy.isValid(valid.copy(diceValue = 6, consecutiveSixes = 0)))
        assertFalse(LudoNetworkStatePolicy.isValid(valid.copy(diceValue = 3, consecutiveSixes = 1)))
        assertFalse(LudoNetworkStatePolicy.isValid(valid.copy(consecutiveSixes = 4)))
        assertFalse(LudoNetworkStatePolicy.isValid(valid.copy(consecutiveSixes = 3)))
    }

    @Test fun rejectsIncompleteOrImpossibleWinnerSnapshots() {
        val valid = validState()
        assertFalse(LudoNetworkStatePolicy.isValid(valid.copy(winner = LudoColor.RED)))
        val finished = valid.players.mapIndexed { index, player ->
            if (index == 0) player.copy(tokens = List(4) { LudoToken(57) }) else player
        }
        assertTrue(LudoNetworkStatePolicy.isValid(valid.copy(players = finished, winner = LudoColor.RED)))
        assertFalse(LudoNetworkStatePolicy.isValid(valid.copy(players = finished)))
        assertFalse(LudoNetworkStatePolicy.isValid(valid.copy(
            players = finished.map { player ->
                if (player.color == LudoColor.GREEN) player.copy(tokens = List(4) { LudoToken(57) }) else player
            },
            winner = LudoColor.RED
        )))
    }

    @Test fun snapshotCannotReassignAnExistingPlayersSeat() {
        val valid = validState()
        assertTrue(LudoNetworkStatePolicy.canApplySnapshot(valid, LudoColor.GREEN, LudoColor.GREEN))
        assertFalse(LudoNetworkStatePolicy.canApplySnapshot(valid, LudoColor.GREEN, LudoColor.RED))
        assertFalse(LudoNetworkStatePolicy.canApplySnapshot(valid, LudoColor.GREEN, LudoColor.BLUE))
    }

    @Test fun snapshotCannotRestoreASeatThatIsNotInTheRoster() {
        val valid = validState()
        assertFalse(LudoNetworkStatePolicy.canApplySnapshot(valid, LudoColor.BLUE, LudoColor.BLUE))
    }

    @Test fun rejectsBlankPlayerNames() {
        val valid = validState()
        val players = valid.players.toMutableList()
        players[1] = players[1].copy(name = " ")
        assertFalse(LudoNetworkStatePolicy.isValid(valid.copy(players = players)))
    }
}
