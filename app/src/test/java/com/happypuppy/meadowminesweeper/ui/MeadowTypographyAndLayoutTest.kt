package com.happypuppy.meadowminesweeper.ui

import com.happypuppy.meadowminesweeper.sim.BoardPreset
import com.happypuppy.meadowminesweeper.sim.LongPressSpeed
import com.happypuppy.meadowminesweeper.sim.MeadowMedal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.Locale

/**
 * Guards Meadow Minesweeper typography and modal/HUD layout (ticket #264):
 * - Pure-Kotlin MeadowTypography tokens stay within readability target bands and <= 1.00 crisp floor.
 * - Real `meadow_ui.fnt` glyph advances fit every label across HUD, Ready, Pause, End, Settings,
 *   Reset Confirm, About, Intro, and Hint Banner with zero clipping or overlap.
 * - All interactive touch targets remain >= 48 virtual units with >= 8 spacing and inside their card.
 */
class MeadowTypographyAndLayoutTest {

    private class FontMetrics(
        val advances: Map<Char, Int>,
        val capHeightPx: Float,
        val descentPx: Float,
    )

    private val metrics: FontMetrics by lazy { loadFont() }

    private fun loadFont(): FontMetrics {
        val fnt = listOf(
            File("src/main/assets/fonts/meadow_ui.fnt"),
            File("app/src/main/assets/fonts/meadow_ui.fnt"),
        ).firstOrNull { it.exists() } ?: error("meadow_ui.fnt not found from ${File(".").absolutePath}")

        val advances = HashMap<Char, Int>()
        fnt.readLines().filter { it.startsWith("char ") }.forEach { line ->
            val fields = line.split(Regex("\\s+")).mapNotNull { token ->
                val parts = token.split("=")
                if (parts.size == 2) parts[0] to parts[1] else null
            }.toMap()
            val id = fields["id"]?.toIntOrNull() ?: return@forEach
            advances[id.toChar()] = fields["xadvance"]?.toIntOrNull() ?: return@forEach
        }
        return FontMetrics(
            advances = advances,
            capHeightPx = MeadowTypography.FONT_CAP_HEIGHT,
            descentPx = MeadowTypography.FONT_DESCENT,
        )
    }

    /** GlyphLayout width: sum of advances plus first/last glyph overhang (xoffset=-2, width=xadvance+4). */
    private fun textWidth(text: String, scale: Float): Float {
        val px = text.sumOf { ch ->
            metrics.advances[ch] ?: error("Glyph '$ch' missing from meadow_ui.fnt")
        } + 4
        return px * scale
    }

    /** Visual vertical ink box centered around centerY, accounting for descenders when present. */
    private fun textBox(leftX: Float, centerY: Float, width: Float, scale: Float, hasDescender: Boolean): LayoutRect {
        val halfCap = metrics.capHeightPx * scale * 0.5f
        val extraBottom = if (hasDescender) metrics.descentPx * scale else 0f
        val bottom = centerY - halfCap - extraBottom
        val top = centerY + halfCap
        return LayoutRect(leftX, bottom, width, top - bottom)
    }

    private fun hasDescender(text: String): Boolean = text.any { it in "gjpqy,;" }

    private fun centeredBox(text: String, centerX: Float, centerY: Float, scale: Float): LayoutRect {
        val w = textWidth(text, scale)
        return textBox(centerX - w * 0.5f, centerY, w, scale, hasDescender(text))
    }

    private fun leftBox(text: String, leftX: Float, centerY: Float, scale: Float): LayoutRect {
        val w = textWidth(text, scale)
        return textBox(leftX, centerY, w, scale, hasDescender(text))
    }

    private fun rightBox(text: String, rightX: Float, centerY: Float, scale: Float): LayoutRect {
        val w = textWidth(text, scale)
        return textBox(rightX - w, centerY, w, scale, hasDescender(text))
    }

    private fun inside(inner: LayoutRect, outer: LayoutRect, padX: Float = 0f, padY: Float = 0f): Boolean =
        inner.x >= outer.x + padX &&
            inner.y >= outer.y + padY &&
            inner.right <= outer.right - padX &&
            inner.top <= outer.top - padY

