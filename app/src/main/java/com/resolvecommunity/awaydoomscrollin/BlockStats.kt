package com.resolvecommunity.awaydoomscrollin

import android.content.SharedPreferences
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Local block counters: what the service records when it closes a Reel or
 * Short or covers a feed, and what the screens read back. Nothing here
 * leaves the phone.
 *
 * Per-day keys ("blocks_yyyy-MM-dd", per app, per hour, curtain time) are
 * kept for [KEEP_DAYS] days and then removed, once a day, so the preferences
 * file does not grow with every day of use. All-time totals are kept.
 */
internal object BlockStats {
    const val KEEP_DAYS = 30L
    private const val KEY_TOTAL = "total_blocks"
    private const val KEY_RECENT = "recent_shield_logs"
    private const val KEY_PRUNED_DAY = "stats_pruned_day"
    private const val RECENT_MAX = 10

    private val dailyKey = Regex(
        """(?:blocks|instagram_protection_day|youtube_protection_day)_(\d{4}-\d{2}-\d{2})(?:_.*)?""")

    data class Recent(val app: ProtectedApp, val timeMs: Long)

    private fun appKey(app: ProtectedApp) = "blocks_${app.name.lowercase()}"

    private fun dayKey(day: LocalDate) = "blocks_$day"

    private fun dayAppKey(day: LocalDate, app: ProtectedApp) = "blocks_${day}_${app.name.lowercase()}"

    private fun hourKey(day: LocalDate, hour: Int) = "blocks_${day}_hour_${hour.toString().padStart(2, '0')}"

    fun day(nowMs: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()

    /** Counts one block of [app] at [nowMs] into [editor]; the caller applies it. */
    fun record(
        prefs: SharedPreferences,
        editor: SharedPreferences.Editor,
        app: ProtectedApp,
        nowMs: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ) {
        val at = Instant.ofEpochMilli(nowMs).atZone(zone)
        val day = at.toLocalDate()
        fun bump(key: String) = editor.putInt(key, prefs.getInt(key, 0) + 1)
        bump(KEY_TOTAL)
        bump(appKey(app))
        bump(dayKey(day))
        bump(dayAppKey(day, app))
        bump(hourKey(day, at.hour))
        val previous = prefs.getString(KEY_RECENT, "").orEmpty()
        val entry = "${app.name}|$nowMs"
        val recent = (listOf(entry) + previous.split(';').filter { it.isNotEmpty() })
            .take(RECENT_MAX).joinToString(";")
        editor.putString(KEY_RECENT, recent)
        pruneIfNewDay(prefs, editor, day)
    }

    /** Removes per-day keys older than [KEEP_DAYS], at most once per [today]. */
    fun pruneIfNewDay(prefs: SharedPreferences, editor: SharedPreferences.Editor, today: LocalDate) {
        if (prefs.getString(KEY_PRUNED_DAY, null) == today.toString()) return
        val oldest = today.minusDays(KEEP_DAYS - 1)
        for (key in prefs.all.keys) {
            val date = dailyKey.matchEntire(key)?.groupValues?.get(1) ?: continue
            val parsed = runCatching { LocalDate.parse(date) }.getOrNull() ?: continue
            if (parsed.isBefore(oldest)) editor.remove(key)
        }
        editor.putString(KEY_PRUNED_DAY, today.toString())
    }

    fun total(prefs: SharedPreferences): Int = prefs.getInt(KEY_TOTAL, 0)

    fun total(prefs: SharedPreferences, app: ProtectedApp): Int = prefs.getInt(appKey(app), 0)

    fun onDay(prefs: SharedPreferences, day: LocalDate): Int = prefs.getInt(dayKey(day), 0)

    fun onDay(prefs: SharedPreferences, day: LocalDate, app: ProtectedApp): Int =
        prefs.getInt(dayAppKey(day, app), 0)

    /** Blocks per hour of day (index 0..23) over the [days] days ending with [today]. */
    fun byHour(prefs: SharedPreferences, today: LocalDate, days: Long): IntArray {
        val totals = IntArray(24)
        for (offset in 0 until days) {
            val day = today.minusDays(offset)
            for (hour in 0..23) totals[hour] += prefs.getInt(hourKey(day, hour), 0)
        }
        return totals
    }

    /** The most recent blocks, newest first. */
    fun recent(prefs: SharedPreferences): List<Recent> =
        prefs.getString(KEY_RECENT, "").orEmpty().split(';').mapNotNull { raw ->
            val app = ProtectedApp.entries.firstOrNull { it.name == raw.substringBefore('|') }
            val time = raw.substringAfter('|', "").toLongOrNull()
            if (app != null && time != null) Recent(app, time) else null
        }
}
