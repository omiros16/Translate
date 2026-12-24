package com.resolvecommunity.awaydoomscrollin

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Handler

/**
 * Silences the Reel that keeps playing under a curtain.
 *
 * Audio focus is Android's own "someone else is playing now": Instagram stops
 * its video, as it does for a call. It is taken only when something starts to
 * play while a cover is on screen and given back when the cover goes, so
 * Stories, chats and chosen Reels keep their sound. Nothing is recorded or
 * read, and nothing polls: Android reports when playback starts.
 *
 * Music that was already playing when Instagram opened is left alone; Android
 * does not tell which app a sound belongs to.
 */
internal class HiddenFeedAudio(
    context: Context,
    private val handler: Handler,
    /** The notification shade is down: what starts playing now is the user's own player. */
    private val shadeOpen: () -> Boolean = { false }
) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private var covered = false
    private var held = false
    private var otherMusic = false
    private var takes = 0

    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build())
        .setOnAudioFocusChangeListener({ change ->
            if (change < 0) held = false
        }, handler)
        .build()

    private val playback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: List<AudioPlaybackConfiguration>?) =
            onPlaying(configs.orEmpty())
    }

    // A curtain is hidden and shown again within one tab switch; do not hand
    // the sound back in between.
    private val release = Runnable {
        covered = false
        audio?.unregisterAudioPlaybackCallback(playback)
        if (takes > 0) audio?.abandonAudioFocusRequest(request)
        held = false
        takes = 0
    }

    /** Instagram came to the front: whatever plays now is not its feed. */
    fun onInstagramOpened() {
        otherMusic = !held && audio?.isMusicActive == true
    }

    fun setCovered(value: Boolean) {
        val manager = audio ?: return
        handler.removeCallbacks(release)
        if (!value) {
            if (covered) handler.postDelayed(release, RELEASE_DELAY_MS)
            return
        }
        if (covered) return
        covered = true
        manager.registerAudioPlaybackCallback(playback, handler)
        onPlaying(manager.activePlaybackConfigurations)
    }

    /** Service stopped: give the sound back at once. */
    fun close() {
        handler.removeCallbacks(release)
        if (covered) release.run()
    }

    private fun onPlaying(configs: List<AudioPlaybackConfiguration>) {
        if (!covered || held || otherMusic || takes >= MAX_TAKES ||
            configs.none { it.audioAttributes.usage == AudioAttributes.USAGE_MEDIA }) return
        if (shadeOpen()) {
            otherMusic = true
            return
        }
        takes++
        held = audio?.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    companion object {
        const val RELEASE_DELAY_MS = 250L

        /** Per cover. Then the sound wins: the user may have pressed play on their own music. */
        const val MAX_TAKES = 3
    }
}
