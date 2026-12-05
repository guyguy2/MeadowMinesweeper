package com.happypuppy.meadowminesweeper

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import com.badlogic.gdx.Input
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.utils.viewport.ExtendViewport
import com.happypuppy.meadowminesweeper.audio.HapticType
import com.happypuppy.meadowminesweeper.audio.MeadowAudioController
import com.happypuppy.meadowminesweeper.data.MeadowRepository
import com.happypuppy.meadowminesweeper.input.MeadowInputController
import com.happypuppy.meadowminesweeper.render.BoardCameraController
import com.happypuppy.meadowminesweeper.render.MeadowSprites
import com.happypuppy.meadowminesweeper.render.MeadowWorldRenderer
import com.happypuppy.meadowminesweeper.sim.ActionMode
import com.happypuppy.meadowminesweeper.sim.BoardPreset
import com.happypuppy.meadowminesweeper.sim.CellState
import com.happypuppy.meadowminesweeper.sim.DailySeedHelper
import com.happypuppy.meadowminesweeper.sim.GamePhase
import com.happypuppy.meadowminesweeper.sim.GameSettings
import com.happypuppy.meadowminesweeper.sim.LongPressSpeed
import com.happypuppy.meadowminesweeper.sim.MeadowEvent
import com.happypuppy.meadowminesweeper.sim.MeadowSimulation
import com.happypuppy.meadowminesweeper.sim.MeadowThemeId
import com.happypuppy.meadowminesweeper.sim.SavedBoardSnapshot
import com.happypuppy.meadowminesweeper.ui.ActiveModal
import com.happypuppy.meadowminesweeper.ui.AppBuildInfo
import com.happypuppy.meadowminesweeper.ui.MeadowHudAndModals
import com.happypuppy.meadowminesweeper.ui.MeadowLayout
import com.happypuppy.meadowminesweeper.ui.StartupSplashController
import com.happypuppy.meadowminesweeper.ui.ThemeGdxColors
import java.time.LocalDate
import kotlin.random.Random

/**
 * Thin libGDX ApplicationAdapter wiring ExtendViewport(540, 960), pure-Kotlin simulation,
 * storybook rendering, smart hybrid touch controls, audio, persistence, and Option A UI.
 */
