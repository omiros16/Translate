package com.resolvecommunity.awaydoomscrollin

import android.content.Context
import android.content.SharedPreferences

enum class ProtectedApp(val packageName: String, val preferenceKey: String, val displayName: String) {
    INSTAGRAM("com.instagram.android", "is_instagram_enabled", "Instagram"),
    YOUTUBE("com.google.android.youtube", "is_youtube_enabled", "YouTube")
}

enum class ProtectionMode {
    BALANCED,
    STRICT;

    companion object {
        fun fromStored(value: String?): ProtectionMode =
            entries.firstOrNull { it.name == value } ?: BALANCED
    }
}

object ProtectionPreferences {
    const val PREFS_NAME = "away_doomscroll_prefs"

    /** Opt-in, off by default: Instagram opened from outside goes to Messages. */
    const val INSTAGRAM_OPEN_IN_MESSAGES_KEY = "instagram_open_in_messages"

    fun opensInstagramInMessages(prefs: SharedPreferences): Boolean =
        prefs.getBoolean(INSTAGRAM_OPEN_IN_MESSAGES_KEY, false)

    fun opensInstagramInMessages(context: Context): Boolean =
        opensInstagramInMessages(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))

    fun setOpensInstagramInMessages(prefs: SharedPreferences, enabled: Boolean): Boolean =
        prefs.edit().putBoolean(INSTAGRAM_OPEN_IN_MESSAGES_KEY, enabled).commit()

    private fun modeKey(app: ProtectedApp): String =
        "protection_mode_${app.name.lowercase()}"

    /**
     * Opt-in and one-way: once set, nothing in the app turns protection off or
     * removes the lock. It goes with the app's data, when the app is uninstalled.
     */
    private const val LOCKED_KEY = "protection_locked"

    fun isLocked(prefs: SharedPreferences): Boolean = prefs.getBoolean(LOCKED_KEY, false)

    /** Turns both apps on and keeps them on. */
    fun lock(prefs: SharedPreferences): Boolean {
        val editor = prefs.edit().putBoolean(LOCKED_KEY, true)
        ProtectedApp.entries.forEach { editor.putBoolean(it.preferenceKey, true) }
        return editor.commit()
    }

    fun isEnabled(prefs: SharedPreferences, app: ProtectedApp): Boolean =
        isLocked(prefs) || prefs.getBoolean(app.preferenceKey, true)

    fun isEnabled(context: Context, app: ProtectedApp): Boolean =
        isEnabled(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE), app)

    /**
     * Missing and unknown values intentionally resolve to BALANCED. Existing installs therefore
     * keep the published behavior without a migration write or any change to counters/streaks.
     */
    fun getMode(prefs: SharedPreferences, app: ProtectedApp): ProtectionMode =
        ProtectionMode.fromStored(prefs.getString(modeKey(app), null))

    fun getMode(context: Context, app: ProtectedApp): ProtectionMode =
        getMode(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE), app)

    fun setMode(
        prefs: SharedPreferences,
        app: ProtectedApp,
        mode: ProtectionMode
    ): Boolean = prefs.edit().putString(modeKey(app), mode.name).commit()

    /**
     * Persist user-facing shield changes synchronously so the accessibility service
     * cannot restart with an older value while the user switches to a target app.
     * Returns false and changes nothing when protection is locked.
     */
    fun setEnabled(
        prefs: SharedPreferences,
        app: ProtectedApp,
        enabled: Boolean,
        resetStreak: Boolean = false
    ): Boolean {
        if (!enabled && isLocked(prefs)) return false
        val editor = prefs.edit().putBoolean(app.preferenceKey, enabled)
        if (resetStreak) editor.putInt("streak_days", 0)
        return editor.commit()
    }
}