    private fun assertNoOverlaps(tag: String, boxes: List<Pair<String, LayoutRect>>) {
        for (i in boxes.indices) {
            for (j in i + 1 until boxes.size) {
                assertFalse(
                    "$tag: '${boxes[i].first}' ${boxes[i].second} overlaps '${boxes[j].first}' ${boxes[j].second}",
                    boxes[i].second.overlaps(boxes[j].second),
                )
            }
        }
    }

    private fun assertControlsInCard(tag: String, card: LayoutRect, controls: List<LayoutRect>) {
        for ((idx, r) in controls.withIndex()) {
            assertTrue("$tag[$idx] width ${r.w} < ${MeadowLayout.MIN_TOUCH}", r.w >= MeadowLayout.MIN_TOUCH)
            assertTrue("$tag[$idx] height ${r.h} < ${MeadowLayout.MIN_TOUCH}", r.h >= MeadowLayout.MIN_TOUCH)
            assertTrue("$tag[$idx] $r not inside card $card", inside(r, card, padX = 8f, padY = 8f))
        }
        for (i in controls.indices) {
            for (j in i + 1 until controls.size) {
                assertFalse("$tag[$i] and [$j] overlap", controls[i].overlaps(controls[j]))
                val gap = controls[i].minGapTo(controls[j])
                assertTrue("$tag[$i] and [$j] gap $gap < ${MeadowLayout.MIN_GAP}", gap >= MeadowLayout.MIN_GAP)
            }
        }
    }

    @Test
    fun typographyTokensMeetTargetRangesAndCrispFloor() {
        val allTokens = listOf(
            "TITLE_LARGE" to MeadowTypography.TITLE_LARGE,
            "TITLE_MODAL" to MeadowTypography.TITLE_MODAL,
            "TITLE_READY" to MeadowTypography.TITLE_READY,
            "ABOUT_APP_NAME" to MeadowTypography.ABOUT_APP_NAME,
            "CTA_HERO" to MeadowTypography.CTA_HERO,
            "CTA_PRIMARY" to MeadowTypography.CTA_PRIMARY,
            "CTA_DIALOG" to MeadowTypography.CTA_DIALOG,
            "HUD_COUNTER" to MeadowTypography.HUD_COUNTER,
            "HUD_TIMER" to MeadowTypography.HUD_TIMER,
            "HUD_ACTION" to MeadowTypography.HUD_ACTION,
            "ROW_LABEL" to MeadowTypography.ROW_LABEL,
            "BUTTON_SECONDARY" to MeadowTypography.BUTTON_SECONDARY,
            "BUTTON_RESUME" to MeadowTypography.BUTTON_RESUME,
            "ICON_BUTTON_TEXT" to MeadowTypography.ICON_BUTTON_TEXT,
            "ICON_BUTTON_SYMBOL" to MeadowTypography.ICON_BUTTON_SYMBOL,
            "BODY_EMPHASIS" to MeadowTypography.BODY_EMPHASIS,
            "SUBTITLE" to MeadowTypography.SUBTITLE,
            "CAPTION" to MeadowTypography.CAPTION,
            "HUD_BADGE_COUNT" to MeadowTypography.HUD_BADGE_COUNT,
            "HUD_FIT_LABEL" to MeadowTypography.HUD_FIT_LABEL,
        )
        for ((name, scale) in allTokens) {
            assertTrue("$name ($scale) must be <= ${MeadowTypography.MAX_CRISP_SCALE}", scale <= MeadowTypography.MAX_CRISP_SCALE)
            assertTrue("$name ($scale) must be > 0", scale > 0f)
        }

        // Titles: 0.62 - 0.68
        assertTrue(MeadowTypography.TITLE_LARGE in 0.62f..0.68f)
        assertTrue(MeadowTypography.TITLE_MODAL in 0.62f..0.68f)
        assertTrue(MeadowTypography.TITLE_READY in 0.62f..0.68f)

        // About app name: 0.60 - 0.66
        assertTrue(MeadowTypography.ABOUT_APP_NAME in 0.60f..0.66f)

        // Primary CTAs: 0.54 - 0.58
        assertTrue(MeadowTypography.CTA_HERO in 0.54f..0.58f)
        assertTrue(MeadowTypography.CTA_PRIMARY in 0.54f..0.58f)
        assertTrue(MeadowTypography.CTA_DIALOG in 0.54f..0.58f)

        // Settings / Menu / HUD row & button labels: 0.50 - 0.54
        assertTrue(MeadowTypography.HUD_TIMER in 0.50f..0.54f)
        assertTrue(MeadowTypography.HUD_ACTION in 0.50f..0.54f)
        assertTrue(MeadowTypography.ROW_LABEL in 0.50f..0.54f)
        assertTrue(MeadowTypography.BUTTON_SECONDARY in 0.50f..0.54f)
        assertTrue(MeadowTypography.BUTTON_RESUME in 0.50f..0.54f)
        assertTrue(MeadowTypography.ICON_BUTTON_TEXT in 0.50f..0.54f)

        // Subtitles / body / trust / license: 0.42 - 0.46
        assertTrue(MeadowTypography.BODY_EMPHASIS in 0.42f..0.46f)
        assertTrue(MeadowTypography.SUBTITLE in 0.42f..0.46f)
        assertTrue(MeadowTypography.CAPTION in 0.42f..0.46f)

        // FIT / counts: 0.38 - 0.40
        assertTrue(MeadowTypography.HUD_BADGE_COUNT in 0.38f..0.40f)
        assertTrue(MeadowTypography.HUD_FIT_LABEL in 0.38f..0.40f)
    }