class MeadowMinesweeperGdxGame(
    private val buildInfo: AppBuildInfo,
    private val onOpenPrivacyPolicy: () -> Unit = {},
    private val onRateApp: () -> Unit = {},
    private val onFirstFrameRendered: () -> Unit = {},
) : ApplicationAdapter(), MeadowInputController.GameUiCallbacks {

    private lateinit var viewport: ExtendViewport
    private lateinit var batch: SpriteBatch
    private lateinit var shapes: ShapeRenderer

    private lateinit var repository: MeadowRepository
    private lateinit var sprites: MeadowSprites
    private lateinit var audio: MeadowAudioController
    private lateinit var cameraCtrl: BoardCameraController
    private lateinit var worldRenderer: MeadowWorldRenderer
    private lateinit var hudAndModals: MeadowHudAndModals
    private lateinit var inputCtrl: MeadowInputController

    private val sim = MeadowSimulation()
    private val splash = StartupSplashController()

    private var settings = GameSettings()
    private var explicitUserReducedMotion = false
    private var modal: ActiveModal = ActiveModal.NONE
    private var aboutReturnModal: ActiveModal = ActiveModal.NONE

    private var selectedPreset: BoardPreset = BoardPreset.SMALL_PATCH
    private var selectedCozyMode: Boolean = true
    private var savedSnapshot: SavedBoardSnapshot? = null
    private var dailyCompletedDate: String? = null
    private var dailyStreak: Int = 0
    private var firstFrameNotified = false

    override fun create() {
        viewport = ExtendViewport(MeadowLayout.WORLD_W, MeadowLayout.WORLD_H)
        batch = SpriteBatch()
        shapes = ShapeRenderer()

        repository = MeadowRepository(buildInfo.systemReducedMotionProvider)
        explicitUserReducedMotion = repository.isUserReducedMotionPref()
        settings = repository.loadSettings()
        savedSnapshot = repository.loadSnapshot()
        dailyCompletedDate = repository.loadDailyCompletedDate()
        dailyStreak = repository.loadDailyStreak()

        sprites = MeadowSprites().apply { load() }
        audio = MeadowAudioController().apply { load() }
        cameraCtrl = BoardCameraController()
        worldRenderer = MeadowWorldRenderer(sprites, cameraCtrl)
        hudAndModals = MeadowHudAndModals(sprites, cameraCtrl)
        inputCtrl = MeadowInputController(viewport, sim, cameraCtrl, worldRenderer, this)

        Gdx.input.inputProcessor = inputCtrl
        Gdx.input.setCatchKey(Input.Keys.BACK, true)

        // Prepare initial preview board behind READY screen
        cameraCtrl.resetForBoard(sim.width, sim.height, sim.preset)
        worldRenderer.resetAnimationsForBoard(sim.width * sim.height)
    }

    override fun resize(width: Int, height: Int) {
        viewport.update(width, height, false)
        viewport.camera.position.set(MeadowLayout.WORLD_W * 0.5f, MeadowLayout.WORLD_H * 0.5f, 0f)
        viewport.camera.update()
    }

    override fun render() {
        val rawDt = Gdx.graphics.deltaTime
        val effectiveReducedMotion = settings.reducedMotion || buildInfo.systemReducedMotionProvider()
        val effectiveSettings = if (effectiveReducedMotion == settings.reducedMotion) {
            settings
        } else {
            settings.copy(reducedMotion = true)
        }

        if (sim.phase == GamePhase.INTRO) {
            splash.step(rawDt, effectiveReducedMotion)
            if (!splash.isActive) {
                sim.enterReady()
            }
        }

        inputCtrl.update(rawDt)
        if (modal == ActiveModal.NONE) {
            sim.step(rawDt)
        }
        processSimulationEvents(effectiveSettings)
        worldRenderer.update(rawDt, sim.width * sim.height, effectiveReducedMotion)
        audio.updateMusic(sim.phase, effectiveSettings)

        val colors = ThemeGdxColors.forId(effectiveSettings.theme)
        Gdx.gl.glClearColor(colors.bgCanvas.r, colors.bgCanvas.g, colors.bgCanvas.b, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT)

        viewport.apply()
        batch.projectionMatrix = viewport.camera.combined
        shapes.projectionMatrix = viewport.camera.combined

        val worldW = viewport.worldWidth
        val worldH = viewport.worldHeight
        val leftX = viewport.camera.position.x - worldW * 0.5f
        val bottomY = viewport.camera.position.y - worldH * 0.5f

        val showUnderlying = sim.phase != GamePhase.INTRO || splash.isRevealingUnderlying
        if (showUnderlying) {
            worldRenderer.renderBackdrop(batch, leftX, bottomY, worldW, worldH, effectiveSettings)

            if (sim.phase == GamePhase.PLAYING || sim.phase == GamePhase.PAUSED ||
                sim.phase == GamePhase.VICTORY || sim.phase == GamePhase.GAME_OVER
            ) {
                worldRenderer.renderBoard(viewport, batch, shapes, sim, effectiveSettings, colors)
                hudAndModals.renderHudAndBottomBar(batch, shapes, sim, colors)
            }

            when (sim.phase) {
                GamePhase.READY -> {
                    val today = todayIso()
                    hudAndModals.renderReadyOverlay(
                        batch = batch,
                        shapes = shapes,
                        leftX = leftX,
                        bottomY = bottomY,
                        worldW = worldW,
                        worldH = worldH,
                        selectedPreset = selectedPreset,
                        cozyMode = selectedCozyMode,
                        dailyCompletedToday = dailyCompletedDate == today,
                        dailyStreak = dailyStreak,
                        savedSnapshot = savedSnapshot,
                        bestTimeLookup = repository::loadBestTime,
                        colors = colors,
                    )
                }
                GamePhase.PAUSED -> {
                    if (modal == ActiveModal.NONE) {
                        hudAndModals.renderPauseOverlay(batch, shapes, leftX, bottomY, worldW, worldH, sim, colors)
                    }
                }
                GamePhase.VICTORY, GamePhase.GAME_OVER -> {
                    if (modal == ActiveModal.NONE) {
                        hudAndModals.renderEndOverlay(
                            batch = batch,
                            shapes = shapes,
                            leftX = leftX,
                            bottomY = bottomY,
                            worldW = worldW,
                            worldH = worldH,
                            sim = sim,
                            bestTime = repository.loadBestTime(sim.preset, sim.cozyMode),
                            dailyStreak = dailyStreak,
                            colors = colors,
                        )
                    }
                }
                GamePhase.INTRO, GamePhase.PLAYING -> Unit
            }

            when (modal) {
                ActiveModal.SETTINGS -> hudAndModals.renderSettingsOverlay(
                    batch,
                    shapes,
                    leftX,
                    bottomY,
                    worldW,
                    worldH,
                    effectiveSettings,
                    colors,
                )
                ActiveModal.RESET_CONFIRM -> hudAndModals.renderResetConfirmOverlay(
                    batch,
                    shapes,
                    leftX,
                    bottomY,
                    worldW,
                    worldH,
                    colors,
                )
                ActiveModal.ABOUT -> hudAndModals.renderAboutOverlay(
                    batch,
                    shapes,
                    leftX,
                    bottomY,
                    worldW,
                    worldH,
                    buildInfo,
                    colors,
                )
                ActiveModal.NONE -> Unit
            }
        }

        if (sim.phase == GamePhase.INTRO && splash.isActive) {
            hudAndModals.renderIntroOverlay(batch, shapes, leftX, bottomY, worldW, worldH, splash, colors)
        }

        if (!firstFrameNotified) {
            firstFrameNotified = true
            onFirstFrameRendered()
        }
    }

    override fun pause() {
        val snap = sim.toSnapshot()
        if (snap != null) {
            savedSnapshot = snap
            repository.saveSnapshot(snap)
        }
        if (sim.phase == GamePhase.PLAYING) {
            sim.pauseGame()
        }
        audio.pauseMusic()
        audio.stopAllSfx()
    }

    override fun dispose() {
        val snap = sim.toSnapshot()
        if (snap != null) {
            repository.saveSnapshot(snap)
        }
        batch.dispose()
        shapes.dispose()
        sprites.dispose()
        audio.dispose()
    }

    private fun processSimulationEvents(effectiveSettings: GameSettings) {
        val events = sim.drainEvents()
        if (events.isEmpty()) return

        for (event in events) {
            when (event) {
                is MeadowEvent.TileRevealed -> {
                    worldRenderer.triggerRevealBloom(
                        col = event.x,
                        row = event.y,
                        cols = sim.width,
                        waveRing = event.waveRing,
                        adjacentBees = event.adjacentBees,
                        reducedMotion = effectiveSettings.reducedMotion,
                    )
                    if (event.waveRing == 0 && event.adjacentBees > 0) {
                        audio.playSfx("tile_pop", effectiveSettings, 0.78f)
                    } else {
                        audio.playBloomChime(event.waveRing, effectiveSettings)
                    }
                }
                is MeadowEvent.CascadeStarted -> {
                    audio.vibrate(HapticType.LIGHT_TAP, effectiveSettings)
                }
                is MeadowEvent.FlagToggled -> {
                    worldRenderer.triggerFlagPop(event.x, event.y, sim.width, effectiveSettings.reducedMotion)
                    audio.playSfx(if (event.flagged) "flag_place" else "flag_remove", effectiveSettings)
                    audio.vibrate(HapticType.FLAG_TICK, effectiveSettings)
                }
                is MeadowEvent.FlagProtectedTap -> {
                    audio.playSfx("chord_nudge", effectiveSettings, 0.7f)
                    audio.vibrate(HapticType.LIGHT_TAP, effectiveSettings)
                }
                is MeadowEvent.ChordBurst -> {
                    audio.playSfx("chord_burst", effectiveSettings)
                    audio.vibrate(HapticType.LIGHT_TAP, effectiveSettings)
                }
                is MeadowEvent.ChordIncomplete -> {
                    audio.playSfx("chord_nudge", effectiveSettings, 0.75f)
                }
                is MeadowEvent.HoneyShieldTriggered -> {
                    worldRenderer.spawnHoneyBurst(event.x, event.y, effectiveSettings.reducedMotion)
                    audio.playSfx("honey_shield", effectiveSettings)
                    audio.vibrate(HapticType.HONEY_SAVE, effectiveSettings)
                }
                is MeadowEvent.FireflyHintShown -> {
                    audio.playSfx("firefly_hint", effectiveSettings)
                    audio.vibrate(HapticType.LIGHT_TAP, effectiveSettings)
                }
                is MeadowEvent.BeeWoken -> {
                    audio.playSfx("bee_wake", effectiveSettings)
                    audio.vibrate(HapticType.BEE_BUZZ, effectiveSettings)
                    savedSnapshot = null
                    repository.saveSnapshot(null)
                }
                is MeadowEvent.BoardWon -> {
                    worldRenderer.spawnVictoryPetals(effectiveSettings.reducedMotion)
                    audio.playSfx("victory_fanfare", effectiveSettings)
                    audio.vibrate(HapticType.HONEY_SAVE, effectiveSettings)
                    val newBest = repository.recordBestTime(sim.preset, sim.cozyMode, event.elapsedSeconds)
                    sim.markLastWinNewBest(newBest)
                    if (sim.preset.isDaily) {
                        val today = sim.dailyDate ?: todayIso()
                        val yesterday = yesterdayIso()
                        dailyStreak = repository.recordDailyWin(today, yesterday)
                        dailyCompletedDate = today
                    }
                    savedSnapshot = null
                    repository.saveSnapshot(null)
                }
                is MeadowEvent.PhaseChanged -> Unit
            }
        }
    }

    // --- MeadowInputController.GameUiCallbacks ---

    override fun activeModal(): ActiveModal = modal

    override fun currentSettings(): GameSettings = settings

    override fun skipIntro() {
        if (splash.skip()) {
            sim.enterReady()
            audio.playSfx("ui_click", settings, 0.65f)
        }
    }

    override fun selectPreset(preset: BoardPreset) {
        selectedPreset = preset
    }

    override fun setCozyMode(cozy: Boolean) {
        selectedCozyMode = cozy
    }

    override fun startPlaySelected() {
        val today = todayIso()
        val seed = if (selectedPreset.isDaily) {
            DailySeedHelper.seedForDate(today)
        } else {
            Random.nextLong()
        }
        val dailyDate = if (selectedPreset.isDaily) today else null
        savedSnapshot = null
        repository.saveSnapshot(null)
        sim.startNewBoard(selectedPreset, selectedCozyMode, seed, dailyDate)
        cameraCtrl.resetForBoard(sim.width, sim.height, sim.preset)
        worldRenderer.resetAnimationsForBoard(sim.width * sim.height)
    }

    override fun resumeSavedBoard() {
        val snap = savedSnapshot ?: return
        sim.restoreFromSnapshot(snap)
        selectedPreset = snap.preset
        selectedCozyMode = snap.cozyMode
        cameraCtrl.resetForBoard(sim.width, sim.height, sim.preset)
        worldRenderer.resetAnimationsForBoard(sim.width * sim.height)
    }

    override fun restartCurrentBoard() {
        val keepSeed = sim.seed
        val keepPreset = sim.preset
        val keepCozy = sim.cozyMode
        val keepDaily = sim.dailyDate
        savedSnapshot = null
        repository.saveSnapshot(null)
        sim.startNewBoard(keepPreset, keepCozy, keepSeed, keepDaily)
        cameraCtrl.resetForBoard(sim.width, sim.height, sim.preset)
        worldRenderer.resetAnimationsForBoard(sim.width * sim.height)
    }

    override fun returnToMainMenu() {
        val snap = sim.toSnapshot()
        if (snap != null) {
            savedSnapshot = snap
            repository.saveSnapshot(snap)
        }
        modal = ActiveModal.NONE
        sim.enterReady()
    }

    override fun openSettings() {
        modal = ActiveModal.SETTINGS
    }

    override fun closeSettings() {
        modal = ActiveModal.NONE
        repository.saveSettings(settings, explicitUserReducedMotion)
    }

    override fun openAbout() {
        aboutReturnModal = if (modal == ActiveModal.SETTINGS) ActiveModal.SETTINGS else ActiveModal.NONE
        modal = ActiveModal.ABOUT
    }

    override fun closeAbout() {
        modal = aboutReturnModal
    }

    override fun openResetConfirm() {
        modal = ActiveModal.RESET_CONFIRM
    }

    override fun closeResetConfirm() {
        modal = ActiveModal.SETTINGS
    }

    override fun confirmResetBestTimes() {
        repository.resetBestTimes()
        modal = ActiveModal.SETTINGS
    }

    override fun openPrivacyPolicy() {
        onOpenPrivacyPolicy()
    }

    override fun openRateApp() {
        onRateApp()
    }

    override fun toggleSound() {
        settings = settings.copy(soundEnabled = !settings.soundEnabled)
        repository.saveSettings(settings, explicitUserReducedMotion)
    }

    override fun toggleMusic() {
        settings = settings.copy(musicEnabled = !settings.musicEnabled)
        repository.saveSettings(settings, explicitUserReducedMotion)
    }

    override fun toggleHaptics() {
        settings = settings.copy(hapticsEnabled = !settings.hapticsEnabled)
        repository.saveSettings(settings, explicitUserReducedMotion)
        if (settings.hapticsEnabled) {
            audio.vibrate(HapticType.LIGHT_TAP, settings)
        }
    }

    override fun toggleTheme() {
        val next = if (settings.theme == MeadowThemeId.SUNNY_DAY) {
            MeadowThemeId.TWILIGHT_GARDEN
        } else {
            MeadowThemeId.SUNNY_DAY
        }
        settings = settings.copy(theme = next)
        repository.saveSettings(settings, explicitUserReducedMotion)
    }

    override fun toggleReducedMotion() {
        explicitUserReducedMotion = !explicitUserReducedMotion
        settings = settings.copy(
            reducedMotion = explicitUserReducedMotion || buildInfo.systemReducedMotionProvider(),
        )
        repository.saveSettings(settings, explicitUserReducedMotion)
    }

    override fun cycleLongPressSpeed() {
        val next = when (settings.longPressSpeed) {
            LongPressSpeed.NORMAL -> LongPressSpeed.FAST
            LongPressSpeed.FAST -> LongPressSpeed.OFF
            LongPressSpeed.OFF -> LongPressSpeed.NORMAL
        }
        settings = settings.copy(longPressSpeed = next)
        repository.saveSettings(settings, explicitUserReducedMotion)
    }

    override fun toggleTapToChord() {
        settings = settings.copy(tapToChordEnabled = !settings.tapToChordEnabled)
        repository.saveSettings(settings, explicitUserReducedMotion)
    }

    override fun onUiClick() {
        audio.playSfx("ui_click", settings, 0.75f)
    }

    override fun onHintPressed() {
        if (!sim.cozyMode || sim.hintsRemaining <= 0) {
            audio.playSfx("chord_nudge", settings, 0.6f)
            return
        }
        sim.useHint()
    }

    override fun onFitViewPressed() {
        if (!cameraCtrl.isAtFitView()) {
            cameraCtrl.fitToView()
            audio.playSfx("ui_click", settings, 0.7f)
        }
    }

    override fun onLongPressOppositeTriggered(col: Int, row: Int) {
        val cell = sim.cellAt(col, row) ?: return
        if (sim.actionMode == ActionMode.REVEAL) {
            if (cell.state == CellState.COVERED || cell.state == CellState.FLAGGED) {
                sim.toggleFlag(col, row)
            }
        } else {
            if (cell.state == CellState.COVERED) {
                sim.reveal(col, row)
            } else if (cell.state == CellState.FLAGGED) {
                sim.toggleFlag(col, row)
            }
        }
    }

    private fun todayIso(): String = LocalDate.now().toString()

    private fun yesterdayIso(): String = LocalDate.now().minusDays(1).toString()

    companion object {
        const val PRIVACY_POLICY_URL: String =
            "https://guyguy2.github.io/MeadowMinesweeper/privacy.html"
    }
}
