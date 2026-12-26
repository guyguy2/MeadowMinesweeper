package com.happypuppy.meadowminesweeper.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeadowSimulationTest {
    private fun findFirstBee(sim: MeadowSimulation): BoardCell =
        sim.cells.first { it.hasBee && it.state == CellState.COVERED }

    private fun findAllSafeExceptOne(sim: MeadowSimulation): List<BoardCell> =
        sim.cells.filter { !it.hasBee && it.state == CellState.COVERED }

    @Test
    fun deferredGenerationGuaranteesFirstTapCascadeWithWaveRings() {
        val sim = MeadowSimulation()
        sim.startNewBoard(BoardPreset.SMALL_PATCH, cozyMode = true, seed = 101L)
        assertFalse(sim.boardGenerated)
        assertFalse(sim.hasStarted)

        // Stepping before first tap must keep timer at 0
        sim.step(0.05f)
        assertEquals(0f, sim.elapsedSeconds, 0.0001f)

        assertTrue(sim.reveal(4, 4))
        assertTrue(sim.boardGenerated)
        assertTrue(sim.hasStarted)
        assertTrue(sim.revealedSafeCount >= 9)

        val events = sim.drainEvents()
        val cascade = events.filterIsInstance<MeadowEvent.CascadeStarted>().firstOrNull()
        assertNotNull(cascade)
        assertTrue(cascade!!.maxRing >= 1)
        assertEquals(0, sim.cellAt(4, 4)!!.revealWaveRing)
    }

    @Test
    fun flagToggleIsStrictlyTwoStateAndUpdatesBeesRemaining() {
        val sim = MeadowSimulation()
        sim.startNewBoard(BoardPreset.SMALL_PATCH, cozyMode = true, seed = 202L)
        assertEquals(10, sim.beesRemaining)

        assertTrue(sim.toggleFlag(0, 0))
        assertEquals(CellState.FLAGGED, sim.cellAt(0, 0)!!.state)
        assertEquals(9, sim.beesRemaining)

        assertTrue(sim.toggleFlag(0, 0))
        assertEquals(CellState.COVERED, sim.cellAt(0, 0)!!.state)
        assertEquals(10, sim.beesRemaining)
    }

    @Test
    fun flaggedTileIsProtectedAgainstTapInRevealMode() {
        val sim = MeadowSimulation()
        sim.startNewBoard(BoardPreset.SMALL_PATCH, cozyMode = true, seed = 303L)
        sim.reveal(4, 4)
        val covered = sim.cells.first { it.state == CellState.COVERED }
        sim.toggleFlag(covered.x, covered.y)
        sim.drainEvents()

        sim.setActionMode(ActionMode.REVEAL)
        assertFalse(sim.tapCell(covered.x, covered.y))
        assertEquals(CellState.FLAGGED, sim.cellAt(covered.x, covered.y)!!.state)
        assertTrue(sim.drainEvents().any { it is MeadowEvent.FlagProtectedTap })
    }

    @Test
    fun honeyShieldSavesOneWokenBeeAndCountsAsMarked() {
        val sim = MeadowSimulation()
        sim.startNewBoard(BoardPreset.SMALL_PATCH, cozyMode = true, seed = 404L)
        sim.reveal(4, 4)
        sim.drainEvents()

        val bee1 = findFirstBee(sim)
        assertEquals(1, sim.honeyShieldsRemaining)
        assertTrue(sim.reveal(bee1.x, bee1.y))
        assertEquals(GamePhase.PLAYING, sim.phase)
        assertEquals(0, sim.honeyShieldsRemaining)
        assertEquals(1, sim.honeyShieldsUsed)
        assertEquals(CellState.HONEY_SEALED, sim.cellAt(bee1.x, bee1.y)!!.state)
        assertEquals(9, sim.beesRemaining)
        assertTrue(sim.drainEvents().any { it is MeadowEvent.HoneyShieldTriggered })

        // Second bee tap ends the game
        val bee2 = findFirstBee(sim)
        assertTrue(sim.reveal(bee2.x, bee2.y))
        assertEquals(GamePhase.GAME_OVER, sim.phase)
        assertTrue(sim.cellAt(bee2.x, bee2.y)!!.wokenBee)
    }

    @Test
    fun pureModeDisablesHoneyShieldAndFireflyHint() {
        val sim = MeadowSimulation()
        sim.startNewBoard(BoardPreset.SMALL_PATCH, cozyMode = false, seed = 505L)
        assertEquals(0, sim.honeyShieldsRemaining)
        assertEquals(0, sim.hintsRemaining)
        sim.reveal(4, 4)
        assertNull(sim.useHint())

        val bee = findFirstBee(sim)
        assertTrue(sim.reveal(bee.x, bee.y))
        assertEquals(GamePhase.GAME_OVER, sim.phase)
    }

    @Test
    fun tapToChordBurstAndIncompleteNudge() {
        val sim = MeadowSimulation()
        sim.startNewBoard(BoardPreset.SMALL_PATCH, cozyMode = true, seed = 606L)
        sim.reveal(4, 4)

        val numberCell = sim.cells.first { it.state == CellState.REVEALED && it.adjacentBees > 0 }
        // Incomplete chord (no neighbors flagged yet)
        assertFalse(sim.chord(numberCell.x, numberCell.y))
        assertTrue(sim.drainEvents().any { it is MeadowEvent.ChordIncomplete })

        // Flag exact bee neighbors around numberCell
        for (dy in -1..1) {
            for (dx in -1..1) {
                if (dx == 0 && dy == 0) continue
                val n = sim.cellAt(numberCell.x + dx, numberCell.y + dy) ?: continue
                if (n.hasBee && n.state == CellState.COVERED) {
                    sim.toggleFlag(n.x, n.y)
                }
            }
        }
        val hasCoveredSafeNeighbor = (-1..1).any { dy ->
            (-1..1).any { dx ->
                val n = sim.cellAt(numberCell.x + dx, numberCell.y + dy)
                n != null && !n.hasBee && n.state == CellState.COVERED
            }
        }
        if (hasCoveredSafeNeighbor) {
            assertTrue(sim.chord(numberCell.x, numberCell.y))
            assertTrue(sim.drainEvents().any { it is MeadowEvent.ChordBurst })
        }
    }

    @Test
    fun chordWithMisplacedFlagTriggersHoneyShieldOrGameOver() {
        val sim = MeadowSimulation()
        sim.startNewBoard(BoardPreset.SMALL_PATCH, cozyMode = false, seed = 707L)
        sim.reveal(4, 4)

        // Find a revealed number cell with adjacentBees == 1 that has an unflagged safe neighbor and an unflagged bee neighbor
        val target = sim.cells.first { c ->
            if (c.state != CellState.REVEALED || c.adjacentBees != 1) return@first false
            var safeCovered = false
            var beeCovered = false
            for (dy in -1..1) {
                for (dx in -1..1) {
                    val n = sim.cellAt(c.x + dx, c.y + dy) ?: continue
                    if (n.state == CellState.COVERED && !n.hasBee) safeCovered = true
                    if (n.state == CellState.COVERED && n.hasBee) beeCovered = true
                }
            }
            safeCovered && beeCovered
        }
        val wrongTile = (-1..1).flatMap { dy -> (-1..1).map { dx -> sim.cellAt(target.x + dx, target.y + dy) } }
            .first { it != null && !it.hasBee && it.state == CellState.COVERED }!!
        sim.toggleFlag(wrongTile.x, wrongTile.y)
        sim.chord(target.x, target.y)
        assertEquals(GamePhase.GAME_OVER, sim.phase)
    }

    @Test
    fun fireflyHintDetectsDeductionAndDecrementsHintsRemaining() {
        val sim = MeadowSimulation()
        sim.startNewBoard(BoardPreset.SMALL_PATCH, cozyMode = true, seed = 808L)
        sim.reveal(4, 4)
        sim.drainEvents()

        val hint = sim.useHint()
        assertNotNull(hint)
        assertEquals(0, sim.hintsRemaining)
        assertEquals(1, sim.hintsUsed)
        assertEquals(hint, sim.activeHint)
        assertTrue(sim.drainEvents().any { it is MeadowEvent.FireflyHintShown })
        assertNull(sim.useHint())
    }

    @Test
    fun victoryAutoFlagsRemainingBeesAndAwardsMedals() {
        val sim = MeadowSimulation()
        sim.startNewBoard(BoardPreset.SMALL_PATCH, cozyMode = true, seed = 909L)
        sim.reveal(4, 4)

        val remainingSafe = findAllSafeExceptOne(sim)
        for (c in remainingSafe) {
            if (sim.cellAt(c.x, c.y)!!.state == CellState.COVERED) {
                sim.reveal(c.x, c.y)
            }
        }
        assertEquals(GamePhase.VICTORY, sim.phase)
        assertEquals(0, sim.beesRemaining)
        assertTrue(sim.cells.filter { it.hasBee }.all { it.state == CellState.FLAGGED })
        assertTrue(sim.lastEarnedMedals.containsAll(listOf(MeadowMedal.CLEAN_CLEAR, MeadowMedal.UNTOUCHED, MeadowMedal.SELF_GUIDED)))
    }

    @Test
    fun pureModeVictoryAwardsPureMasterMedal() {
        val sim = MeadowSimulation()
        sim.startNewBoard(BoardPreset.SMALL_PATCH, cozyMode = false, seed = 910L)
        sim.reveal(4, 4)
        for (c in findAllSafeExceptOne(sim)) {
            if (sim.cellAt(c.x, c.y)!!.state == CellState.COVERED) {
                sim.reveal(c.x, c.y)
            }
        }
        assertEquals(GamePhase.VICTORY, sim.phase)
        assertTrue(sim.lastEarnedMedals.contains(MeadowMedal.PURE_MASTER))
        assertFalse(sim.lastEarnedMedals.contains(MeadowMedal.UNTOUCHED))
    }

    @Test
    fun timerClampsDeltaAndFreezesWhenPaused() {
        val sim = MeadowSimulation()
        sim.startNewBoard(BoardPreset.SMALL_PATCH, cozyMode = true, seed = 111L)
        sim.reveal(4, 4)

        sim.step(0.5f) // clamped to 0.05f
        assertEquals(0.05f, sim.elapsedSeconds, 0.0001f)

        sim.pauseGame()
        assertEquals(GamePhase.PAUSED, sim.phase)
        sim.step(0.05f)
        assertEquals(0.05f, sim.elapsedSeconds, 0.0001f)

        sim.resumeGame()
        assertEquals(GamePhase.PLAYING, sim.phase)
        sim.step(0.02f)
        assertEquals(0.07f, sim.elapsedSeconds, 0.0001f)
    }

    @Test
    fun preFirstTapHintDoesNotConsumeHintQuota() {
        val sim = MeadowSimulation()
        sim.startNewBoard(BoardPreset.SMALL_PATCH, cozyMode = true, seed = 121L)
        val hint = sim.useHint()
        assertNotNull(hint)
        assertEquals(1, sim.hintsRemaining)
        assertEquals(0, sim.hintsUsed)
    }

    @Test
    fun honeySealedCellSatisfiesChordAdjacencyCount() {
        val sim = MeadowSimulation()
        sim.startNewBoard(BoardPreset.SMALL_PATCH, cozyMode = true, seed = 131L)
        sim.reveal(4, 4)

        // Find a revealed 1-clue with a covered bee neighbor and a covered safe neighbor
        val clue = sim.cells.firstOrNull { c ->
            if (c.state != CellState.REVEALED || c.adjacentBees != 1) return@firstOrNull false
            var beeN = false
            var safeN = false
            for (dy in -1..1) {
                for (dx in -1..1) {
                    val n = sim.cellAt(c.x + dx, c.y + dy) ?: continue
                    if (n.state == CellState.COVERED && n.hasBee) beeN = true
                    if (n.state == CellState.COVERED && !n.hasBee) safeN = true
                }
            }
            beeN && safeN
        }
        assertNotNull(clue)
        val bee = (-1..1).flatMap { dy -> (-1..1).map { dx -> sim.cellAt(clue!!.x + dx, clue.y + dy) } }
            .first { it != null && it.hasBee && it.state == CellState.COVERED }!!

        sim.reveal(bee.x, bee.y) // Honey Shield seals bee
        assertEquals(CellState.HONEY_SEALED, sim.cellAt(bee.x, bee.y)!!.state)
        assertTrue(sim.chord(clue!!.x, clue.y))
    }

    @Test
    fun preFirstTapHintIsClearedWhenPlayerRevealsDifferentCell() {
        val sim = MeadowSimulation()
        sim.startNewBoard(BoardPreset.SMALL_PATCH, cozyMode = true, seed = 141L)
        val starter = sim.useHint()
        assertNotNull(starter)
        assertEquals(sim.width / 2, starter!!.x)
        assertEquals(sim.height / 2, starter.y)

        assertTrue(sim.reveal(0, 0))
        assertNull("Pre-first-tap starter hint must clear after first reveal at a different tile", sim.activeHint)
    }

    @Test
    fun zeroCascadeClearsActiveHintOnCascadedCell() {
        val sim = MeadowSimulation()
        // Find a board where after first tap, there is a covered 0-cell adjacent to another covered safe cell
        var verified = false
        for (seed in 150L..250L) {
            sim.startNewBoard(BoardPreset.SMALL_PATCH, cozyMode = true, seed = seed)
            sim.reveal(0, 0)
            val deduction = sim.useHint() ?: continue
            if (deduction.kind != HintKind.SAFE_TO_REVEAL && deduction.kind != HintKind.FALLBACK_SAFE) continue
            // Look for a covered 0-adjacent cell that is a neighbor of the hinted cell
            val zeroNeighbor = (-1..1).flatMap { dy ->
                (-1..1).mapNotNull { dx ->
                    if (dx == 0 && dy == 0) null else sim.cellAt(deduction.x + dx, deduction.y + dy)
                }
            }.firstOrNull { !it.hasBee && it.state == CellState.COVERED && it.adjacentBees == 0 }
                ?: continue

            assertTrue(sim.reveal(zeroNeighbor.x, zeroNeighbor.y))
            assertEquals(CellState.REVEALED, sim.cellAt(deduction.x, deduction.y)!!.state)
            assertNull("Active hint must clear when revealed indirectly via zero-cascade", sim.activeHint)
            verified = true
            break
        }
        assertTrue("Expected to find a seed with a zero-cascade reaching the hinted cell", verified)
    }
}
