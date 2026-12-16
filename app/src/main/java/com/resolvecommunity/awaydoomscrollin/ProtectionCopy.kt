package com.resolvecommunity.awaydoomscrollin

/** What each mode covers, shared by setup and the Apps screen. */
internal object ProtectionCopy {
    /** What both modes share, then what each mode adds. */
    data class ModeScope(val both: String, val balanced: String, val strict: String)

    fun scope(app: ProtectedApp) = when (app) {
        ProtectedApp.INSTAGRAM -> ModeScope(
            both = AppText.get(R.string.scope_ig_both),
            balanced = AppText.get(R.string.scope_ig_balanced),
            strict = AppText.get(R.string.scope_ig_strict)
        )
        ProtectedApp.YOUTUBE -> ModeScope(
            both = AppText.get(R.string.scope_yt_both),
            balanced = AppText.get(R.string.scope_yt_balanced),
            strict = AppText.get(R.string.scope_yt_strict)
        )
    }

    /** One line under the mode picker: only what the selected mode changes. */
    fun modeSummary(app: ProtectedApp, mode: ProtectionMode): String = AppText.get(
        when (app) {
            ProtectedApp.INSTAGRAM -> when (mode) {
                ProtectionMode.BALANCED -> R.string.mode_summary_ig_balanced
                ProtectionMode.STRICT -> R.string.mode_summary_ig_strict
            }
            ProtectedApp.YOUTUBE -> when (mode) {
                ProtectionMode.BALANCED -> R.string.mode_summary_yt_balanced
                ProtectionMode.STRICT -> R.string.mode_summary_yt_strict
            }
        }
    )
}
