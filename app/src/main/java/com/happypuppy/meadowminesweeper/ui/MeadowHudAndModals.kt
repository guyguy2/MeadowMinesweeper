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
        shapes.color = colors.textPrimary
        val px = MeadowLayout.pauseButtonRect.centerX
        val py = MeadowLayout.pauseButtonRect.centerY
        shapes.rect(px - 8f, py - 10f, 5f, 20f)
        shapes.rect(px + 3f, py - 10f, 5f, 20f)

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
            scale = 0.54f,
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
            scale = 0.46f,
            color = colors.textPrimary,
        )

        // Bottom Reveal / Flag icons & labels
        val revR = MeadowLayout.revealTabRect
        batch.draw(sprites.flowerDaisy, revR.x + 8f, revR.centerY - 14f, 28f, 28f)
        GameUiPrimitives.drawLeftText(
            batch = batch,
            font = sprites.font,
            layout = layout,
            text = "REVEAL",
            leftX = revR.x + 40f,
            centerY = revR.centerY,
            scale = 0.42f,
            color = if (revealActive) colors.textOnAccentPrimary else colors.textPrimary,
        )

        val flgR = MeadowLayout.flagTabRect
        batch.draw(sprites.markerFlag, flgR.x + 10f, flgR.centerY - 14f, 28f, 28f)
        GameUiPrimitives.drawLeftText(
            batch = batch,
            font = sprites.font,
            layout = layout,
            text = "FLAG",
            leftX = flgR.x + 44f,
            centerY = flgR.centerY,
            scale = 0.42f,
            color = if (!revealActive) colors.textOnAccentDanger else colors.textPrimary,
        )

        // Hint button icon + count
        val hR = MeadowLayout.hintButtonRect
        batch.setColor(1f, 1f, 1f, if (hintReady) 1f else 0.35f)
        batch.draw(sprites.iconFirefly, hR.centerX - 18f, hR.y + 20f, 34f, 34f)
        batch.setColor(1f, 1f, 1f, 1f)
        GameUiPrimitives.drawCenteredText(
            batch = batch,
            font = sprites.font,
            layout = layout,
            text = if (sim.cozyMode) "${sim.hintsRemaining}" else "-",
            centerX = hR.centerX,
            centerY = hR.y + 13f,
            scale = 0.36f,
            color = if (hintReady) colors.textPrimary else colors.textSecondary,
        )

        // Shield pill icon + count
        val sR = MeadowLayout.shieldBadgeRect
        batch.setColor(1f, 1f, 1f, if (shieldReady) 1f else 0.35f)
        batch.draw(sprites.iconHoneyJar, sR.centerX - 17f, sR.y + 20f, 34f, 34f)
        batch.setColor(1f, 1f, 1f, 1f)
        GameUiPrimitives.drawCenteredText(
            batch = batch,
            font = sprites.font,
            layout = layout,
            text = if (sim.cozyMode) "${sim.honeyShieldsRemaining}" else "-",
            centerX = sR.centerX,
            centerY = sR.y + 13f,
            scale = 0.36f,
            color = if (shieldReady) colors.textPrimary else colors.textSecondary,
        )

        // Fit View button
        val fR = MeadowLayout.fitViewButtonRect
        batch.setColor(1f, 1f, 1f, if (fitActive) 1f else 0.40f)
        batch.draw(sprites.iconFitView, fR.centerX - 16f, fR.y + 20f, 32f, 32f)
        batch.setColor(1f, 1f, 1f, 1f)
        GameUiPrimitives.drawCenteredText(
            batch = batch,
            font = sprites.font,
            layout = layout,
            text = "FIT",
            centerX = fR.centerX,
            centerY = fR.y + 13f,
            scale = 0.34f,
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
        GameUiPrimitives.drawCard(shapes, MeadowLayout.aboutIconRect, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)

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
        val card = MeadowLayout.readyCard
        GameUiPrimitives.drawLeftText(
            batch,
            sprites.font,
            layout,
            "MEADOW MINESWEEPER",
            card.x + 24f,
            card.top - 44f,
            0.48f,
            colors.textPrimary,
        )
        GameUiPrimitives.drawLeftText(
            batch,
            sprites.font,
            layout,
            "Cozy No-Guess Wildflower Puzzle",
            card.x + 24f,
            card.top - 78f,
            0.38f,
            colors.textSecondary,
        )

        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "SET",
            MeadowLayout.settingsIconRect.centerX,
            MeadowLayout.settingsIconRect.centerY,
            0.36f,
            colors.textPrimary,
        )
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "?",
            MeadowLayout.aboutIconRect.centerX,
            MeadowLayout.aboutIconRect.centerY,
            0.54f,
            colors.textPrimary,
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
                rect.centerY + 11f,
                0.46f,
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
                rect.centerY - 14f,
                0.34f,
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
                0.38f,
                if (best != null) colors.accentHoney else colors.textSecondary,
            )
        }

        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "COZY (Shield+Hint)",
            MeadowLayout.cozyModeRect.centerX,
            MeadowLayout.cozyModeRect.centerY,
            0.36f,
            if (cozyMode) colors.textOnAccentPrimary else colors.textPrimary,
        )
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "PURE (Classic)",
            MeadowLayout.pureModeRect.centerX,
            MeadowLayout.pureModeRect.centerY,
            0.36f,
            if (!cozyMode) colors.textOnAccentPrimary else colors.textPrimary,
        )

        if (savedSnapshot != null) {
            GameUiPrimitives.drawCenteredText(
                batch,
                sprites.font,
                layout,
                "RESUME ${savedSnapshot.preset.label.uppercase(Locale.US)} (${formatTime(savedSnapshot.elapsedSeconds)})",
                MeadowLayout.resumeSavedRect.centerX,
                MeadowLayout.resumeSavedRect.centerY,
                0.38f,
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
            0.54f,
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
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.pauseResumeRect, colors.accentPrimary, colors.accentPrimary, 12f, 2f)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.pauseRestartRect, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.pauseSettingsRect, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.pauseMenuRect, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)
        shapes.end()

        batch.begin()
        val c = MeadowLayout.pauseCard
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PAUSED", c.centerX, c.top - 48f, 0.68f, colors.textPrimary)
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "${sim.preset.label}  |  ${formatTime(sim.elapsedSeconds)}",
            c.centerX,
            c.top - 86f,
            0.40f,
            colors.textSecondary,
        )
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESUME", MeadowLayout.pauseResumeRect.centerX, MeadowLayout.pauseResumeRect.centerY, 0.50f, colors.textOnAccentPrimary)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESTART BOARD", MeadowLayout.pauseRestartRect.centerX, MeadowLayout.pauseRestartRect.centerY, 0.44f, colors.textPrimary)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "SETTINGS", MeadowLayout.pauseSettingsRect.centerX, MeadowLayout.pauseSettingsRect.centerY, 0.44f, colors.textPrimary)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "MAIN MENU", MeadowLayout.pauseMenuRect.centerX, MeadowLayout.pauseMenuRect.centerY, 0.44f, colors.textPrimary)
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
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.endPrimaryRect, colors.accentPrimary, colors.accentPrimary, 12f, 2f)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.endSecondaryRect, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.endMenuRect, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)
        shapes.end()

        batch.begin()
        batch.setColor(1f, 1f, 1f, 1f)
        val c = MeadowLayout.endCard
        val heroTex = if (isWin) sprites.flowerDaisy else sprites.beeStartled
        batch.draw(heroTex, c.centerX - 38f, c.top - 102f, 76f, 76f)

        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            if (isWin) "MEADOW CLEARED!" else "SLEEPY BEE WOKEN!",
            c.centerX,
            c.top - 130f,
            0.58f,
            colors.textPrimary,
        )

        val timeLine = "Time: ${formatTime(sim.elapsedSeconds)}   Best: ${if (bestTime != null) formatTime(bestTime) else "--:--"}"
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, timeLine, c.centerX, c.top - 172f, 0.42f, colors.textPrimary)

        if (isWin && sim.lastWinIsNewBest) {
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "NEW BEST TIME!", c.centerX, c.top - 204f, 0.42f, colors.accentHoney)
        } else {
            val modeSummary = "${sim.preset.label}  |  ${if (sim.cozyMode) "Cozy" else "Pure"}"
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, modeSummary, c.centerX, c.top - 204f, 0.38f, colors.textSecondary)
        }

        val detailLine = if (isWin) {
            val medalNames = if (sim.lastEarnedMedals.isEmpty()) "Cleared" else sim.lastEarnedMedals.joinToString(" | ") { it.label }
            if (sim.preset.isDaily) "Streak: $dailyStreak  |  $medalNames" else medalNames
        } else {
            "Flagged ${sim.flaggedCount} of ${sim.totalBees} sleepy bees"
        }
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, detailLine, c.centerX, c.top - 242f, 0.34f, colors.textSecondary)

        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            if (isWin) "PLAY AGAIN" else "TRY AGAIN",
            MeadowLayout.endPrimaryRect.centerX,
            MeadowLayout.endPrimaryRect.centerY,
            0.48f,
            colors.textOnAccentPrimary,
        )
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            if (isWin) "CHANGE BOARD" else "NEW MEADOW",
            MeadowLayout.endSecondaryRect.centerX,
            MeadowLayout.endSecondaryRect.centerY,
            0.44f,
            colors.textPrimary,
        )
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "MAIN MENU",
            MeadowLayout.endMenuRect.centerX,
            MeadowLayout.endMenuRect.centerY,
            0.44f,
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
        GameUiPrimitives.drawCard(shapes, MeadowLayout.settingsDoneRect, colors.accentPrimary, colors.accentPrimary, 12f, 2f)
        shapes.end()

        batch.begin()
        val c = MeadowLayout.settingsCard
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "SETTINGS", c.x + 24f, c.top - 44f, 0.62f, colors.textPrimary)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "X", MeadowLayout.settingsCloseRect.centerX, MeadowLayout.settingsCloseRect.centerY, 0.46f, colors.textPrimary)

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

        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "Reset Best Times", MeadowLayout.settingsResetBestRect.x + 18f, MeadowLayout.settingsResetBestRect.centerY, 0.42f, colors.accentDanger)
        GameUiPrimitives.drawRightText(batch, sprites.font, layout, ">", MeadowLayout.settingsResetBestRect.right - 18f, MeadowLayout.settingsResetBestRect.centerY, 0.44f, colors.textSecondary)

        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, "About Meadow Minesweeper", MeadowLayout.settingsAboutRect.x + 18f, MeadowLayout.settingsAboutRect.centerY, 0.42f, colors.textPrimary)
        GameUiPrimitives.drawRightText(batch, sprites.font, layout, ">", MeadowLayout.settingsAboutRect.right - 18f, MeadowLayout.settingsAboutRect.centerY, 0.44f, colors.textSecondary)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "DONE", MeadowLayout.settingsDoneRect.centerX, MeadowLayout.settingsDoneRect.centerY, 0.48f, colors.textOnAccentPrimary)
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
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET BEST TIMES?", c.centerX, c.top - 58f, 0.52f, colors.textPrimary)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Clears saved best times for all", c.centerX, c.top - 110f, 0.38f, colors.textSecondary)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Cozy and Pure boards.", c.centerX, c.top - 138f, 0.38f, colors.textSecondary)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CANCEL", MeadowLayout.resetCancelRect.centerX, MeadowLayout.resetCancelRect.centerY, 0.46f, colors.textOnAccentPrimary)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RESET", MeadowLayout.resetConfirmRect.centerX, MeadowLayout.resetConfirmRect.centerY, 0.46f, colors.textOnAccentDanger)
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
        GameUiPrimitives.drawModalBackdropAndCard(shapes, leftX, bottomY, worldW, worldH, c, colors, colors.accentPrimary)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        GameUiPrimitives.drawRoundedRectFilled(shapes, c.centerX - 156f, c.top - 328f, 312f, 28f, 14f, colors.surfaceCardElevated)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.aboutRateRect, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.aboutPrivacyRect, colors.surfaceCardElevated, colors.borderSubtle, 12f, 1.5f)
        GameUiPrimitives.drawCard(shapes, MeadowLayout.aboutCloseRect, colors.accentPrimary, colors.accentPrimary, 12f, 2f)
        shapes.end()

        batch.begin()
        batch.setColor(1f, 1f, 1f, 1f)
        batch.draw(sprites.happyPuppyLogo, c.centerX - 66f, c.top - 168f, 132f, 132f)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "MEADOW MINESWEEPER", c.centerX, c.top - 200f, 0.50f, colors.textPrimary)
        GameUiPrimitives.drawCenteredText(
            batch,
            sprites.font,
            layout,
            "v${buildInfo.versionName} (${buildInfo.versionCode})",
            c.centerX,
            c.top - 236f,
            0.40f,
            colors.accentPrimary,
        )
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Cozy no-guess wildflower minesweeper", c.centerX, c.top - 274f, 0.38f, colors.textSecondary)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "Offline - Ad-free - No data collected", c.centerX, c.top - 314f, 0.38f, colors.accentHoney)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "MIT License - Happy Puppy Apps", c.centerX, c.top - 352f, 0.36f, colors.textSecondary)

        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "RATE ON PLAY", MeadowLayout.aboutRateRect.centerX, MeadowLayout.aboutRateRect.centerY, 0.44f, colors.accentHoney)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "PRIVACY POLICY", MeadowLayout.aboutPrivacyRect.centerX, MeadowLayout.aboutPrivacyRect.centerY, 0.44f, colors.textPrimary)
        GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "CLOSE", MeadowLayout.aboutCloseRect.centerX, MeadowLayout.aboutCloseRect.centerY, 0.48f, colors.textOnAccentPrimary)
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
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "HAPPY PUPPY APPS PRESENTS", 270f, 390f, 0.40f, scratchColor)
            scratchColor2.set(colors.textPrimary.r, colors.textPrimary.g, colors.textPrimary.b, cAlpha)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "MEADOW MINESWEEPER", 270f, 344f, 0.54f, scratchColor2)
            GameUiPrimitives.drawCenteredText(batch, sprites.font, layout, "TAP TO SKIP", 270f, 176f, 0.36f, scratchColor)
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

    private fun drawSettingRow(
        batch: SpriteBatch,
        rect: LayoutRect,
        label: String,
        valueText: String,
        highlighted: Boolean,
        colors: ThemeGdxColors,
    ) {
        GameUiPrimitives.drawLeftText(batch, sprites.font, layout, label, rect.x + 18f, rect.centerY, 0.42f, colors.textPrimary)
        GameUiPrimitives.drawRightText(
            batch,
            sprites.font,
            layout,
            valueText,
            rect.right - 18f,
            rect.centerY,
            0.42f,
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
