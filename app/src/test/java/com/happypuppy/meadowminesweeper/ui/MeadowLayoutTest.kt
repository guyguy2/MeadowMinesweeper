package com.happypuppy.meadowminesweeper.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MeadowLayoutTest {
    private fun assertInteractiveGroup(groupName: String, rects: List<LayoutRect>) {
        // Pixel_10 (~411dp wide) maps 540u -> 411dp, so 48dp physical floor requires >= 63.1u (64u).
        val minPhysical48DpUnits = 64f
        for ((idx, r) in rects.withIndex()) {
            assertTrue("$groupName[$idx] width ${r.w} < $minPhysical48DpUnits (48dp on 411dp phone)", r.w >= minPhysical48DpUnits)
            assertTrue("$groupName[$idx] height ${r.h} < $minPhysical48DpUnits (48dp on 411dp phone)", r.h >= minPhysical48DpUnits)
            assertTrue("$groupName[$idx] out of horizontal bounds", r.x >= 0f && r.right <= MeadowLayout.WORLD_W)
            assertTrue("$groupName[$idx] out of vertical bounds", r.y >= 0f && r.top <= MeadowLayout.WORLD_H)
        }
        for (i in rects.indices) {
            for (j in i + 1 until rects.size) {
                assertFalse(
                    "$groupName[$i] and [$j] overlap",
                    rects[i].overlaps(rects[j]),
                )
                val gap = rects[i].minGapTo(rects[j])
                assertTrue(
                    "$groupName[$i] and [$j] gap $gap < ${MeadowLayout.MIN_GAP}",
                    gap >= MeadowLayout.MIN_GAP,
                )
            }
        }
    }

    @Test
    fun gameplayHudAndBottomThumbBarMeetTouchAndSpacingFloors() {
        assertInteractiveGroup(
            "TopHud",
            listOf(MeadowLayout.pauseButtonRect),
        )
        assertInteractiveGroup(
            "BottomThumbBar",
            listOf(
                MeadowLayout.revealTabRect,
                MeadowLayout.flagTabRect,
                MeadowLayout.hintButtonRect,
                MeadowLayout.shieldBadgeRect,
                MeadowLayout.fitViewButtonRect,
            ),
        )
        assertFalse(MeadowLayout.playfieldRect.overlaps(MeadowLayout.topHudBar))
        assertFalse(MeadowLayout.playfieldRect.overlaps(MeadowLayout.bottomBar))
    }

    @Test
    fun readyScreenControlsMeetTouchAndSpacingFloors() {
        assertInteractiveGroup(
            "ReadyScreen",
            listOf(
                MeadowLayout.settingsIconRect,
                MeadowLayout.aboutIconRect,
                MeadowLayout.presetSmallRect,
                MeadowLayout.presetFieldRect,
                MeadowLayout.presetGrandRect,
                MeadowLayout.presetDailyRect,
                MeadowLayout.cozyModeRect,
                MeadowLayout.pureModeRect,
                MeadowLayout.resumeSavedRect,
                MeadowLayout.playButtonRect,
            ),
        )
    }

    @Test
    fun pauseAndEndModalsMeetTouchAndSpacingFloors() {
        assertInteractiveGroup(
            "PauseModal",
            listOf(
                MeadowLayout.pauseResumeRect,
                MeadowLayout.pauseRestartRect,
                MeadowLayout.pauseSettingsRect,
                MeadowLayout.pauseMenuRect,
            ),
        )
        assertInteractiveGroup(
            "EndModal",
            listOf(
                MeadowLayout.endPrimaryRect,
                MeadowLayout.endSecondaryRect,
                MeadowLayout.endMenuRect,
            ),
        )
    }

    @Test
    fun settingsResetAndAboutModalsMeetTouchAndSpacingFloors() {
        assertInteractiveGroup(
            "SettingsModal",
            listOf(
                MeadowLayout.settingsCloseRect,
                MeadowLayout.settingsSoundRect,
                MeadowLayout.settingsMusicRect,
                MeadowLayout.settingsHapticsRect,
                MeadowLayout.settingsThemeRect,
                MeadowLayout.settingsReducedMotionRect,
                MeadowLayout.settingsLongPressRect,
                MeadowLayout.settingsChordRect,
                MeadowLayout.settingsResetBestRect,
                MeadowLayout.settingsAboutRect,
                MeadowLayout.settingsDoneRect,
            ),
        )
        assertInteractiveGroup(
            "ResetConfirmModal",
            listOf(MeadowLayout.resetCancelRect, MeadowLayout.resetConfirmRect),
        )
        assertInteractiveGroup(
            "AboutModal",
            listOf(
                MeadowLayout.aboutCloseIconRect,
                MeadowLayout.aboutRateRect,
                MeadowLayout.aboutPrivacyRect,
                MeadowLayout.aboutCloseRect,
            ),
        )
    }

    @Test
    fun layoutRectContainsIsInclusiveOnEdges() {
        val r = MeadowLayout.playButtonRect
        assertTrue(r.contains(r.centerX, r.centerY))
        assertTrue(r.contains(r.x, r.y))
        assertFalse(r.contains(r.x - 1f, r.centerY))
    }
}
