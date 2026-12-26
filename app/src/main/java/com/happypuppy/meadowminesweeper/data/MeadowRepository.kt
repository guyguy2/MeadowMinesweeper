package com.happypuppy.meadowminesweeper.data

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Preferences
import com.happypuppy.meadowminesweeper.sim.BoardPreset
import com.happypuppy.meadowminesweeper.sim.DailySeedHelper
import com.happypuppy.meadowminesweeper.sim.DailyStreakState
import com.happypuppy.meadowminesweeper.sim.GameSettings
import com.happypuppy.meadowminesweeper.sim.LongPressSpeed
import com.happypuppy.meadowminesweeper.sim.MeadowSaveCodec
import com.happypuppy.meadowminesweeper.sim.MeadowThemeId
import com.happypuppy.meadowminesweeper.sim.SavedBoardSnapshot

/**
 * Corruption-safe libGDX Preferences persistence for Meadow Minesweeper settings,
 * best times (Cozy vs Pure per preset), Daily Meadow streaks, and active board snapshots.
 */
class MeadowRepository(
    private val prefsProvider: () -> Preferences = { Gdx.app.getPreferences(PREFS_NAME) },
) {
    private val prefs: Preferences by lazy { prefsProvider() }
    private val bestTimeCache = FloatArray(BoardPreset.entries.size * 2) { UNSET_BEST_TIME }

    fun loadSettings(): GameSettings {
        return try {
            GameSettings(
                soundEnabled = prefs.getBoolean(KEY_SOUND, true),
                musicEnabled = prefs.getBoolean(KEY_MUSIC, true),
                hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true),
                theme = MeadowThemeId.fromId(prefs.getString(KEY_THEME, MeadowThemeId.SUNNY_DAY.id)),
                reducedMotion = prefs.getBoolean(KEY_REDUCED_MOTION, false),
                longPressSpeed = LongPressSpeed.fromId(prefs.getString(KEY_LONG_PRESS, LongPressSpeed.NORMAL.id)),
                tapToChordEnabled = prefs.getBoolean(KEY_TAP_TO_CHORD, true),
            )
        } catch (_: Exception) {
            GameSettings()
        }
    }

    fun isUserReducedMotionPref(): Boolean = try {
        prefs.getBoolean(KEY_REDUCED_MOTION, false)
    } catch (_: Exception) {
        false
    }

    fun saveSettings(settings: GameSettings, explicitReducedMotion: Boolean) {
        try {
            prefs.putBoolean(KEY_SOUND, settings.soundEnabled)
            prefs.putBoolean(KEY_MUSIC, settings.musicEnabled)
            prefs.putBoolean(KEY_HAPTICS, settings.hapticsEnabled)
            prefs.putString(KEY_THEME, settings.theme.id)
            prefs.putBoolean(KEY_REDUCED_MOTION, explicitReducedMotion)
            prefs.putString(KEY_LONG_PRESS, settings.longPressSpeed.id)
            prefs.putBoolean(KEY_TAP_TO_CHORD, settings.tapToChordEnabled)
            prefs.flush()
        } catch (_: Exception) {
            // Ignore preference write errors gracefully.
        }
    }

    fun loadBestTime(preset: BoardPreset, cozyMode: Boolean): Float? {
        val idx = bestTimeCacheIndex(preset, cozyMode)
        var cached = bestTimeCache[idx]
        if (cached == UNSET_BEST_TIME) {
            cached = try {
                val v = prefs.getFloat(bestTimeKey(preset, cozyMode), NO_BEST_TIME)
                if (v > 0f) v else NO_BEST_TIME
            } catch (_: Exception) {
                NO_BEST_TIME
            }
            bestTimeCache[idx] = cached
        }
        return if (cached > 0f) cached else null
    }

    fun recordBestTime(preset: BoardPreset, cozyMode: Boolean, seconds: Float): Boolean {
        if (seconds <= 0f) return false
        val current = loadBestTime(preset, cozyMode)
        if (current == null || seconds < current) {
            try {
                prefs.putFloat(bestTimeKey(preset, cozyMode), seconds)
                prefs.flush()
            } catch (_: Exception) {
                return false
            }
            bestTimeCache[bestTimeCacheIndex(preset, cozyMode)] = seconds
            return true
        }
        return false
    }

    fun resetBestTimes() {
        for (i in bestTimeCache.indices) {
            bestTimeCache[i] = NO_BEST_TIME
        }
        try {
            for (preset in BoardPreset.entries) {
                prefs.remove(bestTimeKey(preset, true))
                prefs.remove(bestTimeKey(preset, false))
            }
            prefs.flush()
        } catch (_: Exception) {
            // Ignore safely.
        }
    }

    fun loadDailyCompletedDate(): String? = try {
        prefs.getString(KEY_DAILY_DATE, "").takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }

    fun loadDailyStreak(): Int = try {
        prefs.getInteger(KEY_DAILY_STREAK, 0).coerceAtLeast(0)
    } catch (_: Exception) {
        0
    }

    fun recordDailyWin(boardDateIso: String): DailyStreakState {
        val current = DailyStreakState(
            lastCompletedDate = loadDailyCompletedDate(),
            streak = loadDailyStreak(),
        )
        val next = DailySeedHelper.recordDailyWin(current, boardDateIso)
        try {
            val savedDate = next.lastCompletedDate
            if (savedDate != null) {
                prefs.putString(KEY_DAILY_DATE, savedDate)
            }
            prefs.putInteger(KEY_DAILY_STREAK, next.streak)
            prefs.flush()
        } catch (_: Exception) {
            // Ignore safely.
        }
        return next
    }

    fun saveSnapshot(snapshot: SavedBoardSnapshot?) {
        try {
            if (snapshot == null) {
                prefs.remove(KEY_SNAPSHOT)
            } else {
                prefs.putString(KEY_SNAPSHOT, MeadowSaveCodec.encode(snapshot))
            }
            prefs.flush()
        } catch (_: Exception) {
            // Ignore safely.
        }
    }

    fun loadSnapshot(): SavedBoardSnapshot? {
        return try {
            val raw = prefs.getString(KEY_SNAPSHOT, "")
            MeadowSaveCodec.decode(raw)
        } catch (_: Exception) {
            null
        }
    }

    private fun bestTimeCacheIndex(preset: BoardPreset, cozyMode: Boolean): Int =
        preset.ordinal * 2 + if (cozyMode) 0 else 1

    private fun bestTimeKey(preset: BoardPreset, cozyMode: Boolean): String =
        "best_${preset.id}_${if (cozyMode) "cozy" else "pure"}"

    companion object {
        private const val UNSET_BEST_TIME = -2f
        private const val NO_BEST_TIME = -1f
        private const val PREFS_NAME = "meadow_minesweeper_prefs"
        private const val KEY_SOUND = "sound_enabled"
        private const val KEY_MUSIC = "music_enabled"
        private const val KEY_HAPTICS = "haptics_enabled"
        private const val KEY_THEME = "theme_id"
        private const val KEY_REDUCED_MOTION = "reduced_motion"
        private const val KEY_LONG_PRESS = "long_press_speed"
        private const val KEY_TAP_TO_CHORD = "tap_to_chord"
        private const val KEY_DAILY_DATE = "daily_completed_date"
        private const val KEY_DAILY_STREAK = "daily_streak"
        private const val KEY_SNAPSHOT = "active_board_snapshot"
    }
}
