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
class MeadowAudioController(
    initialDayMusic: Music? = null,
    initialTwilightMusic: Music? = null,
) {
    private val sfxMap = HashMap<String, Sound>()
    private val bloomChimes = ArrayList<Sound>(6)
    private val lastPlayedMs = HashMap<String, Long>()

    private var dayMusic: Music? = initialDayMusic
    private var twilightMusic: Music? = initialTwilightMusic

    private var lastShouldPlay: Boolean? = null
    private var lastTheme: MeadowThemeId? = null
    private var lastVolume: Float = -1f
    private var needsResumeSync: Boolean = true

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
            try {
                sfxMap[name] = Gdx.audio.newSound(Gdx.files.internal("sfx/$name.wav"))
            } catch (e: RuntimeException) {
                logAudioError("load sfx/$name", e)
            }
        }
        for (i in 1..6) {
            try {
                bloomChimes.add(Gdx.audio.newSound(Gdx.files.internal("sfx/bloom_chime_$i.wav")))
            } catch (e: RuntimeException) {
                logAudioError("load bloom_chime_$i", e)
            }
        }
        dayMusic = try {
            Gdx.audio.newMusic(Gdx.files.internal("music/meadow_day_loop.wav")).apply {
                isLooping = true
                volume = BGM_VOLUME
            }
        } catch (e: RuntimeException) {
            logAudioError("load dayMusic", e)
            null
        }
        twilightMusic = try {
            Gdx.audio.newMusic(Gdx.files.internal("music/meadow_twilight_loop.wav")).apply {
                isLooping = true
                volume = BGM_VOLUME
            }
        } catch (e: RuntimeException) {
            logAudioError("load twilightMusic", e)
            null
        }
        needsResumeSync = true
    }

    fun playSfx(key: String, settings: GameSettings, volume: Float = 0.85f) {
        if (!settings.soundEnabled) return
        val sound = sfxMap[key] ?: return
        val now = TimeUtils.millis()
        val prev = lastPlayedMs[key] ?: 0L
        if (now - prev < COOLDOWN_MS) return
        lastPlayedMs[key] = now
        try {
            sound.play(volume)
        } catch (e: RuntimeException) {
            logAudioError("playSfx:$key", e)
        }
    }

    fun playBloomChime(waveRing: Int, settings: GameSettings) {
        if (!settings.soundEnabled || bloomChimes.isEmpty()) return
        val now = TimeUtils.millis()
        val prev = lastPlayedMs[KEY_BLOOM_CHIME] ?: 0L
        if (now - prev < COOLDOWN_MS) return
        lastPlayedMs[KEY_BLOOM_CHIME] = now
        val noteIndex = waveRing.coerceIn(0, bloomChimes.lastIndex)
        try {
            bloomChimes[noteIndex].play(0.78f)
        } catch (e: RuntimeException) {
            logAudioError("playBloomChime", e)
        }
    }

    fun updateMusic(phase: GamePhase, settings: GameSettings) {
        val shouldPlay = settings.musicEnabled &&
            (phase == GamePhase.READY || phase == GamePhase.PLAYING || phase == GamePhase.PAUSED)
        val targetVolume = if (phase == GamePhase.PAUSED) BGM_PAUSED_VOLUME else BGM_VOLUME
        val wantedTheme = settings.theme

        if (!needsResumeSync &&
            lastShouldPlay == shouldPlay &&
            (!shouldPlay || (lastTheme == wantedTheme && lastVolume == targetVolume))
        ) {
            return
        }

        if (!shouldPlay) {
            pauseMusicInternal()
            lastShouldPlay = false
            needsResumeSync = false
            return
        }

        val active = if (wantedTheme == MeadowThemeId.SUNNY_DAY) dayMusic else twilightMusic
        val other = if (wantedTheme == MeadowThemeId.SUNNY_DAY) twilightMusic else dayMusic

        try {
            if (other?.isPlaying == true) {
                other.pause()
            }
            if (active != null) {
                active.volume = targetVolume
                if (!active.isPlaying) {
                    active.play()
                }
            }
            lastShouldPlay = true
            lastTheme = wantedTheme
            lastVolume = targetVolume
            needsResumeSync = false
        } catch (e: RuntimeException) {
            needsResumeSync = true
            logAudioError("updateMusic", e)
        }
    }

    fun pauseMusic() {
        pauseMusicInternal()
        lastShouldPlay = false
        needsResumeSync = true
    }

    private fun pauseMusicInternal() {
        try {
            if (dayMusic?.isPlaying == true) dayMusic?.pause()
        } catch (e: RuntimeException) {
            logAudioError("pause dayMusic", e)
        }
        try {
            if (twilightMusic?.isPlaying == true) twilightMusic?.pause()
        } catch (e: RuntimeException) {
            logAudioError("pause twilightMusic", e)
        }
    }

    fun stopAllSfx() {
        for (sound in sfxMap.values) {
            try {
                sound.stop()
            } catch (e: RuntimeException) {
                logAudioError("stopAllSfx", e)
            }
        }
        for (i in 0 until bloomChimes.size) {
            try {
                bloomChimes[i].stop()
            } catch (e: RuntimeException) {
                logAudioError("stopBloomChime", e)
            }
        }
    }

    fun vibrate(type: HapticType, settings: GameSettings) {
        if (!settings.hapticsEnabled) return
        try {
            Gdx.input.vibrate(type.durationMs)
        } catch (e: RuntimeException) {
            logAudioError("vibrate", e)
        }
    }

    fun dispose() {
        stopAllSfx()
        for (sound in sfxMap.values) {
            try {
                sound.dispose()
            } catch (e: RuntimeException) {
                logAudioError("dispose sfx", e)
            }
        }
        sfxMap.clear()
        for (i in 0 until bloomChimes.size) {
            try {
                bloomChimes[i].dispose()
            } catch (e: RuntimeException) {
                logAudioError("dispose bloomChime", e)
            }
        }
        bloomChimes.clear()
        try {
            dayMusic?.dispose()
        } catch (e: RuntimeException) {
            logAudioError("dispose dayMusic", e)
        }
        dayMusic = null
        try {
            twilightMusic?.dispose()
        } catch (e: RuntimeException) {
            logAudioError("dispose twilightMusic", e)
        }
        twilightMusic = null
        lastShouldPlay = null
        lastTheme = null
        lastVolume = -1f
        needsResumeSync = true
    }

    private fun logAudioError(op: String, e: RuntimeException) {
        Gdx.app?.error("MeadowAudio", "Audio error during $op: ${e.message}")
    }

    companion object {
        private const val COOLDOWN_MS = 45L
        private const val KEY_BLOOM_CHIME = "bloom_chime"
        private const val BGM_VOLUME = 0.36f
        private const val BGM_PAUSED_VOLUME = 0.16f
    }
}
