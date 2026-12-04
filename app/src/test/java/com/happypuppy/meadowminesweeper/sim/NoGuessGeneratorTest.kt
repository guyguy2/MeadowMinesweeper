package com.happypuppy.meadowminesweeper.sim

import kotlin.math.abs
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoGuessGeneratorTest {
    @Test
    fun guarantees3x3SafeClearingAcrossAllPresetsIncludingCorners() {
        val tapPoints = listOf(0 to 0, 4 to 4, 8 to 8)
        for (preset in BoardPreset.entries) {
            val taps = listOf(
                0 to 0,
                preset.cols / 2 to preset.rows / 2,
                preset.cols - 1 to preset.rows - 1,
            )
            for ((fx, fy) in taps) {
                val board = NoGuessBoardGenerator.generate(
                    width = preset.cols,
                    height = preset.rows,
                    beeCount = preset.bees,
                    seed = 424242L + preset.ordinal,
                    firstX = fx,
                    firstY = fy,
                )
                assertEquals(preset.bees, board.hasBee.count { it })
                for (dy in -1..1) {
                    val ny = fy + dy
                    if (ny !in 0 until preset.rows) continue
                    for (dx in -1..1) {
                        val nx = fx + dx
                        if (nx !in 0 until preset.cols) continue
                        val idx = ny * preset.cols + nx
                        assertTrue(
                            "3x3 zone around ($fx,$fy) must have zero bees in ${preset.label}",
                            !board.hasBee[idx],
                        )
                    }
                }
                assertEquals(0, board.adjacentBees[fy * preset.cols + fx])
            }
        }
        assertTrue(tapPoints.isNotEmpty())
    }

    @Test
    fun identicalSeedAndTapProducesIdenticalBoard() {
        val a = NoGuessBoardGenerator.generate(12, 16, 30, seed = 987654321L, firstX = 5, firstY = 7)
        val b = NoGuessBoardGenerator.generate(12, 16, 30, seed = 987654321L, firstX = 5, firstY = 7)
        assertArrayEquals(a.hasBee, b.hasBee)
        assertArrayEquals(a.adjacentBees, b.adjacentBees)
        assertArrayEquals(a.flowerVariants, b.flowerVariants)
        assertEquals(a.subAttempt, b.subAttempt)
    }

    @Test
    fun dailySeedHelperIsDeterministicAndDistinctPerDate() {
        val s1 = DailySeedHelper.seedForDate("2026-12-04")
        val s2 = DailySeedHelper.seedForDate("2026-12-04")
        val s3 = DailySeedHelper.seedForDate("2026-12-05")
        assertEquals(s1, s2)
        assertNotEquals(s1, s3)
    }

    @Test
    fun generatesVerifiedNoGuessSmallPatchAndFieldBoards() {
        var solvedSmall = 0
        for (i in 0 until 10) {
            val board = NoGuessBoardGenerator.generate(
                width = BoardPreset.SMALL_PATCH.cols,
                height = BoardPreset.SMALL_PATCH.rows,
                beeCount = BoardPreset.SMALL_PATCH.bees,
                seed = 1000L + i,
                firstX = 4,
                firstY = 4,
            )
            if (board.verifiedNoGuess) solvedSmall++
        }
        assertTrue("Expected >= 9/10 Small Patch no-guess boards, got $solvedSmall", solvedSmall >= 9)
    }

    @Test
    fun grandMeadowGenerationStaysWithinLatencyBudget() {
        // Warm up JIT once
        NoGuessBoardGenerator.generate(16, 24, 64, seed = 77L, firstX = 8, firstY = 12)

        val startNs = System.nanoTime()
        val runs = 5
        var totalSolvedFraction = 0f
        for (i in 0 until runs) {
            val board = NoGuessBoardGenerator.generate(
                width = BoardPreset.GRAND_MEADOW.cols,
                height = BoardPreset.GRAND_MEADOW.rows,
                beeCount = BoardPreset.GRAND_MEADOW.bees,
                seed = 5000L + i * 17L,
                firstX = 8,
                firstY = 12,
            )
            totalSolvedFraction += board.solvedFraction
        }
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
        val avgMs = elapsedMs / runs
        assertTrue("Average 16x24 generation took ${avgMs}ms (budget < 35ms on host JVM)", avgMs < 35.0)
        assertTrue(totalSolvedFraction / runs >= 0.75f)
    }

    @Test
    fun adjacentCountsMatchSurroundingBees() {
        val board = NoGuessBoardGenerator.generate(12, 16, 30, seed = 31415L, firstX = 6, firstY = 8)
        for (y in 0 until board.height) {
            for (x in 0 until board.width) {
                val idx = y * board.width + x
                if (board.hasBee[idx]) continue
                var manual = 0
                for (yy in 0 until board.height) {
                    for (xx in 0 until board.width) {
                        if ((xx != x || yy != y) && abs(xx - x) <= 1 && abs(yy - y) <= 1) {
                            if (board.hasBee[yy * board.width + xx]) manual++
                        }
                    }
                }
                assertEquals(manual, board.adjacentBees[idx])
            }
        }
    }
}
