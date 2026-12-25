package com.happypuppy.meadowminesweeper.ui

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.meadowminesweeper.render.BoardCameraController
import com.happypuppy.meadowminesweeper.render.MeadowSprites
import com.happypuppy.meadowminesweeper.sim.ActionMode
import com.happypuppy.meadowminesweeper.sim.BoardPreset
import com.happypuppy.meadowminesweeper.sim.GamePhase
import com.happypuppy.meadowminesweeper.sim.GameSettings
import com.happypuppy.meadowminesweeper.sim.MeadowSimulation
import com.happypuppy.meadowminesweeper.sim.MeadowThemeId
import com.happypuppy.meadowminesweeper.sim.SavedBoardSnapshot
import java.util.Locale
import kotlin.math.roundToInt

enum class ActiveModal {
    NONE,
    SETTINGS,
    RESET_CONFIRM,
    ABOUT,
}

data class AppBuildInfo(
    val versionName: String,
    val versionCode: Long,
    val systemReducedMotion: Boolean = false,
    val systemReducedMotionProvider: () -> Boolean = { systemReducedMotion },
)

/**
 * Option A HUD, bottom thumb bar, INTRO splash, READY picker, PAUSED, VICTORY/GAME_OVER,
 * SETTINGS, RESET_CONFIRM, and ABOUT UI renderer.
 * Zero per-frame allocations in render paths.
 */
