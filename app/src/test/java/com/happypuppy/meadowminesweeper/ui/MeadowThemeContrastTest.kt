package com.happypuppy.meadowminesweeper.ui

import org.junit.Assert.assertTrue
import org.junit.Test

class MeadowThemeContrastTest {
    @Test
    fun allSunnyDayNumeralsPassWcagAaContrast() {
        val palette = MeadowTheme.SUNNY_DAY
        for (n in 1..8) {
            val ratio = palette.numeralColor(n).contrastRatio(palette.tileRevealedFill)
            assertTrue("Sunny Day numeral $n contrast $ratio < 4.5:1", ratio >= 4.5)
        }
    }

    @Test
    fun allTwilightGardenNumeralsPassWcagAaContrast() {
        val palette = MeadowTheme.TWILIGHT_GARDEN
        for (n in 1..8) {
            val ratio = palette.numeralColor(n).contrastRatio(palette.tileRevealedFill)
            assertTrue("Twilight Garden numeral $n contrast $ratio < 4.5:1", ratio >= 4.5)
        }
    }

    @Test
    fun hudAndCardTextMeetWcagAaInBothThemes() {
        for (palette in listOf(MeadowTheme.SUNNY_DAY, MeadowTheme.TWILIGHT_GARDEN)) {
            val primaryHud = palette.textPrimary.contrastRatio(palette.surfaceHud)
            val secondaryHud = palette.textSecondary.contrastRatio(palette.surfaceHud)
            val primaryElevated = palette.textPrimary.contrastRatio(palette.surfaceCardElevated)
            val secondaryElevated = palette.textSecondary.contrastRatio(palette.surfaceCardElevated)

            assertTrue("${palette.themeId} primary/hud $primaryHud < 4.5", primaryHud >= 4.5)
            assertTrue("${palette.themeId} secondary/hud $secondaryHud < 4.5", secondaryHud >= 4.5)
            assertTrue("${palette.themeId} primary/elev $primaryElevated < 4.5", primaryElevated >= 4.5)
            assertTrue("${palette.themeId} secondary/elev $secondaryElevated < 4.5", secondaryElevated >= 4.5)
        }
    }

    @Test
    fun actionButtonsMeetWcagAaInBothThemes() {
        for (palette in listOf(MeadowTheme.SUNNY_DAY, MeadowTheme.TWILIGHT_GARDEN)) {
            val primaryBtn = palette.textOnAccentPrimary.contrastRatio(palette.accentPrimary)
            val honeyBtn = palette.textOnAccentHoney.contrastRatio(palette.accentHoney)
            val dangerBtn = palette.textOnAccentDanger.contrastRatio(palette.accentDanger)

            assertTrue("${palette.themeId} primaryBtn $primaryBtn < 4.5", primaryBtn >= 4.5)
            assertTrue("${palette.themeId} honeyBtn $honeyBtn < 4.5", honeyBtn >= 4.5)
            assertTrue("${palette.themeId} dangerBtn $dangerBtn < 4.5", dangerBtn >= 4.5)
        }
    }

    @Test
    fun borderSubtleMeetsNonTextWcagAaInBothThemes() {
        for (palette in listOf(MeadowTheme.SUNNY_DAY, MeadowTheme.TWILIGHT_GARDEN)) {
            val borderHud = palette.borderSubtle.contrastRatio(palette.surfaceHud)
            val borderElev = palette.borderSubtle.contrastRatio(palette.surfaceCardElevated)
            assertTrue("${palette.themeId} borderSubtle/hud $borderHud < 3.0", borderHud >= 3.0)
            assertTrue("${palette.themeId} borderSubtle/elev $borderElev < 3.0", borderElev >= 3.0)
        }
    }

    @Test
    fun accentTextTokensMeetWcagAaOnBothSurfacesInBothThemes() {
        for (palette in listOf(MeadowTheme.SUNNY_DAY, MeadowTheme.TWILIGHT_GARDEN)) {
            val surfaces = listOf("surfaceHud" to palette.surfaceHud, "surfaceCardElevated" to palette.surfaceCardElevated)
            val accents = listOf(
                "accentPrimaryText" to palette.accentPrimaryText,
                "accentHoneyText" to palette.accentHoneyText,
                "accentDangerText" to palette.accentDangerText,
            )
            for ((accentName, accentColor) in accents) {
                for ((surfaceName, surfaceColor) in surfaces) {
                    val ratio = accentColor.contrastRatio(surfaceColor)
                    assertTrue(
                        "${palette.themeId} $accentName/$surfaceName contrast $ratio < 4.5",
                        ratio >= 4.5,
                    )
                }
            }
        }
    }
}