    @Test
    fun readyScreenTextAndControlsFitCardWithoutOverlap() {
        val card = MeadowLayout.readyCard
        val controls = listOf(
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
        )
        assertControlsInCard("Ready", card, controls)

        val title = leftBox("MEADOW MINESWEEPER", MeadowLayout.readyHeaderLeftX, MeadowLayout.readyTitleY, MeadowTypography.TITLE_READY)
        val subtitle = leftBox("Cozy No-Guess Wildflower Puzzle", MeadowLayout.readyHeaderLeftX, MeadowLayout.readySubtitleY, MeadowTypography.SUBTITLE)
        assertTrue("Ready title $title must sit inside card $card", inside(title, card, padX = 16f, padY = 16f))
        assertTrue("Ready subtitle $subtitle must sit inside card $card", inside(subtitle, card, padX = 16f, padY = 16f))
        assertTrue(
            "Ready title right (${title.right}) must clear settings button (${MeadowLayout.settingsIconRect.x}) by >= 16",
            title.right <= MeadowLayout.settingsIconRect.x - 16f,
        )
        assertTrue(
            "Ready subtitle right (${subtitle.right}) must clear settings button (${MeadowLayout.settingsIconRect.x}) by >= 16",
            subtitle.right <= MeadowLayout.settingsIconRect.x - 16f,
        )

        val setLabel = centeredBox("SET", MeadowLayout.settingsIconRect.centerX, MeadowLayout.settingsIconRect.centerY, MeadowTypography.ICON_BUTTON_TEXT)
        val aboutLabel = centeredBox("?", MeadowLayout.aboutIconRect.centerX, MeadowLayout.aboutIconRect.centerY, MeadowTypography.ICON_BUTTON_SYMBOL)
        assertTrue("SET label $setLabel must fit ${MeadowLayout.settingsIconRect}", inside(setLabel, MeadowLayout.settingsIconRect, padX = 6f, padY = 8f))
        assertTrue("? label $aboutLabel must fit ${MeadowLayout.aboutIconRect}", inside(aboutLabel, MeadowLayout.aboutIconRect, padX = 8f, padY = 8f))

        // Preset cards
        val presetPairs = listOf(
            BoardPreset.SMALL_PATCH to MeadowLayout.presetSmallRect,
            BoardPreset.WILDFLOWER_FIELD to MeadowLayout.presetFieldRect,
            BoardPreset.GRAND_MEADOW to MeadowLayout.presetGrandRect,
            BoardPreset.DAILY_MEADOW to MeadowLayout.presetDailyRect,
        )
        for ((preset, rect) in presetPairs) {
            val icon = LayoutRect(rect.x + 14f, rect.centerY - 20f, 40f, 40f)
            val label = leftBox(preset.label, rect.x + 66f, rect.centerY + 13f, MeadowTypography.ROW_LABEL)
            val subText = if (preset.isDaily) "Done Today  |  Streak: 999" else "${preset.cols}x${preset.rows}  |  ${preset.bees} Bees"
            val sub = leftBox(subText, rect.x + 66f, rect.centerY - 13f, MeadowTypography.CAPTION)
            val best = rightBox("Best 99:59", rect.right - 16f, rect.centerY, MeadowTypography.SUBTITLE)

            assertTrue("Preset ${preset.label} label $label must fit $rect", inside(label, rect, padX = 8f, padY = 6f))
            assertTrue("Preset ${preset.label} sub $sub must fit $rect", inside(sub, rect, padX = 8f, padY = 6f))
            assertTrue("Preset ${preset.label} best $best must fit $rect", inside(best, rect, padX = 8f, padY = 6f))
            assertNoOverlaps("ReadyPreset:${preset.label}", listOf("icon" to icon, "label" to label, "sub" to sub, "best" to best))
        }

        // Shortened COZY / PURE pills with subtitles beneath
        val modePills = listOf(
            Triple(MeadowLayout.cozyModeRect, "COZY", "Shield + Hint"),
            Triple(MeadowLayout.pureModeRect, "PURE", "Classic Rules"),
        )
        for ((rect, mainText, subText) in modePills) {
            val main = centeredBox(mainText, rect.centerX, rect.centerY + 12f, MeadowTypography.BUTTON_SECONDARY)
            val sub = centeredBox(subText, rect.centerX, rect.centerY - 12f, MeadowTypography.CAPTION)
            assertTrue("$mainText $main must fit $rect", inside(main, rect, padX = 10f, padY = 6f))
            assertTrue("$subText $sub must fit $rect", inside(sub, rect, padX = 10f, padY = 6f))
            assertNoOverlaps("ModePill:$mainText", listOf("main" to main, "sub" to sub))
        }

        // Worst-case RESUME saved board button & PLAY CTA
        val resumeText = "RESUME ${BoardPreset.WILDFLOWER_FIELD.label.uppercase(Locale.US)} (99:59)"
        val resumeLabel = centeredBox(resumeText, MeadowLayout.resumeSavedRect.centerX, MeadowLayout.resumeSavedRect.centerY, MeadowTypography.BUTTON_RESUME)
        val playLabel = centeredBox("PLAY MEADOW", MeadowLayout.playButtonRect.centerX, MeadowLayout.playButtonRect.centerY, MeadowTypography.CTA_HERO)
        assertTrue("Resume label $resumeLabel must fit ${MeadowLayout.resumeSavedRect}", inside(resumeLabel, MeadowLayout.resumeSavedRect, padX = 12f, padY = 8f))
        assertTrue("Play label $playLabel must fit ${MeadowLayout.playButtonRect}", inside(playLabel, MeadowLayout.playButtonRect, padX = 12f, padY = 8f))

        assertNoOverlaps(
            "ReadyHeaderAndRows",
            listOf(
                "title" to title,
                "subtitle" to subtitle,
                "settingsBtn" to MeadowLayout.settingsIconRect,
                "aboutBtn" to MeadowLayout.aboutIconRect,
                "small" to MeadowLayout.presetSmallRect,
            ),
        )
    }

