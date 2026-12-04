package com.happypuppy.meadowminesweeper.audio

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.audio.Music
import com.badlogic.gdx.audio.Sound
import com.badlogic.gdx.utils.TimeUtils
import com.happypuppy.meadowminesweeper.sim.GamePhase
import com.happypuppy.meadowminesweeper.sim.GameSettings
import com.happypuppy.meadowminesweeper.sim.MeadowThemeId

enum class HapticType(val durationMs: Int) {
    LIGHT_TAP(12),
    FLAG_TICK(22),
    HONEY_SAVE(36),
    BEE_BUZZ(60),
}

/**
 * Cooldown-throttled SFX, ascending pentatonic cascade chimes, dual-theme cozy BGM,
 * and settings-gated haptic feedback for Meadow Minesweeper.
 */
class MeadowAudioController {
    private val sfxMap = HashMap<String, Sound>()
    private val bloomChimes = ArrayList<Sound>(6)
    private val lastPlayedMs = HashMap<String, Long>()

    private var dayMusic: Music? = null
    private var twilightMusic: Music? = null
    private var activeThemeMusic: MeadowThemeId? = null

    fun load() {
        val names = listOf(
            "tile_pop",
            "flag_place",
            "flag_remove",
            "chord_burst",
            "chord_nudge",
            "honey_shield",
            "firefly_hint",
            "bee_wake",
            "victory_fanfare",
            "ui_click",
        )
        for (name in names) {
            sfxMap[name] = Gdx.audio.newSound(Gdx.files.internal("sfx/$name.wav"))
        }
        for (i in 1..6) {
            bloomChimes.add(Gdx.audio.newSound(Gdx.files.internal("sfx/bloom_chime_$i.wav")))
        }
        dayMusic = Gdx.audio.newMusic(Gdx.files.internal("music/meadow_day_loop.wav")).apply {
            isLooping = true
            volume = BGM_VOLUME
        }
        twilightMusic = Gdx.audio.newMusic(Gdx.files.internal("music/meadow_twilight_loop.wav")).apply {
            isLooping = true
            volume = BGM_VOLUME
        }
    }

    fun playSfx(key: String, settings: GameSettings, volume: Float = 0.85f) {
        if (!settings.soundEnabled) return
        val sound = sfxMap[key] ?: return
        val now = TimeUtils.millis()
        val prev = lastPlayedMs[key] ?: 0L
        if (now - prev < COOLDOWN_MS) return
        lastPlayedMs[key] = now
        sound.play(volume)
    }

    fun playBloomChime(waveRing: Int, settings: GameSettings) {
        if (!settings.soundEnabled || bloomChimes.isEmpty()) return
        val now = TimeUtils.millis()
        val prev = lastPlayedMs[KEY_BLOOM_CHIME] ?: 0L
        if (now - prev < COOLDOWN_MS) return
        lastPlayedMs[KEY_BLOOM_CHIME] = now
        val noteIndex = waveRing.coerceIn(0, bloomChimes.lastIndex)
        bloomChimes[noteIndex].play(0.78f)
    }

    fun updateMusic(phase: GamePhase, settings: GameSettings) {
        val shouldPlay = settings.musicEnabled &&
            (phase == GamePhase.READY || phase == GamePhase.PLAYING || phase == GamePhase.PAUSED)
        if (!shouldPlay) {
            pauseMusic()
            return
        }

        val targetVolume = if (phase == GamePhase.PAUSED) BGM_PAUSED_VOLUME else BGM_VOLUME
        val wantedTheme = settings.theme
        val active = if (wantedTheme == MeadowThemeId.SUNNY_DAY) dayMusic else twilightMusic
        val other = if (wantedTheme == MeadowThemeId.SUNNY_DAY) twilightMusic else dayMusic

        if (other?.isPlaying == true) {
            other.pause()
        }
        if (active != null) {
            active.volume = targetVolume
            if (!active.isPlaying) {
                active.play()
            }
            activeThemeMusic = wantedTheme
        }
    }

    fun pauseMusic() {
        if (dayMusic?.isPlaying == true) dayMusic?.pause()
        if (twilightMusic?.isPlaying == true) twilightMusic?.pause()
    }

    fun stopAllSfx() {
        for (sound in sfxMap.values) {
            sound.stop()
        }
        for (chime in bloomChimes) {
            chime.stop()
        }
    }

    fun vibrate(type: HapticType, settings: GameSettings) {
        if (!settings.hapticsEnabled) return
        Gdx.input.vibrate(type.durationMs)
    }

    fun dispose() {
        stopAllSfx()
        for (sound in sfxMap.values) {
            sound.dispose()
        }
        sfxMap.clear()
        for (chime in bloomChimes) {
            chime.dispose()
        }
        bloomChimes.clear()
        dayMusic?.dispose()
        dayMusic = null
        twilightMusic?.dispose()
        twilightMusic = null
    }

    companion object {
        private const val COOLDOWN_MS = 45L
        private const val KEY_BLOOM_CHIME = "bloom_chime"
        private const val BGM_VOLUME = 0.36f
        private const val BGM_PAUSED_VOLUME = 0.16f
    }
}
