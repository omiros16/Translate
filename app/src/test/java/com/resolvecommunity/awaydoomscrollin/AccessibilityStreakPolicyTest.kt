package com.resolvecommunity.awaydoomscrollin

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessibilityStreakPolicyTest {
    private val hour = 60 * 60 * 1000L
    private val day = 24 * hour

    @Test
    fun silentStopForDaysResetsTheStreakOnReconnect() {
        // The phone ended the process: no stop time was saved, only the last heartbeat.
        val now = System.currentTimeMillis()
        val prefs = FakePrefs()
        prefs.values[AccessibilityStreakPolicy.KEY_STREAK_DAYS] = 10
        prefs.values[AccessibilityStreakPolicy.KEY_LAST_ACTIVE_DAY] =
            AccessibilityStreakPolicy.localDay(now - 5 * day).toString()
        prefs.values[AccessibilityStreakPolicy.KEY_LAST_ACCESSIBILITY_HEARTBEAT_MS] = now - 5 * day

        val reset = AccessibilityStreakPolicy.onServiceConnected(prefs, now)

        assertTrue(reset)
        assertEquals(1, prefs.getInt(AccessibilityStreakPolicy.KEY_STREAK_DAYS, -1))
    }

    @Test
    fun shortGapKeepsCountingTheStreak() {
        val now = System.currentTimeMillis()
        val prefs = FakePrefs()
        val today = AccessibilityStreakPolicy.localDay(now).toString()
        prefs.values[AccessibilityStreakPolicy.KEY_STREAK_DAYS] = 4
        prefs.values[AccessibilityStreakPolicy.KEY_LAST_ACTIVE_DAY] = today
        prefs.values[AccessibilityStreakPolicy.KEY_LAST_ACCESSIBILITY_HEARTBEAT_MS] = now - 2 * hour

        val reset = AccessibilityStreakPolicy.onServiceConnected(prefs, now)

        assertEquals(false, reset)
        assertEquals(4, prefs.getInt(AccessibilityStreakPolicy.KEY_STREAK_DAYS, -1))
    }
}
