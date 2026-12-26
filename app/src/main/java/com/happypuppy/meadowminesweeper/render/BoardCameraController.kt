package com.happypuppy.meadowminesweeper.render

import com.badlogic.gdx.math.Rectangle
import com.happypuppy.meadowminesweeper.sim.BoardPreset
import com.happypuppy.meadowminesweeper.ui.MeadowLayout
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.min

/**
 * Manages board fit scaling, clamped 1-finger pan, pinch-to-zoom around midpoint,
 * and Y-up tile <-> world coordinate transforms inside MeadowLayout.playfieldRect.
 */
class BoardCameraController {
    var cols: Int = 9
        private set
    var rows: Int = 9
        private set
    var fitScale: Float = 1.0f
        private set
    var minScale: Float = 1.0f
        private set
    var maxScale: Float = MAX_ZOOM
        private set
    var zoom: Float = 1.0f
        private set
    var panX: Float = 0f
        private set
    var panY: Float = 0f
        private set
    var canPanOrZoom: Boolean = false
        private set

    fun resetForBoard(cols: Int, rows: Int, preset: BoardPreset) {
        this.cols = cols
        this.rows = rows
        val pf = MeadowLayout.activeChrome.playfieldRect
        val padW = pf.w - 16f
        val padH = pf.h - 16f
        fitScale = min(padW / (cols * BASE_TILE), padH / (rows * BASE_TILE)).coerceAtMost(1.0f)

        if (preset == BoardPreset.SMALL_PATCH) {
            minScale = fitScale
            maxScale = fitScale
            canPanOrZoom = false
            zoom = fitScale
        } else {
            minScale = fitScale
            maxScale = MAX_ZOOM
            canPanOrZoom = true
            zoom = if (preset == BoardPreset.GRAND_MEADOW) {
                0.82f.coerceIn(minScale, maxScale)
            } else {
                fitScale
            }
        }
        panX = 0f
        panY = 0f
        clampPan()
    }

    fun onPlayfieldChanged(preset: BoardPreset) {
        val wasAtFit = isAtFitView()
        val pf = MeadowLayout.activeChrome.playfieldRect
        val padW = pf.w - 16f
        val padH = pf.h - 16f
        fitScale = min(padW / (cols * BASE_TILE), padH / (rows * BASE_TILE)).coerceAtMost(1.0f)
        if (preset == BoardPreset.SMALL_PATCH) {
            minScale = fitScale
            maxScale = fitScale
            canPanOrZoom = false
            zoom = fitScale
            panX = 0f
            panY = 0f
        } else {
            minScale = fitScale
            maxScale = MAX_ZOOM
            canPanOrZoom = true
            if (wasAtFit) {
                zoom = fitScale
                panX = 0f
                panY = 0f
            } else {
                zoom = zoom.coerceIn(minScale, maxScale)
            }
        }
        clampPan()
    }

    fun fitToView() {
        zoom = fitScale
        panX = 0f
        panY = 0f
        clampPan()
    }

    fun isAtFitView(): Boolean =
        !canPanOrZoom || (abs(zoom - fitScale) < 0.02f && abs(panX) < 4f && abs(panY) < 4f)

    fun panBy(dx: Float, dy: Float) {
        if (!canPanOrZoom) return
        panX += dx
        panY += dy
        clampPan()
    }

    fun zoomAround(focusWorldX: Float, focusWorldY: Float, scaleFactor: Float) {
        if (!canPanOrZoom || scaleFactor <= 0f) return
        val oldZoom = zoom
        val newZoom = (oldZoom * scaleFactor).coerceIn(minScale, maxScale)
        if (abs(newZoom - oldZoom) < 0.0001f) return

        val pf = MeadowLayout.activeChrome.playfieldRect
        val relX = focusWorldX - (pf.centerX + panX)
        val relY = focusWorldY - (pf.centerY + panY)
        val ratio = newZoom / oldZoom
        panX += relX * (1f - ratio)
        panY += relY * (1f - ratio)
        zoom = newZoom
        clampPan()
    }

    fun tileSize(): Float = BASE_TILE * zoom

    fun boardPixelWidth(): Float = cols * tileSize()

    fun boardPixelHeight(): Float = rows * tileSize()

    fun boardLeft(): Float = MeadowLayout.activeChrome.playfieldRect.centerX + panX - boardPixelWidth() * 0.5f

    fun boardTop(): Float = MeadowLayout.activeChrome.playfieldRect.centerY + panY + boardPixelHeight() * 0.5f

    fun boardBottom(): Float = boardTop() - boardPixelHeight()

    fun tileScreenRect(col: Int, row: Int, out: Rectangle): Rectangle {
        val ts = tileSize()
        val x = boardLeft() + col * ts
        val y = boardTop() - (row + 1) * ts
        out.set(x, y, ts, ts)
        return out
    }

    fun worldToTile(worldX: Float, worldY: Float, outCoords: IntArray): Boolean {
        if (!MeadowLayout.activeChrome.playfieldRect.contains(worldX, worldY)) return false
        val ts = tileSize()
        if (ts <= 0.1f) return false
        val col = floor((worldX - boardLeft()) / ts).toInt()
        val row = floor((boardTop() - worldY) / ts).toInt()
        if (col !in 0 until cols || row !in 0 until rows) return false
        outCoords[0] = col
        outCoords[1] = row
        return true
    }

    private fun clampPan() {
        val pf = MeadowLayout.activeChrome.playfieldRect
        val halfOverflowX = ((boardPixelWidth() - (pf.w - 16f)) * 0.5f).coerceAtLeast(0f) + OVERSCROLL_MARGIN
        val halfOverflowY = ((boardPixelHeight() - (pf.h - 16f)) * 0.5f).coerceAtLeast(0f) + OVERSCROLL_MARGIN
        val limitX = if (boardPixelWidth() <= pf.w - 16f) 0f else halfOverflowX
        val limitY = if (boardPixelHeight() <= pf.h - 16f) 0f else halfOverflowY
        panX = panX.coerceIn(-limitX, limitX)
        panY = panY.coerceIn(-limitY, limitY)
    }

    companion object {
        const val BASE_TILE = 54f
        const val MAX_ZOOM = 2.4f
        const val OVERSCROLL_MARGIN = 24f
    }
}
