package com.happypuppy.meadowminesweeper.input

import com.badlogic.gdx.Input
import com.badlogic.gdx.InputAdapter
import com.badlogic.gdx.math.Vector2
import com.badlogic.gdx.utils.viewport.Viewport
import com.happypuppy.meadowminesweeper.render.BoardCameraController
import com.happypuppy.meadowminesweeper.render.MeadowWorldRenderer
import com.happypuppy.meadowminesweeper.sim.ActionMode
import com.happypuppy.meadowminesweeper.sim.BoardPreset
import com.happypuppy.meadowminesweeper.sim.CellState
import com.happypuppy.meadowminesweeper.sim.GamePhase
import com.happypuppy.meadowminesweeper.sim.GameSettings
import com.happypuppy.meadowminesweeper.sim.MeadowSimulation
import com.happypuppy.meadowminesweeper.ui.ActiveModal
import com.happypuppy.meadowminesweeper.ui.MeadowLayout
import kotlin.math.hypot

/**
 * Smart hybrid touch controller for Meadow Minesweeper:
 * - Strict modal isolation (INTRO, READY, PAUSED, VICTORY, GAME_OVER, SETTINGS, RESET_CONFIRM, ABOUT)
 * - Bottom thumb bar controls
 * - Playfield single-tap reveal/flag/chord, configurable long-press opposite action with progress ring,
 *   1-finger drag pan (cancels tap & long-press), and 2-finger pinch-to-zoom around midpoint
 * - Android Back key navigation
 */
