package com.resolvecommunity.awaydoomscrollin

import android.app.Application
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HiddenFeedAudioTest {
    private val manager = ApplicationProvider.getApplicationContext<Application>()
        .getSystemService(AudioManager::class.java)
    private val shadow = shadowOf(manager)
    private var shade = false
    private lateinit var audio: HiddenFeedAudio

    @Before fun prepare() {
        audio = HiddenFeedAudio(ApplicationProvider.getApplicationContext(),
            Handler(Looper.getMainLooper()), shadeOpen = { shade })
    }
    private fun play(vararg usages: Int) {
        shadow.setActivePlaybackConfigurationsFor(
            usages.map { AudioAttributes.Builder().setUsage(it).build() }, true)
        run(0)
    }
    private fun run(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    private val taken get() = shadow.lastAudioFocusRequest != null

    @Test fun aSilentFeedIsLeftAlone() {
        audio.setCovered(true)
        run(1_000)
        assertFalse(taken)
    }
    @Test fun aReelThatStartsUnderTheCoverIsSilenced() {
        audio.setCovered(true)
        play(AudioAttributes.USAGE_MEDIA)
        assertEquals(AudioManager.AUDIOFOCUS_GAIN, shadow.lastAudioFocusRequest.durationHint)
    }
    @Test fun aReelAlreadyPlayingWhenTheCoverComesIsSilenced() {
        play(AudioAttributes.USAGE_MEDIA)
        audio.setCovered(true)
        assertTrue(taken)
    }
    @Test fun theSoundIsGivenBackWhenTheCoverGoes() {
        audio.setCovered(true)
        play(AudioAttributes.USAGE_MEDIA)
        audio.setCovered(false)
        assertNull(shadow.lastAbandonedAudioFocusRequest)
        run(HiddenFeedAudio.RELEASE_DELAY_MS)
        assertNotNull(shadow.lastAbandonedAudioFocusRequest)
    }
    @Test fun aTabSwitchKeepsTheSilence() {
        audio.setCovered(true)
        play(AudioAttributes.USAGE_MEDIA)
        audio.setCovered(false)
        audio.setCovered(true)
        run(1_000)
        assertNull(shadow.lastAbandonedAudioFocusRequest)
    }
    @Test fun nothingIsTakenWithoutACover() {
        play(AudioAttributes.USAGE_MEDIA)
        run(1_000)
        assertFalse(taken)
    }
    @Test fun musicFromBeforeInstagramKeepsPlaying() {
        shadow.setIsMusicActive(true)
        audio.onInstagramOpened()
        play(AudioAttributes.USAGE_MEDIA)
        audio.setCovered(true)
        run(1_000)
        assertFalse(taken)
    }
    @Test fun musicStartedFromTheShadeKeepsPlaying() {
        audio.setCovered(true)
        shade = true
        play(AudioAttributes.USAGE_MEDIA)
        shade = false
        play(AudioAttributes.USAGE_MEDIA)
        assertFalse(taken)
    }
    @Test fun callsAndAlarmsAreNotTouched() {
        audio.setCovered(true)
        play(AudioAttributes.USAGE_VOICE_COMMUNICATION, AudioAttributes.USAGE_ALARM)
        assertFalse(taken)
    }
}