    @Test
    fun settingsModalTextAndControlsFitWithoutOverlap() {
        val card = MeadowLayout.settingsCard
        val controls = listOf(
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
        )
        assertControlsInCard("Settings", card, controls)

        val title = leftBox("SETTINGS", card.x + 24f, MeadowLayout.settingsTitleY, MeadowTypography.TITLE_MODAL)
        val closeX = centeredBox("X", MeadowLayout.settingsCloseRect.centerX, MeadowLayout.settingsCloseRect.centerY, MeadowTypography.BUTTON_SECONDARY)
        assertTrue("Settings title $title must sit inside card $card", inside(title, card, padX = 16f, padY = 16f))
        assertTrue("Settings X $closeX must fit ${MeadowLayout.settingsCloseRect}", inside(closeX, MeadowLayout.settingsCloseRect, padX = 8f, padY = 8f))
        assertFalse("Settings title overlaps close button", title.overlaps(MeadowLayout.settingsCloseRect))

        val labelInset = MeadowLayout.SETTINGS_ROW_LABEL_INSET
        val valueInset = MeadowLayout.SETTINGS_ROW_INSET
        val rows = listOf(
            Triple(MeadowLayout.settingsSoundRect, "Sound Effects", "OFF"),
            Triple(MeadowLayout.settingsMusicRect, "Music", "OFF"),
            Triple(MeadowLayout.settingsHapticsRect, "Haptics", "OFF"),
            Triple(MeadowLayout.settingsThemeRect, "Theme", "Sunny Day"),
            Triple(MeadowLayout.settingsReducedMotionRect, "Reduced Motion", "OFF"),
            Triple(MeadowLayout.settingsLongPressRect, "Long-Press Flag", LongPressSpeed.NORMAL.label),
            Triple(MeadowLayout.settingsChordRect, "Tap-to-Chord", "OFF"),
        )
        for ((row, label, value) in rows) {
            val lBox = leftBox(label, row.x + labelInset, row.centerY, MeadowTypography.ROW_LABEL)
            val vBox = rightBox(value, row.right - valueInset, row.centerY, MeadowTypography.ROW_LABEL)
            assertTrue("'$label' $lBox must fit $row", inside(lBox, row, padX = 10f, padY = 8f))
            assertTrue("'$value' $vBox must fit $row", inside(vBox, row, padX = 10f, padY = 8f))
            assertTrue(
                "'$label' (${lBox.right}) must clear '$value' (${vBox.x}) by >= 16",
                lBox.right <= vBox.x - 16f,
            )
        }
        val chevronRows = listOf(
            MeadowLayout.settingsResetBestRect to "Reset Best Times",
            MeadowLayout.settingsAboutRect to "About Meadow Minesweeper",
        )
        for ((row, label) in chevronRows) {
            val lBox = leftBox(label, row.x + labelInset, row.centerY, MeadowTypography.ROW_LABEL)
            val chevLeft = row.right - MeadowUiControls.SETTINGS_CHEVRON_RIGHT_INSET - 8f
            assertTrue("'$label' $lBox must fit $row", inside(lBox, row, padX = 10f, padY = 8f))
            assertTrue("'$label' (${lBox.right}) must clear chevron ($chevLeft) by >= 16", lBox.right <= chevLeft - 16f)
        }

        val done = centeredBox("DONE", MeadowLayout.settingsDoneRect.centerX, MeadowLayout.settingsDoneRect.centerY, MeadowTypography.CTA_PRIMARY)
        assertTrue("DONE $done must fit ${MeadowLayout.settingsDoneRect}", inside(done, MeadowLayout.settingsDoneRect, padX = 12f, padY = 8f))
    }

