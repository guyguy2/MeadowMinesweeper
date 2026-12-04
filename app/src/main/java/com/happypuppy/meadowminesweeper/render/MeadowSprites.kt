package com.happypuppy.meadowminesweeper.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.Texture.TextureFilter
import com.badlogic.gdx.graphics.g2d.BitmapFont
import com.happypuppy.meadowminesweeper.sim.FlowerVariant

/**
 * Centralized sprite, backdrop, and font loader with MipMapLinearLinear filtering
 * for razor-sharp zoom across 0.7x..2.4x and clean disposal.
 */
class MeadowSprites {
    lateinit var bgDay: Texture private set
    lateinit var bgTwilight: Texture private set
    lateinit var tileGrassA: Texture private set
    lateinit var tileGrassB: Texture private set
    lateinit var tileSoil: Texture private set

    lateinit var flowerDaisy: Texture private set
    lateinit var flowerTulip: Texture private set
    lateinit var flowerLavender: Texture private set
    lateinit var flowerButtercup: Texture private set

    lateinit var markerFlag: Texture private set
    lateinit var beeSleeping: Texture private set
    lateinit var beeStartled: Texture private set
    lateinit var beeHoneySealed: Texture private set

    lateinit var iconHoneyJar: Texture private set
    lateinit var iconFirefly: Texture private set
    lateinit var iconFitView: Texture private set

    lateinit var particlePetal: Texture private set
    lateinit var particleSparkle: Texture private set
    lateinit var happyPuppyLogo: Texture private set

    lateinit var whitePixel: Texture private set
    lateinit var font: BitmapFont private set

    private val allTextures = ArrayList<Texture>(22)

    fun load() {
        bgDay = loadTexture("sprites/bg_meadow_day.png", mipmap = false)
        bgTwilight = loadTexture("sprites/bg_meadow_twilight.png", mipmap = false)
        tileGrassA = loadTexture("sprites/tile_grass_hidden_a.png", mipmap = true)
        tileGrassB = loadTexture("sprites/tile_grass_hidden_b.png", mipmap = true)
        tileSoil = loadTexture("sprites/tile_soil_revealed.png", mipmap = true)

        flowerDaisy = loadTexture("sprites/flower_daisy.png", mipmap = true)
        flowerTulip = loadTexture("sprites/flower_tulip.png", mipmap = true)
        flowerLavender = loadTexture("sprites/flower_lavender.png", mipmap = true)
        flowerButtercup = loadTexture("sprites/flower_buttercup.png", mipmap = true)

        markerFlag = loadTexture("sprites/marker_flower_flag.png", mipmap = true)
        beeSleeping = loadTexture("sprites/bee_sleeping.png", mipmap = true)
        beeStartled = loadTexture("sprites/bee_startled.png", mipmap = true)
        beeHoneySealed = loadTexture("sprites/bee_honey_sealed.png", mipmap = true)

        iconHoneyJar = loadTexture("sprites/icon_honey_jar.png", mipmap = true)
        iconFirefly = loadTexture("sprites/icon_firefly.png", mipmap = true)
        iconFitView = loadTexture("sprites/icon_fit_view.png", mipmap = true)

        particlePetal = loadTexture("sprites/particle_petal.png", mipmap = true)
        particleSparkle = loadTexture("sprites/particle_sparkle.png", mipmap = true)
        happyPuppyLogo = loadTexture("images/happy_puppy_logo.png", mipmap = true)

        val pm = Pixmap(1, 1, Pixmap.Format.RGBA8888)
        pm.setColor(1f, 1f, 1f, 1f)
        pm.fill()
        whitePixel = Texture(pm).also { allTextures.add(it) }
        pm.dispose()

        font = BitmapFont(Gdx.files.internal("fonts/meadow_ui.fnt")).apply {
            region.texture.setFilter(TextureFilter.Linear, TextureFilter.Linear)
            setUseIntegerPositions(false)
        }
    }

    fun flowerTexture(variant: FlowerVariant): Texture = when (variant) {
        FlowerVariant.DAISY -> flowerDaisy
        FlowerVariant.TULIP -> flowerTulip
        FlowerVariant.LAVENDER -> flowerLavender
        FlowerVariant.BUTTERCUP -> flowerButtercup
    }

    private fun loadTexture(path: String, mipmap: Boolean): Texture {
        val tex = Texture(Gdx.files.internal(path), mipmap)
        if (mipmap) {
            tex.setFilter(TextureFilter.MipMapLinearLinear, TextureFilter.Linear)
        } else {
            tex.setFilter(TextureFilter.Linear, TextureFilter.Linear)
        }
        allTextures.add(tex)
        return tex
    }

    fun dispose() {
        for (tex in allTextures) {
            tex.dispose()
        }
        allTextures.clear()
        if (this::font.isInitialized) {
            font.dispose()
        }
    }
}
