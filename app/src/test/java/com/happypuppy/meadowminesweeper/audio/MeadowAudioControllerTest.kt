package com.happypuppy.meadowminesweeper.audio

import com.badlogic.gdx.audio.Music
import com.happypuppy.meadowminesweeper.sim.GamePhase
import com.happypuppy.meadowminesweeper.sim.GameSettings
import com.happypuppy.meadowminesweeper.sim.MeadowThemeId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MeadowAudioControllerTest {
    private class FakeMusic : Music {
        var playing: Boolean = false
        var currentVolume: Float = 1f
        private var loopingFlag: Boolean = false
        var throwOnCalls: Boolean = false

        var isPlayingCalls: Int = 0
        var setVolumeCalls: Int = 0
        var playCalls: Int = 0
        var pauseCalls: Int = 0

        fun totalIpcCalls(): Int = isPlayingCalls + setVolumeCalls + playCalls + pauseCalls

        override fun play() {
            playCalls++
            if (throwOnCalls) throw IllegalStateException("Simulated MediaPlayer error")
            playing = true
        }

        override fun pause() {
            pauseCalls++
            if (throwOnCalls) throw IllegalStateException("Simulated MediaPlayer error")
            playing = false
        }

        override fun stop() {
            playing = false
        }

        override fun isPlaying(): Boolean {
            isPlayingCalls++
            if (throwOnCalls) throw IllegalStateException("Simulated MediaPlayer error")
            return playing
        }

        override fun setLooping(isLooping: Boolean) {
            loopingFlag = isLooping
        }

        override fun isLooping(): Boolean = loopingFlag

        override fun setVolume(volume: Float) {
            setVolumeCalls++
            if (throwOnCalls) throw IllegalStateException("Simulated MediaPlayer error")
            currentVolume = volume
        }

        override fun getVolume(): Float = currentVolume
        override fun setPan(pan: Float, volume: Float) {}
        override fun setPosition(position: Float) {}
        override fun getPosition(): Float = 0f
        override fun dispose() {
            if (throwOnCalls) throw IllegalStateException("Simulated dispose error")
        }

        override fun setOnCompletionListener(listener: Music.OnCompletionListener?) {}
    }

    @Test
    fun steadyStateFramesIssueZeroMediaPlayerCalls() {
        val day = FakeMusic()
        val twilight = FakeMusic()
        val audio = MeadowAudioController(initialDayMusic = day, initialTwilightMusic = twilight)
        val settings = GameSettings(musicEnabled = true, theme = MeadowThemeId.SUNNY_DAY)

        audio.updateMusic(GamePhase.PLAYING, settings)
        assertTrue(day.playing)
        assertFalse(twilight.playing)
        val initialCalls = day.totalIpcCalls() + twilight.totalIpcCalls()

        // 120 unchanged frames must issue ZERO Binder/MediaPlayer IPC calls.
        repeat(120) {
            audio.updateMusic(GamePhase.PLAYING, settings)
        }
        assertEquals(initialCalls, day.totalIpcCalls() + twilight.totalIpcCalls())
    }

    @Test
    fun pauseMusicForcesResumeSyncAndThemeSwitchUpdatesCorrectTrack() {
        val day = FakeMusic()
        val twilight = FakeMusic()
        val audio = MeadowAudioController(initialDayMusic = day, initialTwilightMusic = twilight)
        val sunny = GameSettings(musicEnabled = true, theme = MeadowThemeId.SUNNY_DAY)
        val dark = sunny.copy(theme = MeadowThemeId.TWILIGHT_GARDEN)

        audio.updateMusic(GamePhase.PLAYING, sunny)
        assertTrue(day.playing)

        // Pause lifecycle marks needsResumeSync so next updateMusic resumes playback.
        audio.pauseMusic()
        assertFalse(day.playing)
        audio.updateMusic(GamePhase.PLAYING, sunny)
        assertTrue(day.playing)

        // Switching theme pauses day track and starts twilight track.
        audio.updateMusic(GamePhase.PLAYING, dark)
        assertFalse(day.playing)
        assertTrue(twilight.playing)

        // Pausing game lowers volume.
        audio.updateMusic(GamePhase.PAUSED, dark)
        assertTrue(twilight.currentVolume < 0.25f)

        // Disabling music stops playback and stays silent with zero calls on steady frames.
        val muted = dark.copy(musicEnabled = false)
        audio.updateMusic(GamePhase.PLAYING, muted)
        assertFalse(twilight.playing)
        val callsAfterMute = day.totalIpcCalls() + twilight.totalIpcCalls()
        repeat(30) {
            audio.updateMusic(GamePhase.PLAYING, muted)
        }
        assertEquals(callsAfterMute, day.totalIpcCalls() + twilight.totalIpcCalls())
    }

    @Test
    fun audioHalExceptionsAreCaughtSafely() {
        val broken = FakeMusic().apply { throwOnCalls = true }
        val audio = MeadowAudioController(initialDayMusic = broken, initialTwilightMusic = broken)
        val settings = GameSettings(musicEnabled = true, theme = MeadowThemeId.SUNNY_DAY)

        audio.updateMusic(GamePhase.PLAYING, settings)
        audio.pauseMusic()
        audio.dispose()
    }
}