    @Test
    fun aboutModalTextTrustPillAndButtonsFitWithoutOverlap() {
        val card = MeadowLayout.aboutCard
        val pill = MeadowLayout.aboutTrustPillRect
        assertEquals("About trust pill width should be 380", 380f, pill.w, 0.01f)
        assertEquals("About trust pill height should be 36", 36f, pill.h, 0.01f)

        val controls = listOf(
            MeadowLayout.aboutCloseIconRect,
            MeadowLayout.aboutRateRect,
            MeadowLayout.aboutPrivacyRect,
            MeadowLayout.aboutCloseRect,
        )
        assertControlsInCard("About", card, controls)

        val cx = card.centerX
        val logo = LayoutRect(cx - MeadowLayout.ABOUT_LOGO_SIZE * 0.5f, MeadowLayout.aboutLogoY, MeadowLayout.ABOUT_LOGO_SIZE, MeadowLayout.ABOUT_LOGO_SIZE)
        val name = centeredBox("MEADOW MINESWEEPER", cx, MeadowLayout.aboutNameY, MeadowTypography.ABOUT_APP_NAME)
        val version = centeredBox("v10.10.10 (1000)", cx, MeadowLayout.aboutVersionY, MeadowTypography.BODY_EMPHASIS)
        val tagline = centeredBox("Cozy no-guess wildflower minesweeper", cx, MeadowLayout.aboutTaglineY, MeadowTypography.SUBTITLE)
        val trust = centeredBox("Offline - Ad-free - No data collected", pill.centerX, pill.centerY, MeadowTypography.SUBTITLE)
        val license = centeredBox("MIT License - Happy Puppy Apps", cx, MeadowLayout.aboutLicenseY, MeadowTypography.CAPTION)

        for ((label, box) in listOf("logo" to logo, "name" to name, "version" to version, "tagline" to tagline, "pill" to pill, "license" to license)) {
            assertTrue("About $label $box must sit inside card $card", inside(box, card, padX = 16f, padY = 16f))
        }
        assertTrue("About trust text $trust must fit pill $pill", inside(trust, pill, padX = 16f, padY = 6f))

        val buttons = listOf(
            Triple(MeadowLayout.aboutRateRect, "RATE ON PLAY", MeadowTypography.BUTTON_SECONDARY),
            Triple(MeadowLayout.aboutPrivacyRect, "PRIVACY POLICY", MeadowTypography.BUTTON_SECONDARY),
            Triple(MeadowLayout.aboutCloseRect, "CLOSE", MeadowTypography.CTA_PRIMARY),
        )
        for ((rect, label, scale) in buttons) {
            val box = centeredBox(label, rect.centerX, rect.centerY, scale)
            assertTrue("About '$label' $box must fit $rect", inside(box, rect, padX = 12f, padY = 8f))
        }

        assertNoOverlaps(
            "AboutStack",
            listOf(
                "closeIcon" to MeadowLayout.aboutCloseIconRect,
                "logo" to logo,
                "name" to name,
                "version" to version,
                "tagline" to tagline,
                "trustPill" to pill,
                "license" to license,
                "rate" to MeadowLayout.aboutRateRect,
                "privacy" to MeadowLayout.aboutPrivacyRect,
                "close" to MeadowLayout.aboutCloseRect,
            ),
        )
    }

