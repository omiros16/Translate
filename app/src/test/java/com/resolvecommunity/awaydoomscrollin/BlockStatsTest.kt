package com.resolvecommunity.awaydoomscrollin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class BlockStatsTest {
    private val zone: ZoneId = ZoneOffset.UTC
    private fun at(day: String, hour: Int) =
        LocalDate.parse(day).atTime(hour, 15).atZone(zone).toInstant().toEpochMilli()

    private fun record(prefs: FakePrefs, app: ProtectedApp, timeMs: Long) {
        val editor = prefs.edit()
        BlockStats.record(prefs, editor, app, timeMs, zone)
        editor.apply()
    }

    @Test
    fun countsTotalsDaysAppsAndHours() {
        val prefs = FakePrefs()
        record(prefs, ProtectedApp.INSTAGRAM, at("2026-12-16", 9))
        record(prefs, ProtectedApp.INSTAGRAM, at("2026-12-16", 9))
        record(prefs, ProtectedApp.YOUTUBE, at("2026-12-16", 22))
        val day = LocalDate.parse("2026-12-16")

        assertEquals(3, BlockStats.total(prefs))
        assertEquals(2, BlockStats.total(prefs, ProtectedApp.INSTAGRAM))
        assertEquals(3, BlockStats.onDay(prefs, day))
        assertEquals(1, BlockStats.onDay(prefs, day, ProtectedApp.YOUTUBE))
        val hours = BlockStats.byHour(prefs, day, 1)
        assertEquals(2, hours[9])
        assertEquals(1, hours[22])
        assertEquals(listOf(ProtectedApp.YOUTUBE, ProtectedApp.INSTAGRAM, ProtectedApp.INSTAGRAM),
            BlockStats.recent(prefs).map { it.app })
    }

    @Test
    fun oldDailyKeysAreRemovedButTotalsStay() {
        val prefs = FakePrefs()
        prefs.values["blocks_2026-10-01"] = 5
        prefs.values["blocks_2026-10-01_instagram"] = 5
        prefs.values["blocks_2026-10-01_hour_08"] = 5
        prefs.values["instagram_protection_day_2026-10-01"] = 1000L
        prefs.values["youtube_protection_day_2026-10-01"] = 1000L
        prefs.values["blocks_2026-12-01"] = 2
        prefs.values["total_blocks"] = 7

        record(prefs, ProtectedApp.INSTAGRAM, at("2026-12-16", 10))

        assertFalse(prefs.contains("blocks_2026-10-01"))
        assertFalse(prefs.contains("blocks_2026-10-01_instagram"))
        assertFalse(prefs.contains("blocks_2026-10-01_hour_08"))
        assertFalse(prefs.contains("instagram_protection_day_2026-10-01"))
        assertFalse(prefs.contains("youtube_protection_day_2026-10-01"))
        assertTrue(prefs.contains("blocks_2026-12-01"))
        assertEquals(8, BlockStats.total(prefs))
    }

    @Test
    fun recentListKeepsTheNewestTen() {
        val prefs = FakePrefs()
        repeat(15) { record(prefs, ProtectedApp.YOUTUBE, at("2026-12-16", 10) + it) }
        val recent = BlockStats.recent(prefs)
        assertEquals(10, recent.size)
        assertEquals(at("2026-12-16", 10) + 14, recent.first().timeMs)
    }
}
