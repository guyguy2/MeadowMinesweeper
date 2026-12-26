package com.happypuppy.meadowminesweeper.ui

import com.happypuppy.meadowminesweeper.sim.GamePhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeAreaAndBackNavTest {
    @Test
    fun backKeyIsReleasedOnlyOnReadyWithNoModalOpen() {
        for (phase in GamePhase.entries) {
            for (modal in ActiveModal.entries) {
                val expectedCatch = !(phase == GamePhase.READY && modal == ActiveModal.NONE)
                assertEquals(
                    "Back catch mismatch for ($phase, $modal)",
                    expectedCatch,
                    MeadowBackNavigation.shouldCatchBack(phase, modal),
                )
            }
        }
    }

    @Test
    fun zeroInset16By9MatchesBaselineChrome() {
        val chrome = MeadowLayout.computeChromeLayout(
            visibleLeftX = 0f,
            visibleBottomY = 0f,
            visibleWorldW = MeadowLayout.WORLD_W,
            visibleWorldH = MeadowLayout.WORLD_H,
            insets = SafeAreaInsets(),
        )
        assertEquals(MeadowLayout.topHudBar, chrome.topHudBar)
        assertEquals(MeadowLayout.bottomBar, chrome.bottomBar)
        assertEquals(MeadowLayout.playfieldRect, chrome.playfieldRect)
        assertEquals(MeadowLayout.pauseButtonRect, chrome.pauseButtonRect)
    }

    @Test
    fun cutoutAndGestureInsetsClearedOn16By9Phone() {
        val insets = SafeAreaInsets(left = 0f, top = 56f, right = 0f, bottom = 40f)
        val chrome = MeadowLayout.computeChromeLayout(
            visibleLeftX = 0f,
            visibleBottomY = 0f,
            visibleWorldW = 540f,
            visibleWorldH = 960f,
            insets = insets,
        )
        assertTrue(
            "Top HUD (${chrome.topHudBar.top}) must clear top cutout (${960f - insets.top})",
            chrome.topHudBar.top <= 960f - insets.top,
        )
        assertTrue(
            "Bottom bar (${chrome.bottomBar.y}) must clear bottom gesture zone (${insets.bottom})",
            chrome.bottomBar.y >= insets.bottom,
        )
        assertFalse(chrome.playfieldRect.overlaps(chrome.topHudBar))
        assertFalse(chrome.playfieldRect.overlaps(chrome.bottomBar))
        assertTrue(chrome.playfieldRect.h >= 500f)
    }

    @Test
    fun tall20By9PhoneUsesSafeAreaWithoutFloatingChromeInward() {
        // Pixel_10-like 20:9 ExtendViewport: worldW = 540, worldH = 1212 -> visibleY = -126..1086
        val visibleBottom = -126f
        val visibleHeight = 1212f
        val visibleTop = visibleBottom + visibleHeight
        val insets = SafeAreaInsets(left = 0f, top = 66f, right = 0f, bottom = 32f)

        val chrome = MeadowLayout.computeChromeLayout(
            visibleLeftX = 0f,
            visibleBottomY = visibleBottom,
            visibleWorldW = 540f,
            visibleWorldH = visibleHeight,
            insets = insets,
        )
        assertTrue(
            "Top HUD (${chrome.topHudBar.top}) must clear cutout ($visibleTop - ${insets.top})",
            chrome.topHudBar.top <= visibleTop - insets.top,
        )
        assertTrue(
            "Bottom bar (${chrome.bottomBar.y}) must clear gesture zone ($visibleBottom + ${insets.bottom})",
            chrome.bottomBar.y >= visibleBottom + insets.bottom,
        )
        assertTrue(
            "20:9 playfield height (${chrome.playfieldRect.h}) should expand beyond 16:9 baseline (${MeadowLayout.playfieldRect.h})",
            chrome.playfieldRect.h > MeadowLayout.playfieldRect.h + 100f,
        )
        assertFalse(chrome.playfieldRect.overlaps(chrome.topHudBar))
        assertFalse(chrome.playfieldRect.overlaps(chrome.bottomBar))
    }

    @Test
    fun tablet3By4ViewportClearsCutoutAndGestureInsets() {
        // 3:4 tablet ExtendViewport: worldW = 720, worldH = 960 -> visibleX = -90..630
        val insets = SafeAreaInsets(left = 0f, top = 36f, right = 0f, bottom = 32f)
        val chrome = MeadowLayout.computeChromeLayout(
            visibleLeftX = -90f,
            visibleBottomY = 0f,
            visibleWorldW = 720f,
            visibleWorldH = 960f,
            insets = insets,
        )
        assertTrue(chrome.topHudBar.top <= 960f - insets.top)
        assertTrue(chrome.bottomBar.y >= insets.bottom)
        assertFalse(chrome.playfieldRect.overlaps(chrome.topHudBar))
        assertFalse(chrome.playfieldRect.overlaps(chrome.bottomBar))
    }
}
