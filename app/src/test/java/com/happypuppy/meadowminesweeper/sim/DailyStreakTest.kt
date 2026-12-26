package com.happypuppy.meadowminesweeper.sim

import org.junit.Assert.assertEquals
import org.junit.Test

class DailyStreakTest {
    @Test
    fun firstDailyWinStartsStreakAtOne() {
        val next = DailySeedHelper.recordDailyWin(
            current = DailyStreakState(lastCompletedDate = null, streak = 0),
            boardDateIso = "2026-12-20",
        )
        assertEquals("2026-12-20", next.lastCompletedDate)
        assertEquals(1, next.streak)
    }

    @Test
    fun consecutiveDayWinIncrementsStreak() {
        val next = DailySeedHelper.recordDailyWin(
            current = DailyStreakState(lastCompletedDate = "2026-12-19", streak = 4),
            boardDateIso = "2026-12-20",
        )
        assertEquals("2026-12-20", next.lastCompletedDate)
        assertEquals(5, next.streak)
    }

    @Test
    fun midnightRolloverResumedYesterdayBoardPreservesAndIncrementsStreak() {
        // Player had streak through 2026-12-19, started 2026-12-20 daily before midnight,
        // and finished it on 2026-12-21 after rollover.
        val afterWin = DailySeedHelper.recordDailyWin(
            current = DailyStreakState(lastCompletedDate = "2026-12-19", streak = 3),
            boardDateIso = "2026-12-20",
        )
        assertEquals("2026-12-20", afterWin.lastCompletedDate)
        assertEquals(4, afterWin.streak)
        // On 2026-12-21 READY screen, streak from 2026-12-20 is still active (yesterday).
        assertEquals(4, DailySeedHelper.activeDisplayStreak(afterWin, todayIso = "2026-12-21"))
    }

    @Test
    fun olderResumedBoardDoesNotRegressLastCompletedDateOrResetStreak() {
        val afterOlder = DailySeedHelper.recordDailyWin(
            current = DailyStreakState(lastCompletedDate = "2026-12-21", streak = 5),
            boardDateIso = "2026-12-19",
        )
        assertEquals("2026-12-21", afterOlder.lastCompletedDate)
        assertEquals(5, afterOlder.streak)
    }

    @Test
    fun replayingSameDailyBoardKeepsStreakStable() {
        val next = DailySeedHelper.recordDailyWin(
            current = DailyStreakState(lastCompletedDate = "2026-12-20", streak = 6),
            boardDateIso = "2026-12-20",
        )
        assertEquals("2026-12-20", next.lastCompletedDate)
        assertEquals(6, next.streak)
    }

    @Test
    fun missedDayResetsNewWinToOneAndExpiredStreakDisplaysZero() {
        val expired = DailyStreakState(lastCompletedDate = "2026-12-18", streak = 7)
        assertEquals(0, DailySeedHelper.activeDisplayStreak(expired, todayIso = "2026-12-20"))
        assertEquals(7, DailySeedHelper.activeDisplayStreak(expired, todayIso = "2026-12-19"))
        assertEquals(7, DailySeedHelper.activeDisplayStreak(expired, todayIso = "2026-12-18"))

        val next = DailySeedHelper.recordDailyWin(expired, boardDateIso = "2026-12-20")
        assertEquals("2026-12-20", next.lastCompletedDate)
        assertEquals(1, next.streak)
    }
}
