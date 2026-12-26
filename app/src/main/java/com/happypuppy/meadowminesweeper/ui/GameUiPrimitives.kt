package com.happypuppy.meadowminesweeper.ui

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.meadowminesweeper.sim.MeadowThemeId

/**
 * Pre-allocated libGDX Color mirror of MeadowPalette to guarantee zero per-frame
 * Color allocations during render().
 */
class ThemeGdxColors(palette: MeadowPalette) {
    val isDark: Boolean = palette.isDark
    val bgCanvas: Color = palette.bgCanvas.toGdx()
    val surfaceHud: Color = palette.surfaceHud.toGdx()
    val surfaceCardElevated: Color = palette.surfaceCardElevated.toGdx()
    val borderSubtle: Color = palette.borderSubtle.toGdx()
    val scrimModal: Color = palette.scrimModal.toGdx()
    val textPrimary: Color = palette.textPrimary.toGdx()
    val textSecondary: Color = palette.textSecondary.toGdx()
    val accentPrimary: Color = palette.accentPrimary.toGdx()
    val accentPrimaryText: Color = palette.accentPrimaryText.toGdx()
    val textOnAccentPrimary: Color = palette.textOnAccentPrimary.toGdx()
    val accentHoney: Color = palette.accentHoney.toGdx()
    val accentHoneyText: Color = palette.accentHoneyText.toGdx()
    val textOnAccentHoney: Color = palette.textOnAccentHoney.toGdx()
    val accentDanger: Color = palette.accentDanger.toGdx()
    val accentDangerText: Color = palette.accentDangerText.toGdx()
    val textOnAccentDanger: Color = palette.textOnAccentDanger.toGdx()
    val tileRevealedFill: Color = palette.tileRevealedFill.toGdx()
    val numeralColors: Array<Color> = Array(palette.numeralColors.size) { i ->
        palette.numeralColors[i].toGdx()
    }

    fun numeral(count: Int): Color = numeralColors[(count - 1).coerceIn(0, numeralColors.lastIndex)]

    companion object {
        val SUNNY: ThemeGdxColors = ThemeGdxColors(MeadowTheme.SUNNY_DAY)
        val TWILIGHT: ThemeGdxColors = ThemeGdxColors(MeadowTheme.TWILIGHT_GARDEN)

        fun forId(id: MeadowThemeId): ThemeGdxColors = when (id) {
            MeadowThemeId.SUNNY_DAY -> SUNNY
            MeadowThemeId.TWILIGHT_GARDEN -> TWILIGHT
        }

        private fun RgbColor.toGdx(): Color = Color(r / 255f, g / 255f, b / 255f, a)
    }
}

object GameUiPrimitives {
    /**
     * Always call before ShapeRenderer passes that use translucent colors,
     * because SpriteBatch.end() disables GL_BLEND.
     */
    fun enableAlphaBlend() {
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
    }

    fun drawRoundedRectFilled(
        shapes: ShapeRenderer,
        x: Float,
        y: Float,
        w: Float,
        h: Float,
        radius: Float,
        color: Color,
    ) {
        if (w <= 0f || h <= 0f) return
        val r = radius.coerceAtMost(minOf(w, h) * 0.5f)
        shapes.color = color
        if (r <= 0.5f) {
            shapes.rect(x, y, w, h)
            return
        }
        shapes.rect(x + r, y, w - 2f * r, h)
        shapes.rect(x, y + r, r, h - 2f * r)
        shapes.rect(x + w - r, y + r, r, h - 2f * r)
        shapes.arc(x + r, y + r, r, 180f, 90f, 14)
        shapes.arc(x + w - r, y + r, r, 270f, 90f, 14)
        shapes.arc(x + r, y + h - r, r, 90f, 90f, 14)
        shapes.arc(x + w - r, y + h - r, r, 0f, 90f, 14)
    }

    fun drawCard(
        shapes: ShapeRenderer,
        rect: LayoutRect,
        fill: Color,
        border: Color,
        radius: Float = 16f,
        borderWidth: Float = 2f,
    ) {
        drawRoundedRectFilled(
            shapes,
            rect.x - borderWidth,
            rect.y - borderWidth,
            rect.w + borderWidth * 2f,
            rect.h + borderWidth * 2f,
            radius + borderWidth,
            border,
        )
        drawRoundedRectFilled(shapes, rect.x, rect.y, rect.w, rect.h, radius, fill)
    }

    fun drawModalBackdropAndCard(
        shapes: ShapeRenderer,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        card: LayoutRect,
        colors: ThemeGdxColors,
        borderColor: Color = colors.borderSubtle,
    ) {
        enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        shapes.color = colors.scrimModal
        shapes.rect(leftX, bottomY, worldW, worldH)
        drawCard(shapes, card, colors.surfaceHud, borderColor, radius = 16f, borderWidth = 2f)
        shapes.end()
    }

    fun drawCenteredText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        centerX: Float,
        centerY: Float,
        scale: Float = 1f,
        color: Color,
    ) {
        font.data.setScale(scale)
        font.color = color
        layout.setText(font, text)
        font.draw(batch, layout, centerX - layout.width * 0.5f, centerY + layout.height * 0.5f)
    }

    fun drawLeftText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        leftX: Float,
        centerY: Float,
        scale: Float = 1f,
        color: Color,
    ) {
        font.data.setScale(scale)
        font.color = color
        layout.setText(font, text)
        font.draw(batch, layout, leftX, centerY + layout.height * 0.5f)
    }

    fun drawRightText(
        batch: SpriteBatch,
        font: BitmapFont,
        layout: GlyphLayout,
        text: String,
        rightX: Float,
        centerY: Float,
        scale: Float = 1f,
        color: Color,
    ) {
        font.data.setScale(scale)
        font.color = color
        layout.setText(font, text)
        font.draw(batch, layout, rightX - layout.width, centerY + layout.height * 0.5f)
    }
}
