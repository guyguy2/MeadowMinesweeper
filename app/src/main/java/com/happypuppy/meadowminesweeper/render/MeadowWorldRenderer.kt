package com.happypuppy.meadowminesweeper.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Rectangle
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack
import com.badlogic.gdx.utils.viewport.Viewport
import com.happypuppy.meadowminesweeper.sim.BoardCell
import com.happypuppy.meadowminesweeper.sim.CellState
import com.happypuppy.meadowminesweeper.sim.GamePhase
import com.happypuppy.meadowminesweeper.sim.GameSettings
import com.happypuppy.meadowminesweeper.sim.HintKind
import com.happypuppy.meadowminesweeper.sim.MeadowSimulation
import com.happypuppy.meadowminesweeper.ui.GameUiPrimitives
import com.happypuppy.meadowminesweeper.ui.MeadowLayout
import com.happypuppy.meadowminesweeper.ui.MeadowTypography
import com.happypuppy.meadowminesweeper.ui.ThemeGdxColors
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Zero-GC world and board renderer for Meadow Minesweeper.
 * Enforces ScissorStack bounds around the playfield, GL_BLEND hygiene after SpriteBatch.end(),
 * staggered flower bloom wave animations, pooled petal/sparkle particles, and Reduced Motion gating.
 */