    @Test
    fun pauseEndAndResetConfirmModalsFitWithoutOverlap() {
        // Pause modal
        val pCard = MeadowLayout.pauseCard
        assertControlsInCard(
            "Pause",
            pCard,
            listOf(
                MeadowLayout.pauseResumeRect,
                MeadowLayout.pauseRestartRect,
                MeadowLayout.pauseSettingsRect,
                MeadowLayout.pauseMenuRect,
            ),
        )
        val pTitle = centeredBox("PAUSED", pCard.centerX, MeadowLayout.pauseTitleY, MeadowTypography.TITLE_LARGE)
        val pSub = centeredBox("Wildflower Field  |  99:59", pCard.centerX, MeadowLayout.pauseSubtitleY, MeadowTypography.SUBTITLE)
        assertTrue("Pause title $pTitle inside $pCard", inside(pTitle, pCard, padX = 16f, padY = 16f))
        assertTrue("Pause sub $pSub inside $pCard", inside(pSub, pCard, padX = 16f, padY = 16f))
        assertNoOverlaps("Pause", listOf("title" to pTitle, "sub" to pSub, "resume" to MeadowLayout.pauseResumeRect))
        for ((rect, label, scale) in listOf(
            Triple(MeadowLayout.pauseResumeRect, "RESUME", MeadowTypography.CTA_PRIMARY),
            Triple(MeadowLayout.pauseRestartRect, "RESTART BOARD", MeadowTypography.BUTTON_SECONDARY),
            Triple(MeadowLayout.pauseSettingsRect, "SETTINGS", MeadowTypography.BUTTON_SECONDARY),
            Triple(MeadowLayout.pauseMenuRect, "MAIN MENU", MeadowTypography.BUTTON_SECONDARY),
        )) {
            val box = centeredBox(label, rect.centerX, rect.centerY, scale)
            assertTrue("Pause '$label' $box must fit $rect", inside(box, rect, padX = 12f, padY = 8f))
        }

        // End modal (both Victory worst-case medals and Game Over)
        val eCard = MeadowLayout.endCard
        assertControlsInCard(
            "End",
            eCard,
            listOf(MeadowLayout.endPrimaryRect, MeadowLayout.endSecondaryRect, MeadowLayout.endMenuRect),
        )
        val hero = LayoutRect(eCard.centerX - MeadowLayout.END_HERO_SIZE * 0.5f, MeadowLayout.endHeroY, MeadowLayout.END_HERO_SIZE, MeadowLayout.END_HERO_SIZE)
        val winTitle = centeredBox("MEADOW CLEARED!", eCard.centerX, MeadowLayout.endTitleY, MeadowTypography.TITLE_MODAL)
        val loseTitle = centeredBox("SLEEPY BEE WOKEN!", eCard.centerX, MeadowLayout.endTitleY, MeadowTypography.TITLE_MODAL)
        val timeLine = centeredBox("Time: 99:59   Best: 99:59", eCard.centerX, MeadowLayout.endTimeY, MeadowTypography.BODY_EMPHASIS)
        val summary = centeredBox("Wildflower Field  |  Cozy", eCard.centerX, MeadowLayout.endSummaryY, MeadowTypography.SUBTITLE)
        val newBest = centeredBox("NEW BEST TIME!", eCard.centerX, MeadowLayout.endSummaryY, MeadowTypography.BODY_EMPHASIS)
        val worstMedals = listOf(MeadowMedal.CLEAN_CLEAR, MeadowMedal.UNTOUCHED, MeadowMedal.SELF_GUIDED).joinToString(" | ") { it.label }
        val winDetail = centeredBox("Streak: 99  |  $worstMedals", eCard.centerX, MeadowLayout.endDetailY, MeadowTypography.CAPTION)
        val loseDetail = centeredBox("Flagged 64 of 64 sleepy bees", eCard.centerX, MeadowLayout.endDetailY, MeadowTypography.CAPTION)

        for ((name, box) in listOf(
            "hero" to hero,
            "winTitle" to winTitle,
            "loseTitle" to loseTitle,
            "time" to timeLine,
            "summary" to summary,
            "newBest" to newBest,
            "winDetail" to winDetail,
            "loseDetail" to loseDetail,
        )) {
            assertTrue("End $name $box must sit inside card $eCard", inside(box, eCard, padX = 16f, padY = 16f))
        }
        assertNoOverlaps("EndWin", listOf("hero" to hero, "title" to winTitle, "time" to timeLine, "newBest" to newBest, "detail" to winDetail, "primary" to MeadowLayout.endPrimaryRect))
        assertNoOverlaps("EndLose", listOf("hero" to hero, "title" to loseTitle, "time" to timeLine, "summary" to summary, "detail" to loseDetail, "primary" to MeadowLayout.endPrimaryRect))
        for ((rect, label, scale) in listOf(
            Triple(MeadowLayout.endPrimaryRect, "PLAY AGAIN", MeadowTypography.CTA_PRIMARY),
            Triple(MeadowLayout.endPrimaryRect, "TRY AGAIN", MeadowTypography.CTA_PRIMARY),
            Triple(MeadowLayout.endSecondaryRect, "CHANGE BOARD", MeadowTypography.BUTTON_SECONDARY),
            Triple(MeadowLayout.endSecondaryRect, "NEW MEADOW", MeadowTypography.BUTTON_SECONDARY),
            Triple(MeadowLayout.endMenuRect, "MAIN MENU", MeadowTypography.BUTTON_SECONDARY),
        )) {
            val box = centeredBox(label, rect.centerX, rect.centerY, scale)
            assertTrue("End '$label' $box must fit $rect", inside(box, rect, padX = 12f, padY = 8f))
        }

        // Reset Confirm modal
        val rCard = MeadowLayout.resetConfirmCard
        assertControlsInCard("ResetConfirm", rCard, listOf(MeadowLayout.resetCancelRect, MeadowLayout.resetConfirmRect))
        val rTitle = centeredBox("RESET BEST TIMES?", rCard.centerX, MeadowLayout.resetTitleY, MeadowTypography.TITLE_MODAL)
        val rLine1 = centeredBox("Clears saved best times for all", rCard.centerX, MeadowLayout.resetBodyLine1Y, MeadowTypography.SUBTITLE)
        val rLine2 = centeredBox("Cozy and Pure boards.", rCard.centerX, MeadowLayout.resetBodyLine2Y, MeadowTypography.SUBTITLE)
        val rCancel = centeredBox("CANCEL", MeadowLayout.resetCancelRect.centerX, MeadowLayout.resetCancelRect.centerY, MeadowTypography.CTA_DIALOG)
        val rReset = centeredBox("RESET", MeadowLayout.resetConfirmRect.centerX, MeadowLayout.resetConfirmRect.centerY, MeadowTypography.CTA_DIALOG)
        for ((name, box) in listOf("title" to rTitle, "line1" to rLine1, "line2" to rLine2)) {
            assertTrue("Reset $name $box must sit inside $rCard", inside(box, rCard, padX = 16f, padY = 16f))
        }
        assertTrue("CANCEL $rCancel must fit ${MeadowLayout.resetCancelRect}", inside(rCancel, MeadowLayout.resetCancelRect, padX = 12f, padY = 8f))
        assertTrue("RESET $rReset must fit ${MeadowLayout.resetConfirmRect}", inside(rReset, MeadowLayout.resetConfirmRect, padX = 12f, padY = 8f))
        assertNoOverlaps("ResetConfirm", listOf("title" to rTitle, "line1" to rLine1, "line2" to rLine2, "cancel" to MeadowLayout.resetCancelRect, "reset" to MeadowLayout.resetConfirmRect))
    }

