package com.happypuppy.meadowminesweeper.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Pure JVM tests verifying Meadow Minesweeper icon controls against Section 2.4 of
 * games/common_ui/STANDARDS.md.
 */
class UiIconControlsTest {

    @Test
    fun allControlsHaveUniqueIdsAndContentDescriptions() {
        val controls = MeadowUiControls.allControls
        assertTrue("Expected at least 14 registered icon controls", controls.size >= 14)
        val ids = controls.map { it.id }
        assertEquals("Control IDs must be unique", ids.size, ids.toSet().size)
        for (c in controls) {
            assertTrue("${c.id} must have non-blank contentDescription", c.contentDescription.isNotBlank())
        }
    }

    @Test
    fun allControlsMeet48UnitFloorAndNonOverlapWith8UnitGap() {
        for (c in MeadowUiControls.allControls) {
            assertTrue("${c.id} width ${c.bounds.w} < ${MeadowLayout.MIN_TOUCH}", c.bounds.w >= MeadowLayout.MIN_TOUCH)
            assertTrue("${c.id} height ${c.bounds.h} < ${MeadowLayout.MIN_TOUCH}", c.bounds.h >= MeadowLayout.MIN_TOUCH)
            assertTrue("${c.id} out of world X", c.bounds.x >= 0f && c.bounds.right <= MeadowLayout.WORLD_W)
            assertTrue("${c.id} out of world Y", c.bounds.y >= 0f && c.bounds.top <= MeadowLayout.WORLD_H)
        }

        val groups = MeadowUiControls.allControls.map { it.screenGroup }.distinct()
        for (group in groups) {
            val items = MeadowUiControls.controlsInGroup(group)
            for (i in items.indices) {
                for (j in i + 1 until items.size) {
                    val a = items[i]
                    val b = items[j]
                    assertFalse("$group: ${a.id} overlaps ${b.id}", a.bounds.overlaps(b.bounds))
                    val gap = a.bounds.minGapTo(b.bounds)
                    assertTrue(
                        "$group: gap between ${a.id} and ${b.id} is $gap < ${MeadowLayout.MIN_GAP}",
                        gap >= MeadowLayout.MIN_GAP,
                    )
                }
            }
        }
    }

    @Test
    fun aboutCloseIconClearsLogoAndStaysInsideCard() {
        val card = MeadowLayout.aboutCard
        val close = MeadowLayout.aboutCloseIconRect
        val logo = LayoutRect(
            card.centerX - MeadowLayout.ABOUT_LOGO_SIZE * 0.5f,
            MeadowLayout.aboutLogoY,
            MeadowLayout.ABOUT_LOGO_SIZE,
            MeadowLayout.ABOUT_LOGO_SIZE,
        )
        assertTrue("aboutCloseIconRect must sit inside aboutCard", close.x >= card.x + 8f && close.right <= card.right - 8f)
        assertTrue("aboutCloseIconRect must sit inside aboutCard Y", close.y >= card.y + 8f && close.top <= card.top - 8f)
        assertFalse("aboutCloseIconRect must not overlap logo", close.overlaps(logo))
        assertTrue("aboutCloseIconRect must clear logo by >= 16u", close.minGapTo(logo) >= 16f)
    }

    @Test
    fun registryIsPureKotlinAndHudEliminatesRawAsciiButtons() {
        val uiDir = findUiDir()
        val registrySource = File(uiDir, "MeadowUiControls.kt").readText()
        assertFalse("MeadowUiControls.kt must not import android.*", registrySource.contains("import android."))
        assertFalse("MeadowUiControls.kt must not import com.badlogic.gdx.*", registrySource.contains("import com.badlogic.gdx."))

        val hudSource = File(uiDir, "MeadowHudAndModals.kt").readText()
        assertFalse("Ready settings button must not draw literal \"SET\"", hudSource.contains("\"SET\""))
        assertFalse("Ready about button must not draw literal \"?\"", hudSource.contains("\"?\","))
        assertFalse("Settings close button must not draw literal \"X\"", hudSource.contains("\"X\", MeadowLayout.settingsCloseRect"))
        assertFalse("Settings rows must not draw literal \">\"", hudSource.contains("\">\","))

        assertTrue("Must use MeadowUiIcons.drawGearIcon", hudSource.contains("MeadowUiIcons.drawGearIcon("))
        assertTrue("Must use MeadowUiIcons.drawInfoIcon", hudSource.contains("MeadowUiIcons.drawInfoIcon("))
        assertTrue("Must use MeadowUiIcons.drawCloseIcon", hudSource.contains("MeadowUiIcons.drawCloseIcon("))
        assertTrue("Must use MeadowUiIcons.drawChevronRightIcon", hudSource.contains("MeadowUiIcons.drawChevronRightIcon("))
        assertTrue("Must use MeadowUiIcons.drawSpeakerIcon", hudSource.contains("MeadowUiIcons.drawSpeakerIcon("))
        assertTrue("Must use MeadowUiIcons.drawMusicNoteIcon", hudSource.contains("MeadowUiIcons.drawMusicNoteIcon("))
        assertTrue("Must use MeadowUiIcons.drawHapticsIcon", hudSource.contains("MeadowUiIcons.drawHapticsIcon("))
        assertTrue("Must use MeadowUiIcons.drawSunIcon", hudSource.contains("MeadowUiIcons.drawSunIcon("))
        assertTrue("Must use MeadowUiIcons.drawMoonIcon", hudSource.contains("MeadowUiIcons.drawMoonIcon("))
        assertTrue("Must use MeadowUiIcons.drawMotionIcon", hudSource.contains("MeadowUiIcons.drawMotionIcon("))
        assertTrue("Must use MeadowUiIcons.drawRestartIcon", hudSource.contains("MeadowUiIcons.drawRestartIcon("))
        assertTrue("Must use MeadowUiIcons.drawHomeIcon", hudSource.contains("MeadowUiIcons.drawHomeIcon("))
    }

    private fun findUiDir(): File {
        val candidates = listOf(
            File("src/main/java/com/happypuppy/meadowminesweeper/ui"),
            File("app/src/main/java/com/happypuppy/meadowminesweeper/ui"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate meadowminesweeper ui dir from ${System.getProperty("user.dir")}")
    }
}