class MeadowWorldRenderer(
    private val sprites: MeadowSprites,
    private val cameraCtrl: BoardCameraController,
) {
    private class Particle {
        var active: Boolean = false
        var isSparkle: Boolean = false
        var x: Float = 0f
        var y: Float = 0f
        var vx: Float = 0f
        var vy: Float = 0f
        var rot: Float = 0f
        var vRot: Float = 0f
        var life: Float = 0f
        var maxLife: Float = 0.6f
        var size: Float = 14f
        val color: Color = Color(1f, 1f, 1f, 1f)
    }

    private val particles = Array(MAX_PARTICLES) { Particle() }
    private var nextParticleSlot = 0

    private val cellRevealDelay = FloatArray(MAX_CELLS)
    private val cellRevealAnim = FloatArray(MAX_CELLS) { 1f }
    private val cellFlagAnim = FloatArray(MAX_CELLS) { 1f }

    private val scratchRect = Rectangle()
    private val scratchScissor = Rectangle()
    private val scratchArea = Rectangle()
    private val scratchColor = Color()
    private val glyphLayout = GlyphLayout()

    private var animClock = 0f
    private var rngState = 0x123456789ABCDEF0L

    // Active long-press radial indicator state (updated by MeadowInputController)
    var longPressWorldX: Float = 0f
    var longPressWorldY: Float = 0f
    var longPressProgress: Float = 0f

    // Subtle tile press highlight
    var pressedCol: Int = -1
    var pressedRow: Int = -1

    fun resetAnimationsForBoard(cellCount: Int) {
        val count = min(cellCount, MAX_CELLS)
        for (i in 0 until count) {
            cellRevealDelay[i] = 0f
            cellRevealAnim[i] = 1f
            cellFlagAnim[i] = 1f
        }
        for (p in particles) {
            p.active = false
        }
    }

    fun triggerRevealBloom(col: Int, row: Int, cols: Int, waveRing: Int, adjacentBees: Int, reducedMotion: Boolean) {
        val idx = row * cols + col
        if (idx !in 0 until MAX_CELLS) return
        if (reducedMotion) {
            cellRevealDelay[idx] = 0f
            cellRevealAnim[idx] = 1f
            return
        }
        cellRevealDelay[idx] = (waveRing.coerceAtMost(14)) * 0.035f
        cellRevealAnim[idx] = 0f
        if (adjacentBees == 0) {
            cameraCtrl.tileScreenRect(col, row, scratchRect)
            spawnPetalBurst(
                cx = scratchRect.x + scratchRect.width * 0.5f,
                cy = scratchRect.y + scratchRect.height * 0.5f,
                count = 2,
                reducedMotion = false,
            )
        }
    }

    fun triggerFlagPop(col: Int, row: Int, cols: Int, reducedMotion: Boolean) {
        val idx = row * cols + col
        if (idx !in 0 until MAX_CELLS) return
        cellFlagAnim[idx] = if (reducedMotion) 1f else 0f
    }

    fun spawnHoneyBurst(col: Int, row: Int, reducedMotion: Boolean) {
        if (reducedMotion) return
        cameraCtrl.tileScreenRect(col, row, scratchRect)
        spawnSparkles(
            cx = scratchRect.x + scratchRect.width * 0.5f,
            cy = scratchRect.y + scratchRect.height * 0.5f,
            count = 10,
            r = 0.98f,
            g = 0.72f,
            b = 0.14f,
        )
    }

    fun spawnVictoryPetals(reducedMotion: Boolean) {
        if (reducedMotion) return
        val pf = MeadowLayout.activeChrome.playfieldRect
        for (i in 0 until 24) {
            val px = pf.x + nextUnitFloat() * pf.w
            val py = pf.y + pf.h * (0.35f + nextUnitFloat() * 0.65f)
            spawnPetalBurst(px, py, count = 1, reducedMotion = false)
        }
    }

    fun update(rawDt: Float, cellCount: Int, reducedMotion: Boolean) {
        val dt = rawDt.coerceIn(0f, 0.05f)
        animClock += dt
        val count = min(cellCount, MAX_CELLS)
        for (i in 0 until count) {
            if (cellRevealDelay[i] > 0f) {
                cellRevealDelay[i] = max(0f, cellRevealDelay[i] - dt)
            } else if (cellRevealAnim[i] < 1f) {
                cellRevealAnim[i] = if (reducedMotion) 1f else min(1f, cellRevealAnim[i] + dt * 5.2f)
            }
            if (cellFlagAnim[i] < 1f) {
                cellFlagAnim[i] = if (reducedMotion) 1f else min(1f, cellFlagAnim[i] + dt * 6.5f)
            }
        }
        for (p in particles) {
            if (!p.active) continue
            p.life += dt
            if (p.life >= p.maxLife) {
                p.active = false
                continue
            }
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.vy -= if (p.isSparkle) 12f * dt else 45f * dt
            p.rot += p.vRot * dt
        }
    }

    fun renderBackdrop(
        batch: SpriteBatch,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        settings: GameSettings,
    ) {
        val tex = if (settings.theme.id == "twilight") sprites.bgTwilight else sprites.bgDay
        val scale = max(worldW / tex.width.toFloat(), worldH / tex.height.toFloat())
        val drawW = tex.width * scale
        val drawH = tex.height * scale
        batch.begin()
        batch.setColor(1f, 1f, 1f, 1f)
        batch.draw(
            tex,
            leftX + (worldW - drawW) * 0.5f,
            bottomY + (worldH - drawH) * 0.5f,
            drawW,
            drawH,
        )
        batch.end()
    }

    fun renderBoard(
        viewport: Viewport,
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        sim: MeadowSimulation,
        settings: GameSettings,
        colors: ThemeGdxColors,
    ) {
        val chrome = MeadowLayout.activeChrome
        val pf = chrome.playfieldRect
        // Playfield frame container
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        scratchColor.set(colors.surfaceHud.r, colors.surfaceHud.g, colors.surfaceHud.b, if (colors.isDark) 0.74f else 0.72f)
        GameUiPrimitives.drawCard(shapes, pf, scratchColor, colors.borderSubtle, radius = 16f, borderWidth = 2f)
        shapes.end()

        // Flush and push ScissorStack for board rendering
        scratchArea.set(pf.x + 2f, pf.y + 2f, pf.w - 4f, pf.h - 4f)
        ScissorStack.calculateScissors(viewport.camera, batch.transformMatrix, scratchArea, scratchScissor)
        val pushed = ScissorStack.pushScissors(scratchScissor)

        val cells = sim.cells
        val cols = sim.width
        val rows = sim.height
        val ts = cameraCtrl.tileSize()
        val inset = max(1.0f, ts * 0.035f)
        val revealEnd = sim.phase == GamePhase.GAME_OVER

        // Pass 1: Revealed cell fills & subtle borders (ShapeRenderer)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        // Subtle wooden/stone board backing shadow behind grid
        val bx = cameraCtrl.boardLeft()
        val by = cameraCtrl.boardBottom()
        val bw = cameraCtrl.boardPixelWidth()
        val bh = cameraCtrl.boardPixelHeight()
        GameUiPrimitives.drawRoundedRectFilled(
            shapes,
            bx - 4f,
            by - 4f,
            bw + 8f,
            bh + 8f,
            10f,
            colors.borderSubtle,
        )

        for (i in cells.indices) {
            val cell = cells[i]
            cameraCtrl.tileScreenRect(cell.x, cell.y, scratchRect)
            if (!overlapsPlayfield(scratchRect, pf)) continue

            val showAsRevealedBg = cell.state == CellState.REVEALED ||
                cell.state == CellState.HONEY_SEALED ||
                (revealEnd && cell.hasBee && cell.state != CellState.FLAGGED)

            if (showAsRevealedBg) {
                shapes.color = colors.borderSubtle
                shapes.rect(scratchRect.x, scratchRect.y, scratchRect.width, scratchRect.height)
                if (revealEnd && cell.wokenBee) {
                    shapes.color = colors.accentDanger
                } else {
                    shapes.color = colors.tileRevealedFill
                }
                shapes.rect(
                    scratchRect.x + inset * 0.5f,
                    scratchRect.y + inset * 0.5f,
                    scratchRect.width - inset,
                    scratchRect.height - inset,
                )
            }
        }
        shapes.end()

        // Pass 2: Tile textures, flowers, flags, bees, numerals & particles (SpriteBatch)
        batch.begin()
        val soilAlpha = if (colors.isDark) 0.14f else 0.24f
        for (i in cells.indices) {
            val cell = cells[i]
            cameraCtrl.tileScreenRect(cell.x, cell.y, scratchRect)
            if (!overlapsPlayfield(scratchRect, pf)) continue

            val rx = scratchRect.x + inset * 0.5f
            val ry = scratchRect.y + inset * 0.5f
            val rw = scratchRect.width - inset
            val rh = scratchRect.height - inset

            when {
                cell.state == CellState.REVEALED -> {
                    // Subtle soil wash over WCAG-verified tileRevealedFill
                    batch.setColor(1f, 1f, 1f, soilAlpha)
                    batch.draw(sprites.tileSoil, rx, ry, rw, rh)
                    batch.setColor(1f, 1f, 1f, 1f)

                    if (cell.adjacentBees == 0) {
                        val animT = if (i < MAX_CELLS && cellRevealDelay[i] <= 0f) cellRevealAnim[i] else 0f
                        if (animT > 0.01f) {
                            val scale = springScale(animT, settings.reducedMotion)
                            val fw = rw * 0.72f * scale
                            val fh = rh * 0.72f * scale
                            batch.draw(
                                sprites.flowerTexture(cell.flowerVariant),
                                rx + (rw - fw) * 0.5f,
                                ry + (rh - fh) * 0.5f,
                                fw,
                                fh,
                            )
                        }
                    } else {
                        val numScale = (ts / 46f) * 0.72f
                        GameUiPrimitives.drawCenteredText(
                            batch = batch,
                            font = sprites.font,
                            layout = glyphLayout,
                            text = NUMERAL_STRINGS[cell.adjacentBees.coerceIn(0, NUMERAL_STRINGS.lastIndex)],
                            centerX = rx + rw * 0.5f,
                            centerY = ry + rh * 0.5f,
                            scale = numScale,
                            color = colors.numeral(cell.adjacentBees),
                        )
                    }
                }

                cell.state == CellState.HONEY_SEALED -> {
                    batch.setColor(1f, 1f, 1f, soilAlpha)
                    batch.draw(sprites.tileSoil, rx, ry, rw, rh)
                    batch.setColor(1f, 1f, 1f, 1f)
                    val bwSize = rw * 0.84f
                    val bhSize = rh * 0.84f
                    batch.draw(
                        sprites.beeHoneySealed,
                        rx + (rw - bwSize) * 0.5f,
                        ry + (rh - bhSize) * 0.5f,
                        bwSize,
                        bhSize,
                    )
                }

                revealEnd && cell.hasBee && cell.state != CellState.FLAGGED -> {
                    val tex = if (cell.wokenBee) sprites.beeStartled else sprites.beeSleeping
                    val bwSize = rw * 0.82f
                    val bhSize = rh * 0.82f
                    batch.setColor(1f, 1f, 1f, 1f)
                    batch.draw(
                        tex,
                        rx + (rw - bwSize) * 0.5f,
                        ry + (rh - bhSize) * 0.5f,
                        bwSize,
                        bhSize,
                    )
                }

                else -> {
                    val grassTex = if ((cell.x + cell.y) % 2 == 0) sprites.tileGrassA else sprites.tileGrassB
                    val isPressed = cell.x == pressedCol && cell.y == pressedRow
                    if (isPressed) {
                        batch.setColor(0.84f, 0.90f, 0.84f, 1f)
                    } else if (colors.isDark) {
                        batch.setColor(0.76f, 0.82f, 0.90f, 1f)
                    } else {
                        batch.setColor(1f, 1f, 1f, 1f)
                    }
                    batch.draw(grassTex, rx, ry, rw, rh)
                    batch.setColor(1f, 1f, 1f, 1f)

                    if (cell.state == CellState.FLAGGED) {
                        val anim = if (i < MAX_CELLS) cellFlagAnim[i] else 1f
                        val pop = springScale(anim, settings.reducedMotion)
                        val fw = rw * 0.78f * pop
                        val fh = rh * 0.78f * pop
                        batch.draw(
                            sprites.markerFlag,
                            rx + (rw - fw) * 0.5f,
                            ry + (rh - fh) * 0.5f,
                            fw,
                            fh,
                        )
                        if (revealEnd && !cell.hasBee) {
                            GameUiPrimitives.drawCenteredText(
                                batch = batch,
                                font = sprites.font,
                                layout = glyphLayout,
                                text = "X",
                                centerX = rx + rw * 0.5f,
                                centerY = ry + rh * 0.5f,
                                scale = (ts / 46f) * 0.70f,
                                color = colors.accentDanger,
                            )
                        }
                    }
                }
            }
        }

        // Firefly Hint sprite orbiting hinted cell
        val hint = sim.activeHint
        if (hint != null && sim.phase == GamePhase.PLAYING) {
            cameraCtrl.tileScreenRect(hint.x, hint.y, scratchRect)
            val orbitAngle = if (settings.reducedMotion) 0.8f else animClock * 3.4f
            val orbitR = ts * 0.34f
            val fx = scratchRect.x + scratchRect.width * 0.5f + cos(orbitAngle) * orbitR
            val fy = scratchRect.y + scratchRect.height * 0.5f + sin(orbitAngle) * orbitR
            val iconSize = (ts * 0.58f).coerceIn(22f, 36f)
            batch.setColor(1f, 1f, 1f, 1f)
            batch.draw(sprites.iconFirefly, fx - iconSize * 0.5f, fy - iconSize * 0.5f, iconSize, iconSize)
        }

        // Pooled petals & sparkles
        for (p in particles) {
            if (!p.active) continue
            val t = (p.life / p.maxLife).coerceIn(0f, 1f)
            val alpha = 1f - t * t
            batch.setColor(p.color.r, p.color.g, p.color.b, alpha)
            val tex = if (p.isSparkle) sprites.particleSparkle else sprites.particlePetal
            val half = p.size * 0.5f
            batch.draw(
                tex,
                p.x - half,
                p.y - half,
                half,
                half,
                p.size,
                p.size,
                1f,
                1f,
                p.rot,
                0,
                0,
                tex.width,
                tex.height,
                false,
                false,
            )
        }
        batch.setColor(1f, 1f, 1f, 1f)
        batch.end()

        // Pass 3: Hint ring & long-press radial cue (ShapeRenderer)
        if ((hint != null && sim.phase == GamePhase.PLAYING) || longPressProgress > 0.01f) {
            GameUiPrimitives.enableAlphaBlend()
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            if (hint != null && sim.phase == GamePhase.PLAYING) {
                cameraCtrl.tileScreenRect(hint.x, hint.y, scratchRect)
                val pulse = if (settings.reducedMotion) 0.85f else (0.55f + 0.45f * sin(animClock * 5f))
                val ringColor = when (hint.kind) {
                    HintKind.MISPLACED_FLAG, HintKind.BEE_TO_FLAG -> colors.accentDanger
                    HintKind.SAFE_TO_REVEAL, HintKind.FALLBACK_SAFE -> colors.accentHoney
                }
                scratchColor.set(ringColor.r, ringColor.g, ringColor.b, 0.34f * pulse)
                shapes.color = scratchColor
                shapes.rect(scratchRect.x + 2f, scratchRect.y + 2f, scratchRect.width - 4f, scratchRect.height - 4f)
            }
            if (longPressProgress > 0.01f) {
                drawRadialProgress(shapes, longPressWorldX, longPressWorldY, 34f, longPressProgress, colors.accentHoney)
            }
            shapes.end()
        }

        if (pushed) {
            ScissorStack.popScissors()
        }

        // Hint caption banner floating cleanly at top of playfield
        if (hint != null && sim.phase == GamePhase.PLAYING) {
            val banner = chrome.hintBannerRect
            GameUiPrimitives.enableAlphaBlend()
            shapes.begin(ShapeRenderer.ShapeType.Filled)
            GameUiPrimitives.drawCard(shapes, banner, colors.surfaceHud, colors.accentHoney, radius = 12f, borderWidth = 2f)
            shapes.end()

            batch.begin()
            batch.setColor(1f, 1f, 1f, 1f)
            batch.draw(sprites.iconFirefly, banner.x + 12f, banner.centerY - 14f, 28f, 28f)
            GameUiPrimitives.drawLeftText(
                batch = batch,
                font = sprites.font,
                layout = glyphLayout,
                text = hint.message,
                leftX = banner.x + 48f,
                centerY = banner.centerY,
                scale = MeadowTypography.SUBTITLE,
                color = colors.textPrimary,
            )
            batch.end()
        }
    }

    private fun drawRadialProgress(
        shapes: ShapeRenderer,
        cx: Float,
        cy: Float,
        radius: Float,
        progress: Float,
        color: Color,
    ) {
        val segments = 24
        val activeSegs = MathUtils.ceil(segments * progress.coerceIn(0f, 1f))
        scratchColor.set(0f, 0f, 0f, 0.38f)
        shapes.color = scratchColor
        shapes.circle(cx, cy, radius + 4f, 24)
        shapes.color = color
        for (s in 0 until activeSegs) {
            val ang = (Math.PI * 0.5 - (s.toDouble() / segments) * Math.PI * 2.0).toFloat()
            val px = cx + cos(ang) * radius
            val py = cy + sin(ang) * radius
            shapes.circle(px, py, 3.6f, 8)
        }
    }

    private fun springScale(t: Float, reducedMotion: Boolean): Float {
        if (reducedMotion || t >= 1f) return 1f
        val x = t.coerceIn(0f, 1f)
        return if (x < 0.7f) {
            0.55f + (x / 0.7f) * 0.55f
        } else {
            1.10f - ((x - 0.7f) / 0.3f) * 0.10f
        }
    }

    private fun overlapsPlayfield(r: Rectangle, pf: com.happypuppy.meadowminesweeper.ui.LayoutRect): Boolean =
        r.x + r.width >= pf.x && r.x <= pf.right && r.y + r.height >= pf.y && r.y <= pf.top

    private fun spawnPetalBurst(cx: Float, cy: Float, count: Int, reducedMotion: Boolean) {
        if (reducedMotion) return
        for (k in 0 until count) {
            val p = particles[nextParticleSlot]
            nextParticleSlot = (nextParticleSlot + 1) % MAX_PARTICLES
            p.active = true
            p.isSparkle = false
            p.x = cx + (nextUnitFloat() - 0.5f) * 14f
            p.y = cy + (nextUnitFloat() - 0.5f) * 14f
            p.vx = (nextUnitFloat() - 0.5f) * 75f
            p.vy = 28f + nextUnitFloat() * 55f
            p.rot = nextUnitFloat() * 360f
            p.vRot = (nextUnitFloat() - 0.5f) * 260f
            p.life = 0f
            p.maxLife = 0.55f + nextUnitFloat() * 0.35f
            p.size = 14f + nextUnitFloat() * 8f
            when ((nextParticleSlot) % 3) {
                0 -> p.color.set(1f, 0.96f, 0.80f, 1f)
                1 -> p.color.set(1f, 0.74f, 0.42f, 1f)
                else -> p.color.set(0.76f, 0.84f, 1f, 1f)
            }
        }
    }

    private fun spawnSparkles(cx: Float, cy: Float, count: Int, r: Float, g: Float, b: Float) {
        for (k in 0 until count) {
            val p = particles[nextParticleSlot]
            nextParticleSlot = (nextParticleSlot + 1) % MAX_PARTICLES
            val ang = (k.toFloat() / count) * MathUtils.PI2
            val spd = 45f + nextUnitFloat() * 55f
            p.active = true
            p.isSparkle = true
            p.x = cx
            p.y = cy
            p.vx = cos(ang) * spd
            p.vy = sin(ang) * spd
            p.rot = 0f
            p.vRot = 90f
            p.life = 0f
            p.maxLife = 0.48f + nextUnitFloat() * 0.25f
            p.size = 16f + nextUnitFloat() * 6f
            p.color.set(r, g, b, 1f)
        }
    }

    private fun nextUnitFloat(): Float {
        rngState += -0x61c8864680b583ebL
        var z = rngState
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        z = z xor (z ushr 31)
        return ((z ushr 40) and 0xFFFFFFL).toFloat() / 16777216f
    }

    companion object {
        private const val MAX_PARTICLES = 64
        private const val MAX_CELLS = 16 * 24
        private val NUMERAL_STRINGS = arrayOf("", "1", "2", "3", "4", "5", "6", "7", "8")
    }
}
