package com.happypuppy.meadowminesweeper.data

import com.badlogic.gdx.Preferences
import com.happypuppy.meadowminesweeper.sim.BoardPreset
import com.happypuppy.meadowminesweeper.sim.GameSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeadowRepositoryTest {
    private class FakePreferences : Preferences {
        private val map = HashMap<String, Any>()
        var floatReadCount: Int = 0

        override fun putBoolean(key: String, `val`: Boolean): Preferences = apply { map[key] = `val` }
        override fun putInteger(key: String, `val`: Int): Preferences = apply { map[key] = `val` }
        override fun putLong(key: String, `val`: Long): Preferences = apply { map[key] = `val` }
        override fun putFloat(key: String, `val`: Float): Preferences = apply { map[key] = `val` }
        override fun putString(key: String, `val`: String): Preferences = apply { map[key] = `val` }
        override fun put(vals: MutableMap<String, *>): Preferences = apply {
            for ((k, v) in vals) {
                if (v != null) map[k] = v
            }
        }

        override fun getBoolean(key: String): Boolean = (map[key] as? Boolean) ?: false
        override fun getInteger(key: String): Int = (map[key] as? Int) ?: 0
        override fun getLong(key: String): Long = (map[key] as? Long) ?: 0L
        override fun getFloat(key: String): Float {
            floatReadCount++
            return (map[key] as? Float) ?: 0f
        }

        override fun getString(key: String): String = (map[key] as? String) ?: ""
        override fun getBoolean(key: String, defValue: Boolean): Boolean = (map[key] as? Boolean) ?: defValue
        override fun getInteger(key: String, defValue: Int): Int = (map[key] as? Int) ?: defValue
        override fun getLong(key: String, defValue: Long): Long = (map[key] as? Long) ?: defValue
        override fun getFloat(key: String, defValue: Float): Float {
            floatReadCount++
            return (map[key] as? Float) ?: defValue
        }

        override fun getString(key: String, defValue: String): String = (map[key] as? String) ?: defValue
        override fun get(): MutableMap<String, *> = HashMap(map)
        override fun contains(key: String): Boolean = map.containsKey(key)
        override fun clear() { map.clear() }
        override fun remove(key: String) { map.remove(key) }
        override fun flush() {}
    }

    @Test
    fun loadSettingsKeepsUserReducedMotionPrefSeparateFromSystemFlag() {
        val fakePrefs = FakePreferences()
        val repo = MeadowRepository { fakePrefs }

        // Default user preference must stay false without latching any OS flag.
        val initial = repo.loadSettings()
        assertFalse(initial.reducedMotion)
        assertFalse(repo.isUserReducedMotionPref())

        // Explicitly saving user preference persists only the explicit value.
        repo.saveSettings(GameSettings(reducedMotion = true), explicitReducedMotion = true)
        assertTrue(repo.loadSettings().reducedMotion)
        assertTrue(repo.isUserReducedMotionPref())

        repo.saveSettings(GameSettings(reducedMotion = false), explicitReducedMotion = false)
        assertFalse(repo.loadSettings().reducedMotion)
        assertFalse(repo.isUserReducedMotionPref())
    }

    @Test
    fun loadBestTimeCachesReadsAndInvalidatesOnRecordAndReset() {
        val fakePrefs = FakePreferences()
        val repo = MeadowRepository { fakePrefs }

        assertNull(repo.loadBestTime(BoardPreset.SMALL_PATCH, cozyMode = true))
        val readsAfterFirst = fakePrefs.floatReadCount
        assertEquals(1, readsAfterFirst)

        // Repeated per-frame lookups must not hit Preferences again.
        repeat(60) {
            assertNull(repo.loadBestTime(BoardPreset.SMALL_PATCH, cozyMode = true))
        }
        assertEquals(readsAfterFirst, fakePrefs.floatReadCount)

        assertTrue(repo.recordBestTime(BoardPreset.SMALL_PATCH, cozyMode = true, seconds = 42.5f))
        assertEquals(42.5f, repo.loadBestTime(BoardPreset.SMALL_PATCH, cozyMode = true)!!, 0.001f)
        assertEquals(readsAfterFirst, fakePrefs.floatReadCount)

        repo.resetBestTimes()
        assertNull(repo.loadBestTime(BoardPreset.SMALL_PATCH, cozyMode = true))
        assertEquals(readsAfterFirst, fakePrefs.floatReadCount)
    }

    @Test
    fun recordDailyWinPersistsStreakAcrossMidnightRollover() {
        val fakePrefs = FakePreferences()
        val repo = MeadowRepository { fakePrefs }

        val day1 = repo.recordDailyWin("2026-12-19")
        assertEquals(1, day1.streak)
        assertEquals("2026-12-19", day1.lastCompletedDate)

        // Completing 2026-12-20 board even after wall clock rolls into 2026-12-21 increments cleanly.
        val day2 = repo.recordDailyWin("2026-12-20")
        assertEquals(2, day2.streak)
        assertEquals("2026-12-20", day2.lastCompletedDate)
        assertEquals(2, repo.loadDailyStreak())
        assertEquals("2026-12-20", repo.loadDailyCompletedDate())
    }
}