class MeadowInputController(
    private val viewport: Viewport,
    private val sim: MeadowSimulation,
    private val cameraCtrl: BoardCameraController,
    private val worldRenderer: MeadowWorldRenderer,
    private val host: GameUiCallbacks,
) : InputAdapter() {

    interface GameUiCallbacks {
        fun activeModal(): ActiveModal
        fun currentSettings(): GameSettings
        fun skipIntro()
        fun selectPreset(preset: BoardPreset)
        fun setCozyMode(cozy: Boolean)
        fun startPlaySelected()
        fun resumeSavedBoard()
        fun restartCurrentBoard()
        fun returnToMainMenu()
        fun openSettings()
        fun closeSettings()
        fun openAbout()
        fun closeAbout()
        fun openResetConfirm()
        fun closeResetConfirm()
        fun confirmResetBestTimes()
        fun openPrivacyPolicy()
        fun openRateApp()
        fun toggleSound()
        fun toggleMusic()
        fun toggleHaptics()
        fun toggleTheme()
        fun toggleReducedMotion()
        fun cycleLongPressSpeed()
        fun toggleTapToChord()
        fun onUiClick()
        fun onHintPressed()
        fun onFitViewPressed()
        fun onLongPressOppositeTriggered(col: Int, row: Int)
    }

    private val scratchVec = Vector2()
    private val scratchCoords = IntArray(2)

    private var pointer1Id = -1
    private var pointer2Id = -1
    private val p1Start = Vector2()
    private val p1Last = Vector2()
    private val p2Last = Vector2()

    private var playfieldGestureActive = false
    private var isPanning = false
    private var isPinching = false
    private var longPressConsumed = false
    private var holdElapsed = 0f
    private var holdTileCol = -1
    private var holdTileRow = -1

    fun update(rawDt: Float) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        if (sim.phase != GamePhase.PLAYING || host.activeModal() != ActiveModal.NONE) {
            clearPlayfieldGesture()
            return
        }

        if (playfieldGestureActive && !isPanning && !isPinching && !longPressConsumed && pointer1Id != -1) {
            val lpMs = host.currentSettings().longPressSpeed.durationMs
            if (lpMs > 0 && holdTileCol >= 0 && holdTileRow >= 0) {
                val cell = sim.cellAt(holdTileCol, holdTileRow)
                if (cell != null && (cell.state == CellState.COVERED || cell.state == CellState.FLAGGED)) {
                    holdElapsed += dt
                    val thresholdSec = lpMs / 1000f
                    if (holdElapsed >= LONG_PRESS_VISUAL_DELAY_SEC) {
                        val denom = (thresholdSec - LONG_PRESS_VISUAL_DELAY_SEC).coerceAtLeast(0.05f)
                        worldRenderer.longPressProgress = ((holdElapsed - LONG_PRESS_VISUAL_DELAY_SEC) / denom).coerceIn(0f, 1f)
                        worldRenderer.longPressWorldX = p1Last.x
                        worldRenderer.longPressWorldY = p1Last.y
                    }
                    if (holdElapsed >= thresholdSec) {
                        longPressConsumed = true
                        worldRenderer.longPressProgress = 0f
                        worldRenderer.pressedCol = -1
                        worldRenderer.pressedRow = -1
                        host.onLongPressOppositeTriggered(holdTileCol, holdTileRow)
                    }
                }
            }
        }
    }

    override fun touchDown(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        unproject(screenX, screenY, scratchVec)
        val wx = scratchVec.x
        val wy = scratchVec.y

        // Modal isolation: consume 100% of touches when any modal or non-PLAYING screen is active
        val modal = host.activeModal()
        if (modal != ActiveModal.NONE) {
            clearPlayfieldGesture()
            handleModalTouchDown(modal, wx, wy)
            return true
        }

        when (sim.phase) {
            GamePhase.INTRO -> {
                host.skipIntro()
                return true
            }
            GamePhase.READY -> {
                handleReadyTouchDown(wx, wy)
                return true
            }
            GamePhase.PAUSED -> {
                handlePauseTouchDown(wx, wy)
                return true
            }
            GamePhase.VICTORY, GamePhase.GAME_OVER -> {
                handleEndTouchDown(wx, wy)
                return true
            }
            GamePhase.PLAYING -> Unit
        }

        // Gameplay HUD & Bottom bar
        if (pointer1Id == -1) {
            val chrome = MeadowLayout.activeChrome
            if (chrome.pauseButtonRect.contains(wx, wy)) {
                host.onUiClick()
                sim.pauseGame()
                return true
            }
            if (chrome.revealTabRect.contains(wx, wy)) {
                host.onUiClick()
                sim.setActionMode(ActionMode.REVEAL)
                return true
            }
            if (chrome.flagTabRect.contains(wx, wy)) {
                host.onUiClick()
                sim.setActionMode(ActionMode.FLAG)
                return true
            }
            if (chrome.hintButtonRect.contains(wx, wy)) {
                host.onHintPressed()
                return true
            }
            if (chrome.fitViewButtonRect.contains(wx, wy)) {
                host.onFitViewPressed()
                return true
            }

            if (chrome.playfieldRect.contains(wx, wy)) {
                pointer1Id = pointer
                p1Start.set(wx, wy)
                p1Last.set(wx, wy)
                playfieldGestureActive = true
                isPanning = false
                isPinching = false
                longPressConsumed = false
                holdElapsed = 0f
                if (cameraCtrl.worldToTile(wx, wy, scratchCoords)) {
                    holdTileCol = scratchCoords[0]
                    holdTileRow = scratchCoords[1]
                    worldRenderer.pressedCol = holdTileCol
                    worldRenderer.pressedRow = holdTileRow
                } else {
                    holdTileCol = -1
                    holdTileRow = -1
                }
                return true
            }
        } else if (pointer2Id == -1 && pointer != pointer1Id && playfieldGestureActive && cameraCtrl.canPanOrZoom) {
            pointer2Id = pointer
            p2Last.set(wx, wy)
            isPinching = true
            isPanning = false
            worldRenderer.longPressProgress = 0f
            worldRenderer.pressedCol = -1
            worldRenderer.pressedRow = -1
            return true
        }
        return true
    }

    override fun touchDragged(screenX: Int, screenY: Int, pointer: Int): Boolean {
        if (!playfieldGestureActive || sim.phase != GamePhase.PLAYING || host.activeModal() != ActiveModal.NONE) {
            return false
        }
        unproject(screenX, screenY, scratchVec)
        val wx = scratchVec.x
        val wy = scratchVec.y

        if (isPinching && pointer1Id != -1 && pointer2Id != -1) {
            val prevDist = hypot(p1Last.x - p2Last.x, p1Last.y - p2Last.y)
            if (pointer == pointer1Id) {
                p1Last.set(wx, wy)
            } else if (pointer == pointer2Id) {
                p2Last.set(wx, wy)
            }
            val newDist = hypot(p1Last.x - p2Last.x, p1Last.y - p2Last.y)
            if (prevDist > 12f && newDist > 12f) {
                val midX = (p1Last.x + p2Last.x) * 0.5f
                val midY = (p1Last.y + p2Last.y) * 0.5f
                cameraCtrl.zoomAround(midX, midY, newDist / prevDist)
            }
            return true
        }

        if (pointer == pointer1Id) {
            val travel = hypot(wx - p1Start.x, wy - p1Start.y)
            if (!isPanning && travel >= PAN_THRESHOLD_UNITS) {
                if (cameraCtrl.canPanOrZoom) {
                    isPanning = true
                    worldRenderer.longPressProgress = 0f
                    worldRenderer.pressedCol = -1
                    worldRenderer.pressedRow = -1
                } else {
                    // On 9x9 non-scrollable board, sliding off tile cancels tap/long-press cleanly
                    holdTileCol = -1
                    holdTileRow = -1
                    worldRenderer.longPressProgress = 0f
                    worldRenderer.pressedCol = -1
                    worldRenderer.pressedRow = -1
                }
            }
            if (isPanning) {
                cameraCtrl.panBy(wx - p1Last.x, wy - p1Last.y)
            }
            p1Last.set(wx, wy)
            return true
        }
        return false
    }

    override fun touchUp(screenX: Int, screenY: Int, pointer: Int, button: Int): Boolean {
        if (pointer == pointer2Id) {
            pointer2Id = -1
            isPinching = false
            // Reset p1Start so lifting second finger does not fire a tap
            longPressConsumed = true
            return true
        }

        if (pointer == pointer1Id) {
            unproject(screenX, screenY, scratchVec)
            val wx = scratchVec.x
            val wy = scratchVec.y

            if (playfieldGestureActive && !isPanning && !isPinching && !longPressConsumed &&
                sim.phase == GamePhase.PLAYING && host.activeModal() == ActiveModal.NONE
            ) {
                val travel = hypot(wx - p1Start.x, wy - p1Start.y)
                if (travel < PAN_THRESHOLD_UNITS && cameraCtrl.worldToTile(wx, wy, scratchCoords)) {
                    val col = scratchCoords[0]
                    val row = scratchCoords[1]
                    val cell = sim.cellAt(col, row)
                    if (cell != null) {
                        if (cell.state == CellState.REVEALED && host.currentSettings().tapToChordEnabled) {
                            sim.chord(col, row)
                        } else {
                            sim.tapCell(col, row)
                        }
                    }
                }
            }
            clearPlayfieldGesture()
            return true
        }
        return false
    }

    override fun keyDown(keycode: Int): Boolean {
        if (keycode != Input.Keys.BACK && keycode != Input.Keys.ESCAPE) return false
        when (host.activeModal()) {
            ActiveModal.RESET_CONFIRM -> {
                host.closeResetConfirm()
                return true
            }
            ActiveModal.ABOUT -> {
                host.closeAbout()
                return true
            }
            ActiveModal.SETTINGS -> {
                host.closeSettings()
                return true
            }
            ActiveModal.NONE -> Unit
        }
        when (sim.phase) {
            GamePhase.INTRO -> host.skipIntro()
            GamePhase.PLAYING -> sim.pauseGame()
            GamePhase.PAUSED -> sim.resumeGame()
            GamePhase.VICTORY, GamePhase.GAME_OVER -> host.returnToMainMenu()
            GamePhase.READY -> return false
        }
        return true
    }

    private fun handleReadyTouchDown(wx: Float, wy: Float) {
        when {
            MeadowLayout.settingsIconRect.contains(wx, wy) -> {
                host.onUiClick()
                host.openSettings()
            }
            MeadowLayout.aboutIconRect.contains(wx, wy) -> {
                host.onUiClick()
                host.openAbout()
            }
            MeadowLayout.presetSmallRect.contains(wx, wy) -> {
                host.onUiClick()
                host.selectPreset(BoardPreset.SMALL_PATCH)
            }
            MeadowLayout.presetFieldRect.contains(wx, wy) -> {
                host.onUiClick()
                host.selectPreset(BoardPreset.WILDFLOWER_FIELD)
            }
            MeadowLayout.presetGrandRect.contains(wx, wy) -> {
                host.onUiClick()
                host.selectPreset(BoardPreset.GRAND_MEADOW)
            }
            MeadowLayout.presetDailyRect.contains(wx, wy) -> {
                host.onUiClick()
                host.selectPreset(BoardPreset.DAILY_MEADOW)
            }
            MeadowLayout.cozyModeRect.contains(wx, wy) -> {
                host.onUiClick()
                host.setCozyMode(true)
            }
            MeadowLayout.pureModeRect.contains(wx, wy) -> {
                host.onUiClick()
                host.setCozyMode(false)
            }
            MeadowLayout.resumeSavedRect.contains(wx, wy) -> {
                host.onUiClick()
                host.resumeSavedBoard()
            }
            MeadowLayout.playButtonRect.contains(wx, wy) -> {
                host.onUiClick()
                host.startPlaySelected()
            }
        }
    }

    private fun handlePauseTouchDown(wx: Float, wy: Float) {
        when {
            MeadowLayout.pauseResumeRect.contains(wx, wy) -> {
                host.onUiClick()
                sim.resumeGame()
            }
            MeadowLayout.pauseRestartRect.contains(wx, wy) -> {
                host.onUiClick()
                host.restartCurrentBoard()
            }
            MeadowLayout.pauseSettingsRect.contains(wx, wy) -> {
                host.onUiClick()
                host.openSettings()
            }
            MeadowLayout.pauseMenuRect.contains(wx, wy) -> {
                host.onUiClick()
                host.returnToMainMenu()
            }
        }
    }

    private fun handleEndTouchDown(wx: Float, wy: Float) {
        when {
            MeadowLayout.endPrimaryRect.contains(wx, wy) -> {
                host.onUiClick()
                if (sim.phase == GamePhase.VICTORY) {
                    host.startPlaySelected()
                } else {
                    host.restartCurrentBoard()
                }
            }
            MeadowLayout.endSecondaryRect.contains(wx, wy) -> {
                host.onUiClick()
                if (sim.phase == GamePhase.VICTORY) {
                    host.returnToMainMenu()
                } else {
                    host.startPlaySelected()
                }
            }
            MeadowLayout.endMenuRect.contains(wx, wy) -> {
                host.onUiClick()
                host.returnToMainMenu()
            }
        }
    }

    private fun handleModalTouchDown(modal: ActiveModal, wx: Float, wy: Float) {
        when (modal) {
            ActiveModal.SETTINGS -> when {
                MeadowLayout.settingsCloseRect.contains(wx, wy) ||
                    MeadowLayout.settingsDoneRect.contains(wx, wy) -> {
                    host.onUiClick()
                    host.closeSettings()
                }
                MeadowLayout.settingsSoundRect.contains(wx, wy) -> {
                    host.toggleSound()
                    host.onUiClick()
                }
                MeadowLayout.settingsMusicRect.contains(wx, wy) -> {
                    host.onUiClick()
                    host.toggleMusic()
                }
                MeadowLayout.settingsHapticsRect.contains(wx, wy) -> {
                    host.onUiClick()
                    host.toggleHaptics()
                }
                MeadowLayout.settingsThemeRect.contains(wx, wy) -> {
                    host.onUiClick()
                    host.toggleTheme()
                }
                MeadowLayout.settingsReducedMotionRect.contains(wx, wy) -> {
                    host.onUiClick()
                    host.toggleReducedMotion()
                }
                MeadowLayout.settingsLongPressRect.contains(wx, wy) -> {
                    host.onUiClick()
                    host.cycleLongPressSpeed()
                }
                MeadowLayout.settingsChordRect.contains(wx, wy) -> {
                    host.onUiClick()
                    host.toggleTapToChord()
                }
                MeadowLayout.settingsResetBestRect.contains(wx, wy) -> {
                    host.onUiClick()
                    host.openResetConfirm()
                }
                MeadowLayout.settingsAboutRect.contains(wx, wy) -> {
                    host.onUiClick()
                    host.openAbout()
                }
            }
            ActiveModal.RESET_CONFIRM -> when {
                MeadowLayout.resetCancelRect.contains(wx, wy) -> {
                    host.onUiClick()
                    host.closeResetConfirm()
                }
                MeadowLayout.resetConfirmRect.contains(wx, wy) -> {
                    host.onUiClick()
                    host.confirmResetBestTimes()
                }
            }
            ActiveModal.ABOUT -> when {
                MeadowLayout.aboutRateRect.contains(wx, wy) -> {
                    host.onUiClick()
                    host.openRateApp()
                }
                MeadowLayout.aboutPrivacyRect.contains(wx, wy) -> {
                    host.onUiClick()
                    host.openPrivacyPolicy()
                }
                MeadowLayout.aboutCloseIconRect.contains(wx, wy) ||
                    MeadowLayout.aboutCloseRect.contains(wx, wy) -> {
                    host.onUiClick()
                    host.closeAbout()
                }
            }
            ActiveModal.NONE -> Unit
        }
    }

    private fun clearPlayfieldGesture() {
        pointer1Id = -1
        pointer2Id = -1
        playfieldGestureActive = false
        isPanning = false
        isPinching = false
        longPressConsumed = false
        holdElapsed = 0f
        holdTileCol = -1
        holdTileRow = -1
        worldRenderer.longPressProgress = 0f
        worldRenderer.pressedCol = -1
        worldRenderer.pressedRow = -1
    }

    private fun unproject(screenX: Int, screenY: Int, out: Vector2) {
        out.set(screenX.toFloat(), screenY.toFloat())
        viewport.unproject(out)
    }

    companion object {
        private const val PAN_THRESHOLD_UNITS = 12f
        private const val LONG_PRESS_VISUAL_DELAY_SEC = 0.08f
    }
}
