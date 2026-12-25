package com.resolvecommunity.awaydoomscrollin

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ProtectionLockTest {
    private val prefs = ApplicationProvider.getApplicationContext<Application>()
        .getSharedPreferences(ProtectionPreferences.PREFS_NAME, Context.MODE_PRIVATE)

    @Test fun offByDefaultSoTheSwitchesWork() {
        assertFalse(ProtectionPreferences.isLocked(prefs))
        assertTrue(ProtectionPreferences.setEnabled(prefs, ProtectedApp.INSTAGRAM, false))
        assertFalse(ProtectionPreferences.isEnabled(prefs, ProtectedApp.INSTAGRAM))
    }

    @Test fun lockingTurnsBothOnAndNothingTurnsThemOff() {
        ProtectionPreferences.setEnabled(prefs, ProtectedApp.YOUTUBE, false)
        prefs.edit().putInt("streak_days", 5).commit()
        ProtectionPreferences.lock(prefs)
        ProtectedApp.entries.forEach { app ->
            assertFalse(ProtectionPreferences.setEnabled(prefs, app, false, resetStreak = true))
            assertTrue(ProtectionPreferences.isEnabled(prefs, app))
        }
        assertEquals(5, prefs.getInt("streak_days", 0))
    }

    @Test fun modesCanStillChange() {
        ProtectionPreferences.lock(prefs)
        ProtectionPreferences.setMode(prefs, ProtectedApp.INSTAGRAM, ProtectionMode.STRICT)
        assertEquals(ProtectionMode.STRICT, ProtectionPreferences.getMode(prefs, ProtectedApp.INSTAGRAM))
    }
}