    @Test
    fun hudBottomBarHintBannerAndIntroTextFitWithoutOverlap() {
        // Top HUD
        val beeR = MeadowLayout.beeBadgeRect
        val beeIcon = LayoutRect(beeR.x + 8f, beeR.centerY - 17f, 34f, 34f)
        val beeCount = leftBox("64", beeR.x + 50f, beeR.centerY, MeadowTypography.HUD_COUNTER)
        assertTrue("Bee count $beeCount fits $beeR", inside(beeCount, beeR, padX = 6f, padY = 6f))
        assertFalse("Bee icon overlaps count", beeIcon.overlaps(beeCount))

        val timeR = MeadowLayout.timerBadgeRect
        val timerText = centeredBox("99:59  COZY", timeR.centerX, timeR.centerY, MeadowTypography.HUD_TIMER)
        assertTrue("Timer $timerText fits $timeR", inside(timerText, timeR, padX = 10f, padY = 6f))

        // Bottom thumb bar
        val revR = MeadowLayout.revealTabRect
        val revIcon = LayoutRect(revR.x + 12f, revR.centerY - 13f, 26f, 26f)
        val revText = leftBox("REVEAL", revR.x + 44f, revR.centerY, MeadowTypography.HUD_ACTION)
        assertTrue("REVEAL $revText fits $revR", inside(revText, revR, padX = 6f, padY = 8f))
        assertFalse("REVEAL icon overlaps text", revIcon.overlaps(revText))

        val flgR = MeadowLayout.flagTabRect
        val flgIcon = LayoutRect(flgR.x + 12f, flgR.centerY - 13f, 26f, 26f)
        val flgText = leftBox("FLAG", flgR.x + 46f, flgR.centerY, MeadowTypography.HUD_ACTION)
        assertTrue("FLAG $flgText fits $flgR", inside(flgText, flgR, padX = 6f, padY = 8f))
        assertFalse("FLAG icon overlaps text", flgIcon.overlaps(flgText))

        val utilityChecks = listOf(
            Triple(MeadowLayout.hintButtonRect, "3", MeadowTypography.HUD_BADGE_COUNT),
            Triple(MeadowLayout.shieldBadgeRect, "1", MeadowTypography.HUD_BADGE_COUNT),
            Triple(MeadowLayout.fitViewButtonRect, "FIT", MeadowTypography.HUD_FIT_LABEL),
        )
        for ((rect, text, scale) in utilityChecks) {
            val icon = LayoutRect(rect.centerX - 15f, rect.y + 26f, 30f, 30f)
            val label = centeredBox(text, rect.centerX, rect.y + 13f, scale)
            assertTrue("'$text' $label must fit $rect", inside(label, rect, padX = 6f, padY = 4f))
            assertFalse("'$text' icon overlaps label in $rect", icon.overlaps(label))
        }

        // Hint banner
        val banner = MeadowLayout.hintBannerRect
        val hintText = leftBox("Logic guarantees a safe flower here", banner.x + 48f, banner.centerY, MeadowTypography.SUBTITLE)
        assertTrue("Hint message $hintText must fit $banner", inside(hintText, banner, padX = 8f, padY = 6f))

        // Intro screen
        val world = LayoutRect(0f, 0f, MeadowLayout.WORLD_W, MeadowLayout.WORLD_H)
        val presents = centeredBox("HAPPY PUPPY APPS PRESENTS", 270f, 392f, MeadowTypography.SUBTITLE)
        val introTitle = centeredBox("MEADOW MINESWEEPER", 270f, 344f, MeadowTypography.TITLE_MODAL)
        val skip = centeredBox("TAP TO SKIP", 270f, 176f, MeadowTypography.CAPTION)
        for ((name, box) in listOf("presents" to presents, "introTitle" to introTitle, "skip" to skip)) {
            assertTrue("Intro $name $box inside world", inside(box, world, padX = 24f, padY = 24f))
        }
        assertNoOverlaps("Intro", listOf("presents" to presents, "title" to introTitle, "skip" to skip))
    }
}
