package com.happypuppy.meadowminesweeper.sim

import java.time.LocalDate
import java.time.format.DateTimeParseException

enum class BoardPreset(
    val id: String,
    val label: String,
    val cols: Int,
    val rows: Int,
    val bees: Int,
    val isDaily: Boolean,
) {
    SMALL_PATCH("small_patch", "Small Patch", 9, 9, 10, false),
    WILDFLOWER_FIELD("wildflower_field", "Wildflower Field", 12, 16, 30, false),
    GRAND_MEADOW("grand_meadow", "Grand Meadow", 16, 24, 64, false),
    DAILY_MEADOW("daily_meadow", "Daily Meadow", 12, 16, 30, true),
    ;

    companion object {
        fun fromId(id: String?): BoardPreset? = entries.firstOrNull { it.id == id }
    }
}

enum class CellState {
    COVERED,
    REVEALED,
    FLAGGED,
    HONEY_SEALED,
}

enum class FlowerVariant {
    DAISY,
    TULIP,
    LAVENDER,
    BUTTERCUP,
}

enum class GamePhase {
    INTRO,
    READY,
    PLAYING,
    PAUSED,
    VICTORY,
    GAME_OVER,
}

enum class ActionMode {
    REVEAL,
    FLAG,
}

enum class LongPressSpeed(
    val id: String,
    val label: String,
    val durationMs: Int,
) {
    FAST("fast", "Fast (220ms)", 220),
    NORMAL("normal", "Normal (320ms)", 320),
    OFF("off", "Off", 0),
    ;

    companion object {
        fun fromId(id: String?): LongPressSpeed =
            entries.firstOrNull { it.id == id } ?: NORMAL
    }
}

enum class MeadowThemeId(
    val id: String,
    val label: String,
) {
    SUNNY_DAY("sunny", "Sunny Day"),
    TWILIGHT_GARDEN("twilight", "Twilight Garden"),
    ;

    companion object {
        fun fromId(id: String?): MeadowThemeId =
            entries.firstOrNull { it.id == id } ?: SUNNY_DAY
    }
}

enum class HintKind {
    MISPLACED_FLAG,
    SAFE_TO_REVEAL,
    BEE_TO_FLAG,
    FALLBACK_SAFE,
}

enum class MeadowMedal(val label: String) {
    CLEAN_CLEAR("Clean Clear"),
    UNTOUCHED("Untouched"),
    SELF_GUIDED("Self-Guided"),
    PURE_MASTER("Pure Master"),
}

data class BoardCell(
    val x: Int,
    val y: Int,
    val hasBee: Boolean = false,
    val adjacentBees: Int = 0,
    val state: CellState = CellState.COVERED,
    val flowerVariant: FlowerVariant = FlowerVariant.DAISY,
    val revealWaveRing: Int = 0,
    val wokenBee: Boolean = false,
)

data class HintDeduction(
    val x: Int,
    val y: Int,
    val kind: HintKind,
    val message: String,
)

data class GameSettings(
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val theme: MeadowThemeId = MeadowThemeId.SUNNY_DAY,
    val reducedMotion: Boolean = false,
    val longPressSpeed: LongPressSpeed = LongPressSpeed.NORMAL,
    val tapToChordEnabled: Boolean = true,
)

sealed class MeadowEvent {
    data class TileRevealed(
        val x: Int,
        val y: Int,
        val adjacentBees: Int,
        val waveRing: Int,
    ) : MeadowEvent()

    data class CascadeStarted(
        val originX: Int,
        val originY: Int,
        val tileCount: Int,
        val maxRing: Int,
    ) : MeadowEvent()

    data class FlagToggled(
        val x: Int,
        val y: Int,
        val flagged: Boolean,
    ) : MeadowEvent()

    data class FlagProtectedTap(
        val x: Int,
        val y: Int,
    ) : MeadowEvent()

    data class ChordBurst(
        val x: Int,
        val y: Int,
        val revealedCount: Int,
        val maxRing: Int,
    ) : MeadowEvent()