class MeadowHudAndModals(
    private val sprites: MeadowSprites,
    private val cameraCtrl: BoardCameraController,
) {
    private val layout = GlyphLayout()
    private val scratchColor = Color()
    private val scratchColor2 = Color()

    fun renderHudAndBottomBar(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        sim: MeadowSimulation,
        colors: ThemeGdxColors,
    ) {
        // Top HUD bar background
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.topHudBar, colors.surfaceHud, colors.borderSubtle, 16f, 2f)
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            MeadowLayout.beeBadgeRect.x,
            MeadowLayout.beeBadgeRect.y,
            MeadowLayout.beeBadgeRect.w,
            MeadowLayout.beeBadgeRect.h,
            12f,
            colors.surfaceCardElevated,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            MeadowLayout.timerBadgeRect.x,
            MeadowLayout.timerBadgeRect.y,
            MeadowLayout.timerBadgeRect.w,
            MeadowLayout.timerBadgeRect.h,
            12f,
            colors.surfaceCardElevated,
        )
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            MeadowLayout.pauseButtonRect.x,
            MeadowLayout.pauseButtonRect.y,
            MeadowLayout.pauseButtonRect.w,
            MeadowLayout.pauseButtonRect.h,
            12f,
            colors.surfaceCardElevated,
        )
        // Pause button bars
        MeadowUiIcons.drawPauseIcon(shapes, MeadowLayout.pauseButtonRect.centerX, MeadowLayout.pauseButtonRect.centerY, colors.textPrimary)

        // Bottom thumb bar container
        GameUiPrimitives.drawCard(shapes, MeadowLayout.bottomBar, colors.surfaceHud, colors.borderSubtle, 16f, 2f)

        // Reveal / Flag segmented tabs
        val revealActive = sim.actionMode == ActionMode.REVEAL
        GameUiPrimitives.drawCard(
            shapes,
            MeadowLayout.revealTabRect,
            if (revealActive) colors.accentPrimary else colors.surfaceCardElevated,
            if (revealActive) colors.accentPrimary else colors.borderSubtle,
            12f,
            1.5f,
        )
        GameUiPrimitives.drawCard(
            shapes,
            MeadowLayout.flagTabRect,
            if (!revealActive) colors.accentDanger else colors.surfaceCardElevated,
            if (!revealActive) colors.accentDanger else colors.borderSubtle,
            12f,
            1.5f,
        )

        // Hint, Shield, Fit buttons
        val hintReady = sim.cozyMode && sim.hintsRemaining > 0
        val shieldReady = sim.cozyMode && sim.honeyShieldsRemaining > 0
        val fitActive = !cameraCtrl.isAtFitView()

        GameUiPrimitives.drawCard(
            shapes,
            MeadowLayout.hintButtonRect,
            colors.surfaceCardElevated,
            if (hintReady) colors.accentHoney else colors.borderSubtle,
            12f,
            1.5f,
        )
        GameUiPrimitives.drawCard(
            shapes,
            MeadowLayout.shieldBadgeRect,
            colors.surfaceCardElevated,
            if (shieldReady) colors.accentHoney else colors.borderSubtle,
            12f,
            1.5f,
        )
        GameUiPrimitives.drawCard(
            shapes,
            MeadowLayout.fitViewButtonRect,
            colors.surfaceCardElevated,
            if (fitActive) colors.accentPrimary else colors.borderSubtle,
            12f,
            1.5f,
        )
        shapes.end()

        // HUD & Bottom bar sprites + labels
        batch.begin()
        batch.setColor(1f, 1f, 1f, 1f)
        val beeR = MeadowLayout.beeBadgeRect
        batch.draw(sprites.beeSleeping, beeR.x + 8f, beeR.centerY - 17f, 34f, 34f)
        GameUiPrimitives.drawLeftText(
            batch = batch,
            font = sprites.font,
            layout = layout,
            text = sim.beesRemaining.toString(),
            leftX = beeR.x + 50f,
            centerY = beeR.centerY,
            scale = MeadowTypography.HUD_COUNTER,
            color = colors.textPrimary,
        )

        val timeR = MeadowLayout.timerBadgeRect
        val modeTag = if (sim.cozyMode) "COZY" else "PURE"
        GameUiPrimitives.drawCenteredText(
            batch = batch,
            font = sprites.font,
            layout = layout,
            text = "${formatTime(sim.elapsedSeconds)}  $modeTag",
            centerX = timeR.centerX,
            centerY = timeR.centerY,
            scale = MeadowTypography.HUD_TIMER,
            color = colors.textPrimary,
        )

        // Bottom Reveal / Flag icons & labels
        val revR = MeadowLayout.revealTabRect
        batch.draw(sprites.flowerDaisy, revR.x + 12f, revR.centerY - 13f, 26f, 26f)
        GameUiPrimitives.drawLeftText(
            batch = batch,
            font = sprites.font,
            layout = layout,
            text = "REVEAL",
            leftX = revR.x + 44f,
            centerY = revR.centerY,
            scale = MeadowTypography.HUD_ACTION,
            color = if (revealActive) colors.textOnAccentPrimary else colors.textPrimary,
        )

        val flgR = MeadowLayout.flagTabRect
        batch.draw(sprites.markerFlag, flgR.x + 12f, flgR.centerY - 13f, 26f, 26f)
        GameUiPrimitives.drawLeftText(
            batch = batch,
            font = sprites.font,
            layout = layout,
            text = "FLAG",
            leftX = flgR.x + 46f,
            centerY = flgR.centerY,
            scale = MeadowTypography.HUD_ACTION,
            color = if (!revealActive) colors.textOnAccentDanger else colors.textPrimary,
        )

        // Hint button icon + count
        val hR = MeadowLayout.hintButtonRect
        batch.setColor(1f, 1f, 1f, if (hintReady) 1f else 0.35f)
        batch.draw(sprites.iconFirefly, hR.centerX - 15f, hR.y + 26f, 30f, 30f)
        batch.setColor(1f, 1f, 1f, 1f)
        GameUiPrimitives.drawCenteredText(
            batch = batch,
            font = sprites.font,
            layout = layout,
            text = if (sim.cozyMode) "${sim.hintsRemaining}" else "-",
            centerX = hR.centerX,
            centerY = hR.y + 13f,
            scale = MeadowTypography.HUD_BADGE_COUNT,
            color = if (hintReady) colors.textPrimary else colors.textSecondary,
        )

        // Shield pill icon + count
        val sR = MeadowLayout.shieldBadgeRect
        batch.setColor(1f, 1f, 1f, if (shieldReady) 1f else 0.35f)
        batch.draw(sprites.iconHoneyJar, sR.centerX - 15f, sR.y + 26f, 30f, 30f)
        batch.setColor(1f, 1f, 1f, 1f)
        GameUiPrimitives.drawCenteredText(
            batch = batch,
            font = sprites.font,
            layout = layout,
            text = if (sim.cozyMode) "${sim.honeyShieldsRemaining}" else "-",
            centerX = sR.centerX,
            centerY = sR.y + 13f,
            scale = MeadowTypography.HUD_BADGE_COUNT,
            color = if (shieldReady) colors.textPrimary else colors.textSecondary,
        )

        // Fit View button
        val fR = MeadowLayout.fitViewButtonRect
        batch.setColor(1f, 1f, 1f, if (fitActive) 1f else 0.40f)
        batch.draw(sprites.iconFitView, fR.centerX - 15f, fR.y + 26f, 30f, 30f)
        batch.setColor(1f, 1f, 1f, 1f)
        GameUiPrimitives.drawCenteredText(
            batch = batch,
            font = sprites.font,
            layout = layout,
            text = "FIT",
            centerX = fR.centerX,
            centerY = fR.y + 13f,
            scale = MeadowTypography.HUD_FIT_LABEL,
            color = if (fitActive) colors.textPrimary else colors.textSecondary,
        )
        batch.end()
    }

    fun renderReadyOverlay(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        selectedPreset: BoardPreset,
        cozyMode: Boolean,
        dailyCompletedToday: Boolean,
        dailyStreak: Int,
        savedSnapshot: SavedBoardSnapshot?,
        bestTimeLookup: (BoardPreset, Boolean) -> Float?,
        colors: ThemeGdxColors,
    ) {
        GameUiPrimitives.drawModalBackdropAndCard(
            shapes,
            leftX,
            bottomY,
            worldW,
            worldH,
            MeadowLayout.readyCard,
            colors,
            colors.borderSubtle,
        )

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.settingsIconRect, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)
        MeadowUiIcons.drawGearIcon(
            shapes = shapes,
            cx = MeadowLayout.settingsIconRect.centerX,
            cy = MeadowLayout.settingsIconRect.centerY,
            color = colors.textPrimary,
            bgCutout = colors.surfaceCardElevated,
            scale = 0.96f,
        )
        GameUiPrimitives.drawCard(shapes, MeadowLayout.aboutIconRect, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)
        MeadowUiIcons.drawInfoIcon(
            shapes = shapes,
            cx = MeadowLayout.aboutIconRect.centerX,
            cy = MeadowLayout.aboutIconRect.centerY,
            color = colors.textPrimary,
            bgCutout = colors.surfaceCardElevated,
            scale = 0.96f,
        )

        val presets = listOf(
            BoardPreset.SMALL_PATCH to MeadowLayout.presetSmallRect,
            BoardPreset.WILDFLOWER_FIELD to MeadowLayout.presetFieldRect,
            BoardPreset.GRAND_MEADOW to MeadowLayout.presetGrandRect,
            BoardPreset.DAILY_MEADOW to MeadowLayout.presetDailyRect,
        )
        for ((preset, rect) in presets) {
            val selected = preset == selectedPreset
            GameUiPrimitives.drawCard(
                shapes,
                rect,
                colors.surfaceCardElevated,
                if (selected) colors.accentPrimary else colors.borderSubtle,
                12f,
                if (selected) 2.5f else 1.5f,
            )
        }

        // Cozy / Pure segmented switch
        GameUiPrimitives.drawCard(
            shapes,
            MeadowLayout.cozyModeRect,
            if (cozyMode) colors.accentPrimary else colors.surfaceCardElevated,
            if (cozyMode) colors.accentPrimary else colors.borderSubtle,
            12f,
            1.5f,
        )
        GameUiPrimitives.drawCard(
            shapes,
            MeadowLayout.pureModeRect,
            if (!cozyMode) colors.accentPrimary else colors.surfaceCardElevated,
            if (!cozyMode) colors.accentPrimary else colors.borderSubtle,
            12f,
            1.5f,
        )

        if (savedSnapshot != null) {
            GameUiPrimitives.drawCard(
                shapes,
                MeadowLayout.resumeSavedRect,
                colors.surfaceCardElevated,
                colors.accentHoney,
                12f,
                2f,
            )
        }

        GameUiPrimitives.drawCard(
            shapes,
            MeadowLayout.playButtonRect,
            colors.accentPrimary,
            colors.accentPrimary,
            14f,
            2f,
        )
        shapes.end()

        batch.begin()
        batch.setColor(1f, 1f, 1f, 1f)
        GameUiPrimitives.drawLeftText(
            batch,
            sprites.font,
            layout,
            "MEADOW MINESWEEPER",
            MeadowLayout.readyHeaderLeftX,
            MeadowLayout.readyTitleY,
            MeadowTypography.TITLE_READY,
            colors.textPrimary,
        )
        GameUiPrimitives.drawLeftText(
            batch,
            sprites.font,
            layout,
            "Cozy No-Guess Wildflower Puzzle",
            MeadowLayout.readyHeaderLeftX,
            MeadowLayout.readySubtitleY,
            MeadowTypography.SUBTITLE,
            colors.textSecondary,
        )

        for ((preset, rect) in presets) {
            val selected = preset == selectedPreset
            val iconTex = when (preset) {
                BoardPreset.SMALL_PATCH -> sprites.flowerDaisy
                BoardPreset.WILDFLOWER_FIELD -> sprites.flowerTulip
                BoardPreset.GRAND_MEADOW -> sprites.flowerLavender
                BoardPreset.DAILY_MEADOW -> sprites.flowerButtercup
            }
            batch.draw(iconTex, rect.x + 14f, rect.centerY - 20f, 40f, 40f)
            GameUiPrimitives.drawLeftText(
                batch,
                sprites.font,
                layout,
                preset.label,
                rect.x + 66f,
                rect.centerY + 13f,
                MeadowTypography.ROW_LABEL,
                if (selected) colors.accentPrimary else colors.textPrimary,
            )
            val subtitle = if (preset.isDaily) {
                val status = if (dailyCompletedToday) "Done Today" else "12x16  30 Bees"
                "$status  |  Streak: $dailyStreak"
            } else {
                "${preset.cols}x${preset.rows}  |  ${preset.bees} Bees"
            }
            GameUiPrimitives.drawLeftText(
                batch,
                sprites.font,
                layout,
                subtitle,
                rect.x + 66f,
                rect.centerY - 13f,
                MeadowTypography.CAPTION,
                colors.textSecondary,
            )
            val best = bestTimeLookup(preset, cozyMode)
            val bestText = if (best != null) "Best ${formatTime(best)}" else "--:--"
            GameUiPrimitives.drawRightText(
                batch,
                sprites.font,
                layout,
                bestText,
                rect.right - 16f,
                rect.centerY,
                MeadowTypography.SUBTITLE,
                if (best != null) colors.accentHoney else colors.textSecondary,
            )
        }

        val cozyMainColor = if (cozyMode) colors.textOnAccentPrimary else colors.textPrimary
        val cozySubColor = if (cozyMode) colors.textOnAccentPrimary else colors.textSecondary
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "COZY",
            MeadowLayout.cozyModeRect.centerX,
            MeadowLayout.cozyModeRect.centerY + 12f,
            MeadowTypography.BUTTON_SECONDARY,
            cozyMainColor,
        )
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "Shield + Hint",
            MeadowLayout.cozyModeRect.centerX,
            MeadowLayout.cozyModeRect.centerY - 12f,
            MeadowTypography.CAPTION,
            cozySubColor,
        )

        val pureMainColor = if (!cozyMode) colors.textOnAccentPrimary else colors.textPrimary
        val pureSubColor = if (!cozyMode) colors.textOnAccentPrimary else colors.textSecondary
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "PURE",
            MeadowLayout.pureModeRect.centerX,
            MeadowLayout.pureModeRect.centerY + 12f,
            MeadowTypography.BUTTON_SECONDARY,
            pureMainColor,
        )
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "Classic Rules",
            MeadowLayout.pureModeRect.centerX,
            MeadowLayout.pureModeRect.centerY - 12f,
            MeadowTypography.CAPTION,
            pureSubColor,
        )

        if (savedSnapshot != null) {
            GameUiPrimitives.drawCenteredText(
                batch,
                sprites.font,
                layout,
                "RESUME ${savedSnapshot.preset.label.uppercase(Locale.US)} (${formatTime(savedSnapshot.elapsedSeconds)})",
                MeadowLayout.resumeSavedRect.centerX,
                MeadowLayout.resumeSavedRect.centerY,
                MeadowTypography.BUTTON_RESUME,
                colors.textPrimary,
            )
        }

        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "PLAY MEADOW",
            MeadowLayout.playButtonRect.centerX,
            MeadowLayout.playButtonRect.centerY,
            MeadowTypography.CTA_HERO,
            colors.textOnAccentPrimary,
        )
        batch.end()
    }

    fun renderPauseOverlay(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        sim: MeadowSimulation,
        colors: ThemeGdxColors,
    ) {
        GameUiPrimitives.drawModalBackdropAndCard(
            shapes,
            leftX,
            bottomY,
            worldW,
            worldH,
            MeadowLayout.pauseCard,
            colors,
            colors.accentPrimary,
        )
        val iconD = 18f
        val iconGap = MeadowUiControls.ICON_LABEL_GAP
        val restartStartX = MeadowLayout.pauseRestartRect.centerX - (iconD + iconGap + measureTextWidth("RESTART BOARD", MeadowTypography.BUTTON_SECONDARY)) * 0.5f
        val settingsStartX = MeadowLayout.pauseSettingsRect.centerX - (iconD + iconGap + measureTextWidth("SETTINGS", MeadowTypography.BUTTON_SECONDARY)) * 0.5f
        val menuStartX = MeadowLayout.pauseMenuRect.centerX - (iconD + iconGap + measureTextWidth("MAIN MENU", MeadowTypography.BUTTON_SECONDARY)) * 0.5f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.pauseResumeRect, colors.accentPrimary, colors.accentPrimary, 12f, 2f)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.pauseRestartRect, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.pauseSettingsRect, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.pauseMenuRect, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)
        MeadowUiIcons.drawRestartIcon(shapes, restartStartX + iconD * 0.5f, MeadowLayout.pauseRestartRect.centerY, colors.textPrimary, scale = 0.78f)
        MeadowUiIcons.drawGearIcon(shapes, settingsStartX + iconD * 0.5f, MeadowLayout.pauseSettingsRect.centerY, colors.textPrimary, colors.surfaceCardElevated, scale = 0.76f)
        MeadowUiIcons.drawHomeIcon(shapes, menuStartX + iconD * 0.5f, MeadowLayout.pauseMenuRect.centerY, colors.textPrimary, colors.surfaceCardElevated, scale = 0.76f)
        shapes.end()

        batch.begin()
        val c = MeadowLayout.pauseCard
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PAUSED", c.centerX, MeadowLayout.pauseTitleY, MeadowTypography.TITLE_LARGE, colors.textPrimary)
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "${sim.preset.label}  |  ${formatTime(sim.elapsedSeconds)}",
            c.centerX,
            MeadowLayout.pauseSubtitleY,
            MeadowTypography.SUBTITLE,
            colors.textSecondary,
        )
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESUME", MeadowLayout.pauseResumeRect.centerX, MeadowLayout.pauseResumeRect.centerY, MeadowTypography.CTA_PRIMARY, colors.textOnAccentPrimary)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "RESTART BOARD", restartStartX + iconD + iconGap, MeadowLayout.pauseRestartRect.centerY, MeadowTypography.BUTTON_SECONDARY, colors.textPrimary)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "SETTINGS", settingsStartX + iconD + iconGap, MeadowLayout.pauseSettingsRect.centerY, MeadowTypography.BUTTON_SECONDARY, colors.textPrimary)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "MAIN MENU", menuStartX + iconD + iconGap, MeadowLayout.pauseMenuRect.centerY, MeadowTypography.BUTTON_SECONDARY, colors.textPrimary)
        batch.end()
    }

    fun renderEndOverlay(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        sim: MeadowSimulation,
        bestTime: Float?,
        dailyStreak: Int,
        colors: ThemeGdxColors,
    ) {
        val isWin = sim.phase == GamePhase.VICTORY
        val border = if (isWin) colors.accentPrimary else colors.accentDanger
        GameUiPrimitives.drawModalBackdropAndCard(
            shapes,
            leftX,
            bottomY,
            worldW,
            worldH,
            MeadowLayout.endCard,
            colors,
            border,
        )
        val iconD = 18f
        val iconGap = MeadowUiControls.ICON_LABEL_GAP
        val menuStartX = MeadowLayout.endMenuRect.centerX - (iconD + iconGap + measureTextWidth("MAIN MENU", MeadowTypography.BUTTON_SECONDARY)) * 0.5f

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.endPrimaryRect, colors.accentPrimary, colors.accentPrimary, 12f, 2f)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.endSecondaryRect, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.endMenuRect, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)
        MeadowUiIcons.drawHomeIcon(shapes, menuStartX + iconD * 0.5f, MeadowLayout.endMenuRect.centerY, colors.textPrimary, colors.surfaceCardElevated, scale = 0.76f)
        shapes.end()

        batch.begin()
        batch.setColor(1f, 1f, 1f, 1f)
        val c = MeadowLayout.endCard
        val heroTex = if (isWin) sprites.flowerDaisy else sprites.beeStartled
        val heroSize = MeadowLayout.END_HERO_SIZE
        batch.draw(heroTex, c.centerX - heroSize * 0.5f, MeadowLayout.endHeroY, heroSize, heroSize)

        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            if (isWin) "MEADOW CLEARED!" else "SLEEPY BEE WOKEN!",
            c.centerX,
            MeadowLayout.endTitleY,
            MeadowTypography.TITLE_MODAL,
            colors.textPrimary,
        )

        val timeLine = "Time: ${formatTime(sim.elapsedSeconds)}   Best: ${if (bestTime != null) formatTime(bestTime) else "--:--"}"
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, timeLine, c.centerX, MeadowLayout.endTimeY, MeadowTypography.BODY_EMPHASIS, colors.textPrimary)

        if (isWin && sim.lastWinIsNewBest) {
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "NEW BEST TIME!", c.centerX, MeadowLayout.endSummaryY, MeadowTypography.BODY_EMPHASIS, colors.accentHoney)
        } else {
            val modeSummary = "${sim.preset.label}  |  ${if (sim.cozyMode) "Cozy" else "Pure"}"
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, modeSummary, c.centerX, MeadowLayout.endSummaryY, MeadowTypography.SUBTITLE, colors.textSecondary)
        }

        val detailLine = if (isWin) {
            val medalNames = if (sim.lastEarnedMedals.isEmpty()) "Cleared" else sim.lastEarnedMedals.joinToString(" | ") { it.label }
            if (sim.preset.isDaily) "Streak: $dailyStreak  |  $medalNames" else medalNames
        } else {
            "Flagged ${sim.flaggedCount} of ${sim.totalBees} sleepy bees"
        }
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, detailLine, c.centerX, MeadowLayout.endDetailY, MeadowTypography.CAPTION, colors.textSecondary)

        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            if (isWin) "PLAY AGAIN" else "TRY AGAIN",
            MeadowLayout.endPrimaryRect.centerX,
            MeadowLayout.endPrimaryRect.centerY,
            MeadowTypography.CTA_PRIMARY,
            colors.textOnAccentPrimary,
        )
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            if (isWin) "CHANGE BOARD" else "NEW MEADOW",
            MeadowLayout.endSecondaryRect.centerX,
            MeadowLayout.endSecondaryRect.centerY,
            MeadowTypography.BUTTON_SECONDARY,
            colors.textPrimary,
        )
        GameUiPrimitives.drawLeftText(
            batch,
            sprites.font,
            layout,
            "MAIN MENU",
            menuStartX + iconD + iconGap,
            MeadowLayout.endMenuRect.centerY,
            MeadowTypography.BUTTON_SECONDARY,
            colors.textPrimary,
        )
        batch.end()
    }

    fun renderSettingsOverlay(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        settings: GameSettings,
        colors: ThemeGdxColors,
    ) {
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, MeadowLayout.settingsCard, colors, colors.accentPrimary)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.settingsCloseRect, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)
        MeadowUiIcons.drawCloseIcon(shapes, MeadowLayout.settingsCloseRect.centerX, MeadowLayout.settingsCloseRect.centerY, colors.textPrimary, scale = 0.96f)
        val rows = listOf(
            MeadowLayout.settingsSoundRect,
            MeadowLayout.settingsMusicRect,
            MeadowLayout.settingsHapticsRect,
            MeadowLayout.settingsThemeRect,
            MeadowLayout.settingsReducedMotionRect,
            MeadowLayout.settingsLongPressRect,
            MeadowLayout.settingsChordRect,
            MeadowLayout.settingsResetBestRect,
            MeadowLayout.settingsAboutRect,
        )
        for (r in rows) {
            GameUiPrimitives.drawCard(shapes, r, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)
        }

        // Leading category icons with crisp muted/off states (theme-aware colors for Sunny Day + Twilight)
        val iconOx = MeadowUiControls.SETTINGS_ICON_OFFSET_X
        val chevInset = MeadowUiControls.SETTINGS_CHEVRON_RIGHT_INSET
        val bgCut = colors.surfaceCardElevated
        MeadowUiIcons.drawSpeakerIcon(
            shapes = shapes,
            cx = MeadowLayout.settingsSoundRect.x + iconOx,
            cy = MeadowLayout.settingsSoundRect.centerY,
            color = if (settings.soundEnabled) colors.accentPrimary else colors.textSecondary,
            slashColor = colors.accentDanger,
            muted = !settings.soundEnabled,
            scale = 0.88f,
        )
        MeadowUiIcons.drawMusicNoteIcon(
            shapes = shapes,
            cx = MeadowLayout.settingsMusicRect.x + iconOx,
            cy = MeadowLayout.settingsMusicRect.centerY,
            color = if (settings.musicEnabled) colors.accentPrimary else colors.textSecondary,
            slashColor = colors.accentDanger,
            muted = !settings.musicEnabled,
            scale = 0.88f,
        )
        MeadowUiIcons.drawHapticsIcon(
            shapes = shapes,
            cx = MeadowLayout.settingsHapticsRect.x + iconOx,
            cy = MeadowLayout.settingsHapticsRect.centerY,
            color = if (settings.hapticsEnabled) colors.accentPrimary else colors.textSecondary,
            bgCutout = bgCut,
            slashColor = colors.accentDanger,
            muted = !settings.hapticsEnabled,
            scale = 0.90f,
        )
        if (settings.theme == MeadowThemeId.SUNNY_DAY) {
            MeadowUiIcons.drawSunIcon(
                shapes = shapes,
                cx = MeadowLayout.settingsThemeRect.x + iconOx,
                cy = MeadowLayout.settingsThemeRect.centerY,
                color = colors.accentHoney,
                scale = 0.90f,
            )
        } else {
            MeadowUiIcons.drawMoonIcon(
                shapes = shapes,
                cx = MeadowLayout.settingsThemeRect.x + iconOx,
                cy = MeadowLayout.settingsThemeRect.centerY,
                color = colors.accentHoney,
                bgCutout = bgCut,
                scale = 0.90f,
            )
        }
        MeadowUiIcons.drawMotionIcon(
            shapes = shapes,
            cx = MeadowLayout.settingsReducedMotionRect.x + iconOx,
            cy = MeadowLayout.settingsReducedMotionRect.centerY,
            color = if (settings.reducedMotion) colors.accentPrimary else colors.textSecondary,
            reduced = settings.reducedMotion,
            scale = 0.90f,
        )
        MeadowUiIcons.drawInfoIcon(
            shapes = shapes,
            cx = MeadowLayout.settingsAboutRect.x + iconOx,
            cy = MeadowLayout.settingsAboutRect.centerY,
            color = colors.accentPrimary,
            bgCutout = bgCut,
            scale = 0.82f,
        )

        // Vector right chevrons (replaces literal font ">")
        MeadowUiIcons.drawChevronRightIcon(
            shapes = shapes,
            cx = MeadowLayout.settingsResetBestRect.right - chevInset,
            cy = MeadowLayout.settingsResetBestRect.centerY,
            color = colors.textSecondary,
            scale = 0.92f,
        )
        MeadowUiIcons.drawChevronRightIcon(
            shapes = shapes,
            cx = MeadowLayout.settingsAboutRect.right - chevInset,
            cy = MeadowLayout.settingsAboutRect.centerY,
            color = colors.textSecondary,
            scale = 0.92f,
        )

        GameUiPrimitives.drawCard(shapes, MeadowLayout.settingsDoneRect, colors.accentPrimary, colors.accentPrimary, 12f, 2f)
        shapes.end()

        batch.begin()
        val c = MeadowLayout.settingsCard
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "SETTINGS", c.x + 24f, MeadowLayout.settingsTitleY, MeadowTypography.TITLE_MODAL, colors.textPrimary)

        drawSettingRow(batch, MeadowLayout.settingsSoundRect, "Sound Effects", if (settings.soundEnabled) "ON" else "OFF", settings.soundEnabled, colors)
        drawSettingRow(batch, MeadowLayout.settingsMusicRect, "Music", if (settings.musicEnabled) "ON" else "OFF", settings.musicEnabled, colors)
        drawSettingRow(batch, MeadowLayout.settingsHapticsRect, "Haptics", if (settings.hapticsEnabled) "ON" else "OFF", settings.hapticsEnabled, colors)
        drawSettingRow(
            batch,
            MeadowLayout.settingsThemeRect,
            "Theme",
            if (settings.theme == MeadowThemeId.SUNNY_DAY) "Sunny Day" else "Twilight",
            settings.theme == MeadowThemeId.TWILIGHT_GARDEN,
            colors,
        )
        drawSettingRow(batch, MeadowLayout.settingsReducedMotionRect, "Reduced Motion", if (settings.reducedMotion) "ON" else "OFF", settings.reducedMotion, colors)
        drawSettingRow(batch, MeadowLayout.settingsLongPressRect, "Long-Press Flag", settings.longPressSpeed.label, settings.longPressSpeed.durationMs > 0, colors)
        drawSettingRow(batch, MeadowLayout.settingsChordRect, "Tap-to-Chord", if (settings.tapToChordEnabled) "ON" else "OFF", settings.tapToChordEnabled, colors)

        val labelInset = MeadowLayout.SETTINGS_ROW_LABEL_INSET
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "Reset Best Times", MeadowLayout.settingsResetBestRect.x + labelInset, MeadowLayout.settingsResetBestRect.centerY, MeadowTypography.ROW_LABEL, colors.accentDanger)
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "About Meadow Minesweeper", MeadowLayout.settingsAboutRect.x + labelInset, MeadowLayout.settingsAboutRect.centerY, MeadowTypography.ROW_LABEL, colors.textPrimary)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "DONE", MeadowLayout.settingsDoneRect.centerX, MeadowLayout.settingsDoneRect.centerY, MeadowTypography.CTA_PRIMARY, colors.textOnAccentPrimary)
        batch.end()
    }

    fun renderResetConfirmOverlay(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        colors: ThemeGdxColors,
    ) {
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, MeadowLayout.resetConfirmCard, colors, colors.accentDanger)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.resetCancelRect, colors.accentPrimary, colors.accentPrimary, 12f, 2f)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.resetConfirmRect, colors.accentDanger, colors.accentDanger, 12f, 2f)
        shapes.end()

        batch.begin()
        val c = MeadowLayout.resetConfirmCard
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET BEST TIMES?", c.centerX, MeadowLayout.resetTitleY, MeadowTypography.TITLE_MODAL, colors.textPrimary)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Clears saved best times for all", c.centerX, MeadowLayout.resetBodyLine1Y, MeadowTypography.SUBTITLE, colors.textSecondary)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Cozy and Pure boards.", c.centerX, MeadowLayout.resetBodyLine2Y, MeadowTypography.SUBTITLE, colors.textSecondary)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CANCEL", MeadowLayout.resetCancelRect.centerX, MeadowLayout.resetCancelRect.centerY, MeadowTypography.CTA_DIALOG, colors.textOnAccentPrimary)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET", MeadowLayout.resetConfirmRect.centerX, MeadowLayout.resetConfirmRect.centerY, MeadowTypography.CTA_DIALOG, colors.textOnAccentDanger)
        batch.end()
    }

    fun renderAboutOverlay(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        buildInfo: AppBuildInfo,
        colors: ThemeGdxColors,
    ) {
        val c = MeadowLayout.aboutCard
        val pill = MeadowLayout.aboutTrustPillRect
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, c, colors, colors.accentPrimary)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawRoundedRectFilled(shapes, pill.x, pill.y, pill.w, pill.h, pill.h * 0.5f, colors.surfaceCardElevated)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.aboutCloseIconRect, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)
        MeadowUiIcons.drawCloseIcon(shapes, MeadowLayout.aboutCloseIconRect.centerX, MeadowLayout.aboutCloseIconRect.centerY, colors.textPrimary, scale = 0.96f)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.aboutRateRect, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.aboutPrivacyRect, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.aboutCloseRect, colors.accentPrimary, colors.accentPrimary, 12f, 2f)
        shapes.end()

        batch.begin()
        batch.setColor(1f, 1f, 1f, 1f)
        val logoSize = MeadowLayout.ABOUT_LOGO_SIZE
        batch.draw(sprites.happyPuppyLogo, c.centerX - logoSize * 0.5f, MeadowLayout.aboutLogoY, logoSize, logoSize)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "MEADOW MINESWEEPER", c.centerX, MeadowLayout.aboutNameY, MeadowTypography.ABOUT_APP_NAME, colors.textPrimary)
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "v${buildInfo.versionName} (${buildInfo.versionCode})",
            c.centerX,
            MeadowLayout.aboutVersionY,
            MeadowTypography.BODY_EMPHASIS,
            colors.accentPrimary,
        )
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Cozy no-guess wildflower minesweeper", c.centerX, MeadowLayout.aboutTaglineY, MeadowTypography.SUBTITLE, colors.textSecondary)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Offline - Ad-free - No data collected", pill.centerX, pill.centerY, MeadowTypography.SUBTITLE, colors.accentHoney)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "MIT License - Happy Puppy Apps", c.centerX, MeadowLayout.aboutLicenseY, MeadowTypography.CAPTION, colors.textSecondary)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RATE ON PLAY", MeadowLayout.aboutRateRect.centerX, MeadowLayout.aboutRateRect.centerY, MeadowTypography.BUTTON_SECONDARY, colors.accentHoney)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PRIVACY POLICY", MeadowLayout.aboutPrivacyRect.centerX, MeadowLayout.aboutPrivacyRect.centerY, MeadowTypography.BUTTON_SECONDARY, colors.textPrimary)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CLOSE", MeadowLayout.aboutCloseRect.centerX, MeadowLayout.aboutCloseRect.centerY, MeadowTypography.CTA_PRIMARY, colors.textOnAccentPrimary)
        batch.end()
    }

    fun renderIntroOverlay(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        splash: StartupSplashController,
        colors: ThemeGdxColors,
    ) {
        val bAlpha = splash.backdropAlpha
        val cAlpha = splash.contentAlpha
        val scale = splash.contentScale

        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        scratchColor.set(colors.bgCanvas.r, colors.bgCanvas.g, colors.bgCanvas.b, bAlpha)
        shapes.color = scratchColor
        shapes.rect(leftX, bottomY, worldW, worldH)
        shapes.end()

        if (cAlpha > 0.01f) {
            batch.begin()
            batch.setColor(1f, 1f, 1f, cAlpha)
            val logoSize = 188f * scale
            batch.draw(
                sprites.happyPuppyLogo,
                MeadowLayout.WORLD_W * 0.5f - logoSize * 0.5f,
                530f - logoSize * 0.5f,
                logoSize,
                logoSize,
            )
            scratchColor.set(colors.textSecondary.r, colors.textSecondary.g, colors.textSecondary.b, cAlpha)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HAPPY PUPPY APPS PRESENTS", 270f, 392f, MeadowTypography.SUBTITLE, scratchColor)
            scratchColor2.set(colors.textPrimary.r, colors.textPrimary.g, colors.textPrimary.b, cAlpha)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "MEADOW MINESWEEPER", 270f, 344f, MeadowTypography.TITLE_MODAL, scratchColor2)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "TAP TO SKIP", 270f, 176f, MeadowTypography.CAPTION, scratchColor)
            batch.setColor(1f, 1f, 1f, 1f)
            batch.end()

            GameUiPrimitives.enableAlphaBlend()
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            val barW = 240f
            val barX = 270f - barW * 0.5f
            scratchColor.set(colors.borderSubtle.r, colors.borderSubtle.g, colors.borderSubtle.b, cAlpha)
            GameUiPrimitives.drawRoundedRectFilled(shapes, barX, 224f, barW, 8f, 4f, scratchColor)
            scratchColor2.set(colors.accentPrimary.r, colors.accentPrimary.g, colors.accentPrimary.b, cAlpha)
            GameUiPrimitives.drawRoundedRectFilled(shapes, barX, 224f, barW * splash.progress, 8f, 4f, scratchColor2)
            shapes.end()
        }
    }

    private fun measureTextWidth(text: String, scale: Float): Float {
        sprites.font.data.setScale(scale)
        layout.setText(sprites.font, text)
        return layout.width
    }

    private fun drawSettingRow(
        batch: SpriteBatch,
        rect: LayoutRect,
        label: String,
        valueText: String,
        highlighted: Boolean,
        colors: ThemeGdxColors,
    ) {
        val labelInset = MeadowLayout.SETTINGS_ROW_LABEL_INSET
        val valueInset = MeadowLayout.SETTINGS_ROW_INSET
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, label, rect.x + labelInset, rect.centerY, MeadowTypography.ROW_LABEL, colors.textPrimary)
        GameUiPrimitives.drawRightText(
            batch,
            sprites.font,
            layout,
            valueText,
            rect.right - valueInset,
            rect.centerY,
            MeadowTypography.ROW_LABEL,
            if (highlighted) colors.accentPrimary else colors.textSecondary,
        )
    }

    companion object {
        fun formatTime(seconds: Float): String {
            val total = seconds.coerceAtLeast(0f).roundToInt()
            val mins = (total / 60).coerceAtMost(99)
            val secs = total % 60
            return String.format(Locale.US, "%02d:%02d", mins, secs)
        }
    }
}
