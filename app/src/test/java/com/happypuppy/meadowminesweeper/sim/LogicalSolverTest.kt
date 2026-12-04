package com.happypuppy.meadowminesweeper.sim

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicalSolverTest {
    private fun boardFromBees(width: Int, height: Int, bees: Set<Pair<Int, Int>>): Pair<BooleanArray, IntArray> {
        val total = width * height
        val hasBee = BooleanArray(total)
        for ((bx, by) in bees) {
            hasBee[by * width + bx] = true
        }
        val adj = IntArray(total)
        NoGuessBoardGenerator.computeAdjacency(width, height, hasBee, adj)
        return hasBee to adj
    }

    @Test
    fun solvesSingleCellBoardWithoutGuessing() {
        // 4x4 with 1 bee at (3,3) and first tap at (0,0)
        val (bees, adj) = boardFromBees(4, 4, setOf(3 to 3))
        val report = LogicalSolver.evaluate(4, 4, bees, adj, 0, 0)
        assertTrue(report.solvableWithoutGuessing)
        assertEquals(15, report.revealedCount)
        assertEquals(15, report.totalSafeCount)
    }

    @Test
    fun solvesCoupled121PatternWithoutGuessing() {
        // Row 0..2 safe, bees at (0,3) and (2,3) creating a classic 1-2-1 frontier on row 2
        // Board 3x4, first tap (1,0)
        val (bees, adj) = boardFromBees(3, 4, setOf(0 to 3, 2 to 3))
        val report = LogicalSolver.evaluate(3, 4, bees, adj, 1, 0)
        assertTrue("Expected 1-2-1 coupled pattern to be solvable without guessing", report.solvableWithoutGuessing)
        assertEquals(10, report.revealedCount)
    }

    @Test
    fun detectsUnambiguousGuessRequiredWhenAmbiguous5050() {
        // 3x3 with bees at (0,2) and (1,2) vs safe (2,2)? No, let's build an exact 50/50 box at bottom:
        // 4x4, bees at (2,3) and (3,2) vs (2,2) and (3,3) surrounded by clues that can't separate
        // Simplest 50/50: 4x3, bees at (0,0)? Start at (0,1). Put bees at (3,0) and (3,2)? No:
        // Wait: 2x3 where row 0 is (0,0)=safe, (1,0)=safe; row 2 has bee at (0,2) and safe at (1,2),
        // and row 1 is (0,1)=1, (1,1)=1 -> symmetric 50/50!
        val (bees, adj) = boardFromBees(2, 3, setOf(0 to 2))
        val report = LogicalSolver.evaluate(2, 3, bees, adj, 0, 0)
        assertTrue(!report.solvableWithoutGuessing)
    }

    @Test
    fun hintPrioritizesMisplacedFlagBeforeLogic() {
        val cells = listOf(
            BoardCell(0, 0, hasBee = false, adjacentBees = 1, state = CellState.REVEALED),
            BoardCell(1, 0, hasBee = false, adjacentBees = 1, state = CellState.FLAGGED),
            BoardCell(0, 1, hasBee = true, adjacentBees = 0, state = CellState.COVERED),
            BoardCell(1, 1, hasBee = false, adjacentBees = 1, state = CellState.COVERED),
        )
        val hint = LogicalSolver.findNextDeduction(2, 2, cells)
        assertNotNull(hint)
        assertEquals(HintKind.MISPLACED_FLAG, hint!!.kind)
        assertEquals(1, hint.x)
        assertEquals(0, hint.y)
    }

    @Test
    fun hintFindsSingleCellSafeMoveAndBeeMove() {
        // Revealed (0,0)=1 with adjacent (1,0) already flagged -> (0,1) and (1,1) are safe
        val safeCells = listOf(
            BoardCell(0, 0, hasBee = false, adjacentBees = 1, state = CellState.REVEALED),
            BoardCell(1, 0, hasBee = true, adjacentBees = 0, state = CellState.FLAGGED),
            BoardCell(0, 1, hasBee = false, adjacentBees = 1, state = CellState.COVERED),
            BoardCell(1, 1, hasBee = false, adjacentBees = 1, state = CellState.COVERED),
        )
        val safeHint = LogicalSolver.findNextDeduction(2, 2, safeCells)
        assertNotNull(safeHint)
        assertEquals(HintKind.SAFE_TO_REVEAL, safeHint!!.kind)

        // Revealed (0,0)=1 with only (1,0) covered -> (1,0) is bee
        val beeCells = listOf(
            BoardCell(0, 0, hasBee = false, adjacentBees = 1, state = CellState.REVEALED),
            BoardCell(1, 0, hasBee = true, adjacentBees = 0, state = CellState.COVERED),
            BoardCell(0, 1, hasBee = false, adjacentBees = 1, state = CellState.REVEALED),
            BoardCell(1, 1, hasBee = false, adjacentBees = 1, state = CellState.REVEALED),
        )
        val beeHint = LogicalSolver.findNextDeduction(2, 2, beeCells)
        assertNotNull(beeHint)
        assertEquals(HintKind.BEE_TO_FLAG, beeHint!!.kind)
        assertEquals(1, beeHint.x)
        assertEquals(0, beeHint.y)
    }

    @Test
    fun hintFindsCoupledPairDeduction() {
        // 3x2 board: top row revealed (0,0)=1, (1,0)=2, (2,0)=1; bottom row covered with bees at (0,1) and (2,1)
        // Wait: (0,0)=1 sees (0,1),(1,1); (1,0)=2 sees (0,1),(1,1),(2,1) -> (2,1) is bee!
        // And (2,0)=1 sees (1,1),(2,1) -> if (0,0)=1 & (1,0)=2, diff (2,1) must be bee.
        val cells = listOf(
            BoardCell(0, 0, hasBee = false, adjacentBees = 1, state = CellState.REVEALED),
            BoardCell(1, 0, hasBee = false, adjacentBees = 2, state = CellState.REVEALED),
            BoardCell(2, 0, hasBee = false, adjacentBees = 1, state = CellState.REVEALED),
            BoardCell(0, 1, hasBee = true, adjacentBees = 0, state = CellState.COVERED),
            BoardCell(1, 1, hasBee = false, adjacentBees = 2, state = CellState.COVERED),
            BoardCell(2, 1, hasBee = true, adjacentBees = 0, state = CellState.COVERED),
        )
        val hint = LogicalSolver.findNextDeduction(3, 2, cells)
        assertNotNull(hint)
        assertEquals(HintKind.BEE_TO_FLAG, hint!!.kind)
        assertTrue(hint.x == 0 || hint.x == 2)
        assertEquals(1, hint.y)
    }
}