    data class ChordIncomplete(
        val x: Int,
        val y: Int,
    ) : MeadowEvent()

    data class HoneyShieldTriggered(
        val x: Int,
        val y: Int,
    ) : MeadowEvent()

    data class FireflyHintShown(
        val deduction: HintDeduction,
    ) : MeadowEvent()

    data class BeeWoken(
        val x: Int,
        val y: Int,
    ) : MeadowEvent()

    data class BoardWon(
        val elapsedSeconds: Float,
        val isNewBest: Boolean,
        val medals: List<MeadowMedal>,
    ) : MeadowEvent()

    data class PhaseChanged(
        val phase: GamePhase,
    ) : MeadowEvent()
}

/**
 * Deterministic 64-bit PRNG for repeatable board generation across JVM and Android.
 */
class SplitMix64(initialSeed: Long) {
    private var state: Long = if (initialSeed == 0L) 0x9E3779B97F4A7C15UL.toLong() else initialSeed

    fun nextLong(): Long {
        state += -0x61c8864680b583ebL
        var z = state
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
    }

    fun nextInt(bound: Int): Int {
        require(bound > 0) { "bound must be positive" }
        val uBound = bound.toLong()
        while (true) {
            val r = (nextLong() ushr 1)
            val m = r % uBound
            if (r - m + (uBound - 1L) >= 0L) {
                return m.toInt()
            }
        }
    }
}

data class DailyStreakState(
    val lastCompletedDate: String?,
    val streak: Int,
)

object DailySeedHelper {
    private const val FNV_OFFSET_BASIS = -0x340d631b7bdddcdbL
    private const val FNV_PRIME = 0x100000001b3L

    fun seedForDate(dateIso: String): Long {
        var h = FNV_OFFSET_BASIS
        for (i in dateIso.indices) {
            h = h xor dateIso[i].code.toLong()
            h *= FNV_PRIME
        }
        return if (h == 0L) 0x517CC1B727220A95L else h
    }

    fun previousDayIso(dateIso: String): String? =
        parseIsoDate(dateIso)?.minusDays(1)?.toString()

    fun recordDailyWin(current: DailyStreakState, boardDateIso: String): DailyStreakState {
        val prevStreak = current.streak.coerceAtLeast(0)
        val boardDate = parseIsoDate(boardDateIso)
        val lastDate = current.lastCompletedDate?.let(::parseIsoDate)

        if (boardDate == null || lastDate == null) {
            val nextStreak = if (current.lastCompletedDate == boardDateIso) {
                prevStreak.coerceAtLeast(1)
            } else {
                1
            }
            return DailyStreakState(lastCompletedDate = boardDateIso, streak = nextStreak)
        }

        if (boardDate.isBefore(lastDate)) {
            return DailyStreakState(
                lastCompletedDate = current.lastCompletedDate,
                streak = prevStreak.coerceAtLeast(1),
            )
        }
        if (boardDate == lastDate) {
            return DailyStreakState(
                lastCompletedDate = boardDateIso,
                streak = prevStreak.coerceAtLeast(1),
            )
        }
        val nextStreak = if (lastDate == boardDate.minusDays(1)) {
            prevStreak + 1
        } else {
            1
        }
        return DailyStreakState(lastCompletedDate = boardDateIso, streak = nextStreak)
    }

    fun activeDisplayStreak(current: DailyStreakState, todayIso: String): Int {
        if (current.streak <= 0) return 0
        val lastRaw = current.lastCompletedDate?.takeIf { it.isNotBlank() } ?: return 0
        val today = parseIsoDate(todayIso)
        val lastDate = parseIsoDate(lastRaw)
        if (today == null || lastDate == null) {
            return if (lastRaw == todayIso) current.streak else 0
        }
        return if (lastDate == today || lastDate == today.minusDays(1)) current.streak else 0
    }

    private fun parseIsoDate(raw: String): LocalDate? = try {
        LocalDate.parse(raw)
    } catch (_: DateTimeParseException) {
        null
    }
}
