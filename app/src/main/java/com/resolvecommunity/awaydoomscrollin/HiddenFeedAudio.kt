package com.resolvecommunity.awaydoomscrollin

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Handler
import android.os.SystemClock

/**
 * Silences the video that plays under an Instagram curtain.
 *
 * Two steps, both at the moment Android reports that Instagram plays:
 *  - the media volume is muted, which works whatever Instagram does;
 *  - audio focus is taken, so Instagram also stops the video, as for a call.
 * Both are undone when the cover goes, so Stories, chats and chosen Reels keep
 * their sound. Nothing is recorded or listened to, and nothing polls.
 *
 * Android does not say which app a sound belongs to. A sound counts as
 * Instagram's when it starts while Instagram is in front. While any other
 * sound (the user's music) plays, nothing is touched.
 */
internal class HiddenFeedAudio(
    private val context: Context,
    private val handler: Handler,
    private val instagramInFront: () -> Boolean
) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val prefs get() = context.getSharedPreferences(ProtectionPreferences.PREFS_NAME, Context.MODE_PRIVATE)

    private class Sound(var instagram: Boolean, val startedAt: Long)

    private var sounds: Map<AudioPlaybackConfiguration, Sound> = emptyMap()
    private var started = false
    private var covered = false
    private var silenced = false
    private var mutedByUs = false

    private val focus = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
        .setAudioAttributes(AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build())
        .setOnAudioFocusChangeListener({ }, handler)
        .build()

    private val playback = object : AudioManager.AudioPlaybackCallback() {
        override fun onPlaybackConfigChanged(configs: List<AudioPlaybackConfiguration>?) =
            onSounds(configs.orEmpty())
    }

    // A tab switch hides one curtain and shows the next: no sound in between.
    private val release = Runnable { restoreSound() }

    fun start() {
        val manager = audio ?: return
        if (started) return
        started = true
        // Android ended the app while a video was muted: undo it now.
        if (prefs.getBoolean(KEY_MUTED, false)) {
            mutedByUs = true
            restoreSound()
        }
        manager.registerAudioPlaybackCallback(playback, handler)
        onSounds(manager.activePlaybackConfigurations)
    }

    /**
     * Instagram came to the front. Its video can start a moment before its
     * window reports itself, so a sound that has only just begun is its own.
     */
    fun onInstagramOpened() {
        val now = SystemClock.uptimeMillis()
        sounds.values.forEach { if (now - it.startedAt < JUST_STARTED_MS) it.instagram = true }
        update()
    }

    fun setCovered(value: Boolean) {
        if (covered == value) return
        covered = value
        handler.removeCallbacks(release)
        if (value) update() else if (silenced) handler.postDelayed(release, RELEASE_DELAY_MS)
    }

    /** Service stopped: give the sound back at once. */
    fun close() {
        if (started) audio?.unregisterAudioPlaybackCallback(playback)
        started = false
        covered = false
        sounds = emptyMap()
        handler.removeCallbacks(release)
        restoreSound()
    }

    private fun onSounds(configs: List<AudioPlaybackConfiguration>) {
        val media = configs.filter { it.audioAttributes.usage in MEDIA_USAGES }
        val ended = sounds.filterKeys { it !in media }.values.iterator()
        // Asked at most once, and only when something new plays: a remote call.
        val fromInstagram by lazy(LazyThreadSafetyMode.NONE, instagramInFront)
        sounds = media.associateWith { config ->
            sounds[config]
                // The same player on another speaker, or now muted, is reported as a new one.
                ?: (if (ended.hasNext()) ended.next() else null)
                ?: Sound(fromInstagram, SystemClock.uptimeMillis())
        }
        update()
    }

    private fun update() {
        // Muted once per cover: if the user turns the volume up, that wins.
        if (!covered || silenced || sounds.values.none { it.instagram } ||
            sounds.values.any { !it.instagram }) return
        val manager = audio ?: return
        silenced = true
        if (!manager.isStreamMute(AudioManager.STREAM_MUSIC)) {
            mutedByUs = true
            prefs.edit().putBoolean(KEY_MUTED, true).apply()
            setMuted(true)
        }
        manager.requestAudioFocus(focus)
    }

    private fun restoreSound() {
        if (silenced) audio?.abandonAudioFocusRequest(focus)
        silenced = false
        if (!mutedByUs) return
        mutedByUs = false
        setMuted(false)
        prefs.edit().remove(KEY_MUTED).apply()
    }

    private fun setMuted(muted: Boolean) {
        // Do Not Disturb can refuse volume changes; audio focus still applies.
        runCatching {
            audio?.adjustStreamVolume(AudioManager.STREAM_MUSIC,
                if (muted) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE, 0)
        }
    }

    companion object {
        const val KEY_MUTED = "media_muted_by_curtain"
        const val RELEASE_DELAY_MS = 150L
        const val JUST_STARTED_MS = 1_000L
        private val MEDIA_USAGES = setOf(AudioAttributes.USAGE_MEDIA, AudioAttributes.USAGE_UNKNOWN,
            AudioAttributes.USAGE_GAME)
    }
}
