package com.resolvecommunity.awaydoomscrollin

import android.content.Context
import android.content.SharedPreferences

enum class ProtectedApp(
    val packageName: String,
    val preferenceKey: String,
    /** The same app published under another package name in some regions. */
    val alternatePackages: List<String> = emptyList()
) {
    INSTAGRAM("com.instagram.android", "is_instagram_enabled"),
    // TikTok in Korea, Japan and Southeast Asia ("trill") is the same app under
    // another package name. TikTok Lite is a different app and is not covered.
    TIKTOK("com.zhiliaoapp.musically", "is_tiktok_enabled", listOf("com.ss.android.ugc.trill")),
    YOUTUBE("com.google.android.youtube", "is_youtube_enabled");

    val packageNames: List<String> = listOf(packageName) + alternatePackages

    fun owns(pkg: String?): Boolean = pkg == packageName || (pkg != null && pkg in alternatePackages)

    companion object {
        // Read for every accessibility event: one map lookup, nothing allocated.
        private val mainPackageOf: Map<String, String> =
            entries.flatMap { app -> app.alternatePackages.map { it to app.packageName } }.toMap()

        /** A regional package name becomes the app's main one, so protection treats both alike. */
        fun canonicalPackage(pkg: String?): String? = pkg?.let { mainPackageOf[it] ?: it }
    }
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

    fun isEnabled(prefs: SharedPreferences, app: ProtectedApp): Boolean =
        prefs.getBoolean(app.preferenceKey, true)

    fun isEnabled(context: Context, app: ProtectedApp): Boolean =
        isEnabled(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE), app)

    /**
     * Missing and unknown values intentionally resolve to BALANCED. Existing installs therefore
     * keep the published behavior without a migration write or any change to counters/streaks.
     */
    fun getMode(prefs: SharedPreferences, app: ProtectedApp): ProtectionMode =
        ProtectionMode.fromStored(prefs.getString(modeKey(app), null))

    fun hasStoredMode(prefs: SharedPreferences, app: ProtectedApp): Boolean =
        prefs.contains(modeKey(app))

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
     */
    fun setEnabled(
        prefs: SharedPreferences,
        app: ProtectedApp,
        enabled: Boolean,
        resetStreak: Boolean = false
    ): Boolean {
        val editor = prefs.edit().putBoolean(app.preferenceKey, enabled)
        if (resetStreak) editor.putInt("streak_days", 0)
        return editor.commit()
    }
}
