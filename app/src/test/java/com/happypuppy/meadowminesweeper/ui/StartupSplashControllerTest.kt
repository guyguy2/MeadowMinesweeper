package com.happypuppy.meadowminesweeper.ui

import com.happypuppy.meadowminesweeper.sim.GamePhase
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupSplashControllerTest {
    @Test
    fun revealsUnderlyingReadyOverlayDuringSecondHalfOfFadeOut() {
        val splash = StartupSplashController()
        // fadeIn=0.22, hold=0.90, fadeOut=0.28 -> contentOutEnd = 1.26, total = 1.40
        // Step up to 1.20s (24 steps of 0.05s): still active, not yet revealing underlying
        repeat(24) { splash.step(0.05f, reducedMotion = false) }
        assertTrue(splash.isActive)
        assertFalse(splash.isRevealingUnderlying)
        assertFalse(splash.shouldRenderReadyOverlay(GamePhase.INTRO))

        // Step to 1.30s (within [1.26, 1.40)): active AND revealing underlying READY overlay!
        repeat(2) { splash.step(0.05f, reducedMotion = false) }
        assertTrue("Splash must still be active at 1.30s", splash.isActive)
        assertTrue("Splash must reveal underlying screen at 1.30s", splash.isRevealingUnderlying)
        assertTrue(
            "READY overlay must render during splash backdrop fade-out to avoid one-frame pop-in",
            splash.shouldRenderReadyOverlay(GamePhase.INTRO),
        )
        assertTrue("Backdrop alpha should be fading (0 < alpha < 1)", splash.backdropAlpha in 0.01f..0.99f)

        // Step past 1.40s: splash completes and READY renders normally
        repeat(4) { splash.step(0.05f, reducedMotion = false) }
        assertFalse(splash.isActive)
        assertTrue(splash.shouldRenderReadyOverlay(GamePhase.READY))
    }

    @Test
    fun skipImmediatelyDeactivatesSplash() {
        val splash = StartupSplashController()
        assertTrue(splash.isActive)
        assertTrue(splash.skip())
        assertFalse(splash.isActive)
        assertFalse(splash.skip())
    }
}
