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
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val manager = context.getSystemService(AudioManager::class.java)
    private val shadow = shadowOf(manager)
    private var instagramInFront = true
    private lateinit var audio: HiddenFeedAudio

    @Before fun prepare() {
        audio = HiddenFeedAudio(context, Handler(Looper.getMainLooper())) { instagramInFront }
        audio.start()
    }
    private fun play(vararg usages: Int) {
        shadow.setActivePlaybackConfigurationsFor(
            usages.map { AudioAttributes.Builder().setUsage(it).build() }, true)
        run(0)
    }
    private fun run(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))
    private val muted get() = manager.isStreamMute(AudioManager.STREAM_MUSIC)
    private val media = AudioAttributes.USAGE_MEDIA

    @Test fun aSilentFeedIsLeftAlone() {
        audio.setCovered(true)
        run(1_000)
        assertFalse(muted)
        assertNull(shadow.lastAudioFocusRequest)
    }
    @Test fun aReelThatStartsUnderTheCoverIsSilencedAndStopped() {
        audio.setCovered(true)
        play(media)
        assertTrue(muted)
        assertEquals(AudioManager.AUDIOFOCUS_GAIN, shadow.lastAudioFocusRequest.durationHint)
    }
    @Test fun aReelAlreadyPlayingWhenTheCoverComesIsSilenced() {
        play(media)
        assertFalse(muted)
        audio.setCovered(true)
        assertTrue(muted)
    }
    @Test fun theNextVideoUnderTheSameCoverIsSilentFromItsFirstMoment() {
        audio.setCovered(true)
        play(media)
        play()
        assertTrue(muted)
    }
    @Test fun theSoundComesBackWhenTheCoverGoes() {
        audio.setCovered(true)
        play(media)
        audio.setCovered(false)
        assertTrue(muted)
        run(HiddenFeedAudio.RELEASE_DELAY_MS)
        assertFalse(muted)
        assertNotNull(shadow.lastAbandonedAudioFocusRequest)
    }
    @Test fun aTabSwitchKeepsTheSilence() {
        audio.setCovered(true)
        play(media)
        audio.setCovered(false)
        audio.setCovered(true)
        run(1_000)
        assertTrue(muted)
    }
    @Test fun nothingIsTouchedWithoutACover() {
        play(media)
        run(1_000)
        assertFalse(muted)
    }
    @Test fun theUsersMusicKeepsPlaying() {
        instagramInFront = false
        play(media)
        run(60_000)
        instagramInFront = true
        audio.onInstagramOpened()
        audio.setCovered(true)
        assertFalse(muted)
        assertNull(shadow.lastAudioFocusRequest)
    }
    @Test fun silencingWorksAgainAfterTheMusicEnded() {
        theUsersMusicKeepsPlaying()
        play()
        play(media)
        assertTrue(muted)
    }
    @Test fun aFeedVideoThatStartsBeforeItsWindowReportsIsStillInstagrams() {
        instagramInFront = false
        play(media)
        audio.setCovered(true)
        assertFalse(muted)
        run(200)
        audio.onInstagramOpened()
        assertTrue(muted)
    }
    @Test fun callsAndAlarmsAreNotTouched() {
        audio.setCovered(true)
        play(AudioAttributes.USAGE_VOICE_COMMUNICATION, AudioAttributes.USAGE_ALARM)
        assertFalse(muted)
    }
    @Test fun aVolumeTheUserMutedStaysMuted() {
        manager.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
        audio.setCovered(true)
        play(media)
        audio.close()
        assertTrue(muted)
    }
    @Test fun stoppingTheServiceGivesTheSoundBack() {
        audio.setCovered(true)
        play(media)
        audio.close()
        assertFalse(muted)
    }
    @Test fun aServiceThatWasKilledGivesTheSoundBackWhenItReturns() {
        audio.setCovered(true)
        play(media)
        play()
        HiddenFeedAudio(context, Handler(Looper.getMainLooper())) { true }.start()
        assertFalse(muted)
    }
}
