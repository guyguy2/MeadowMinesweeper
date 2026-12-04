package com.happypuppy.meadowminesweeper.sim

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MeadowSaveCodecTest {
    @Test
    fun roundTripPreservesActiveBoardSnapshot() {
        val sim = MeadowSimulation()
        sim.startNewBoard(
            preset = BoardPreset.DAILY_MEADOW,
            cozyMode = true,
            seed = DailySeedHelper.seedForDate("2026-12-04"),
            dailyDate = "2026-12-04",
        )
        sim.reveal(6, 8)
        sim.step(0.04f)
        val covered = sim.cells.first { it.state == CellState.COVERED }
        sim.toggleFlag(covered.x, covered.y)

        val snap = sim.toSnapshot()
        assertNotNull(snap)
        val encoded = MeadowSaveCodec.encode(snap!!)
        val decoded = MeadowSaveCodec.decode(encoded)

        assertNotNull(decoded)
        assertEquals(snap.preset, decoded!!.preset)
        assertEquals(snap.cozyMode, decoded.cozyMode)
        assertEquals(snap.seed, decoded.seed)
        assertEquals("2026-12-04", decoded.dailyDate)
        assertEquals(snap.width, decoded.width)
        assertEquals(snap.height, decoded.height)
        assertEquals(snap.elapsedSeconds, decoded.elapsedSeconds, 0.002f)
        assertArrayEquals(snap.hasBee, decoded.hasBee)
        assertArrayEquals(snap.states, decoded.states)
        assertArrayEquals(snap.flowers, decoded.flowers)

        val restored = MeadowSimulation()
        restored.restoreFromSnapshot(decoded)
        assertEquals(sim.beesRemaining, restored.beesRemaining)
        assertEquals(sim.revealedSafeCount, restored.revealedSafeCount)
    }

    @Test
    fun rejectsMalformedOrEmptyStringsSafely() {
        assertNull(MeadowSaveCodec.decode(null))
        assertNull(MeadowSaveCodec.decode(""))
        assertNull(MeadowSaveCodec.decode("corrupted|data"))
        assertNull(MeadowSaveCodec.decode("MS2|small_patch|1|10|-|9|9|10|1|1|1000|1|1|0|0|0:C:0"))
    }

    @Test
    fun rejectsDimensionAndGridLengthMismatches() {
        val sim = MeadowSimulation()
        sim.startNewBoard(BoardPreset.SMALL_PATCH, cozyMode = true, seed = 55L)
        sim.reveal(4, 4)
        val valid = MeadowSaveCodec.encode(sim.toSnapshot()!!)
        val truncated = valid.dropLast(5)
        assertNull(MeadowSaveCodec.decode(truncated))

        val badWidth = valid.replace("|9|9|", "|99|9|")
        assertNull(MeadowSaveCodec.decode(badWidth))
    }

    @Test
    fun rejectsInvalidCellStateCharacters() {
        val sim = MeadowSimulation()
        sim.startNewBoard(BoardPreset.SMALL_PATCH, cozyMode = true, seed = 77L)
        sim.reveal(4, 4)
        val valid = MeadowSaveCodec.encode(sim.toSnapshot()!!)
        val parts = valid.split('|').toMutableList()
        val grid = parts[15].split(':').toMutableList()
        grid[1] = "Z" + grid[1].drop(1)
        parts[15] = grid.joinToString(":")
        assertNull(MeadowSaveCodec.decode(parts.joinToString("|")))
    }

    @Test
    fun toSnapshotReturnsNullBeforeFirstRevealOrAfterGameOver() {
        val sim = MeadowSimulation()
        sim.startNewBoard(BoardPreset.SMALL_PATCH, cozyMode = false, seed = 88L)
        assertNull(sim.toSnapshot())

        sim.reveal(4, 4)
        assertNotNull(sim.toSnapshot())

        val bee = sim.cells.first { it.hasBee }
        sim.reveal(bee.x, bee.y)
        assertEquals(GamePhase.GAME_OVER, sim.phase)
        assertNull(sim.toSnapshot())
    }
}
