package com.resolvecommunity.awaydoomscrollin

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.ResolveInfo
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.test.core.app.ApplicationProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Renders each screen to app/build/screens/ for design review. Not a
 * regression test: it only fails if a screen cannot be drawn at all.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w400dp-h1900dp-xhdpi")
class ScreenshotTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val prefs get() = context.getSharedPreferences(ProtectionPreferences.PREFS_NAME, Context.MODE_PRIVATE)

    private fun install(pkg: String) {
        shadowOf(context.packageManager).installPackage(PackageInfo().apply {
            packageName = pkg
            applicationInfo = ApplicationInfo().apply { packageName = pkg; enabled = true }
        })
    }

    private fun protectionRunning() {
        val component = ComponentName(context, AntiScrollService::class.java)
        Settings.Secure.putString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            component.flattenToString())
        val info = AccessibilityServiceInfo()
        val resolve = ResolveInfo().apply {
            serviceInfo = ServiceInfo().apply { packageName = context.packageName; name = AntiScrollService::class.java.name }
        }
        AccessibilityServiceInfo::class.java.getDeclaredField("mResolveInfo").apply { isAccessible = true }.set(info, resolve)
        shadowOf(context.getSystemService(AccessibilityManager::class.java)).setEnabledAccessibilityServiceList(listOf(info))
        AccessibilityConsent.accept(context)
    }

    private fun seedStats() {
        val now = System.currentTimeMillis()
        val day = 24 * 60 * 60 * 1000L
        val pattern = listOf(4 to 2, 9 to 3, 2 to 1, 12 to 5, 6 to 0, 3 to 4, 5 to 2)
        pattern.forEachIndexed { i, (ig, yt) ->
            val t = now - (6 - i) * day
            val editor = prefs.edit()
            repeat(ig) { BlockStats.record(prefs, editor, ProtectedApp.INSTAGRAM, t + it * 60_000L); editor.commit() }
            repeat(yt) { BlockStats.record(prefs, editor, ProtectedApp.YOUTUBE, t + it * 90_000L); editor.commit() }
        }
        prefs.edit().putInt(AccessibilityStreakPolicy.KEY_STREAK_DAYS, 12)
            .putString(AccessibilityStreakPolicy.KEY_LAST_ACTIVE_DAY, AccessibilityStreakPolicy.localDay(now).toString())
            .putLong(AccessibilityStreakPolicy.KEY_LAST_ACCESSIBILITY_HEARTBEAT_MS, now)
            .putLong("instagram_protection_day_" + InstagramProtectionMetrics.dateString(now), 23 * 60_000L)
            .putString("protection_mode_instagram", ProtectionMode.STRICT.name)
            .commit()
    }

    private fun shoot(name: String, content: @androidx.compose.runtime.Composable () -> Unit, before: () -> Unit = {}) {
        AppText.init(context)
        rule.activity.actionBar?.hide()
        rule.setContent { AppTheme { content() } }
        before()
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        val dir = File("build/screens").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun setupEnglish() = shoot("setup_en", { SetupScreen(onDone = {}) })

    @Test @Config(qualifiers = "+el") fun setupGreek() = shoot("setup_el", { SetupScreen(onDone = {}) })

    @Test @Config(qualifiers = "+el") fun setupDoneGreek() {
        protectionRunning()
        shoot("setup_running_el", { SetupScreen(onDone = {}) })
    }

    @Test @Config(qualifiers = "+el") fun homeLockedGreek() {
        install("com.instagram.android"); install("com.google.android.youtube")
        protectionRunning(); seedStats(); ProtectionPreferences.lock(prefs)
        shoot("home_locked_el", { HomeScreen(prefs, openApps = {}) })
    }

    @Test @Config(qualifiers = "+el") fun appsLockedGreek() {
        install("com.instagram.android"); install("com.google.android.youtube")
        ProtectionPreferences.setEnabled(prefs, ProtectedApp.YOUTUBE, false)
        shoot("apps_locked_el", { AppsScreen(prefs) }) {
            rule.onNodeWithText("Κλείδωμα").performClick()
            check(!ProtectionPreferences.isLocked(prefs)) { "one tap must not lock" }
            rule.onAllNodesWithText("Κλείδωμα")[1].performClick()
            rule.waitForIdle()
            check(ProtectionPreferences.isLocked(prefs))
        }
    }

    @Test @Config(qualifiers = "+el", sdk = [34]) fun largeTextGreek() {
        install("com.instagram.android"); install("com.google.android.youtube")
        protectionRunning(); seedStats()
        shoot("home_large_text_el", {
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides
                androidx.compose.ui.unit.Density(2f, 1.6f)) { HomeScreen(prefs, openApps = {}) }
        })
    }

    @Test fun launcherIcon() = shoot("icon", {
        androidx.compose.foundation.Image(androidx.compose.ui.res.painterResource(R.drawable.ic_launcher_foreground), null,
            androidx.compose.ui.Modifier.size(216.dp))
    })

    @Test fun homeOffEmpty() = shoot("home_off_empty_en", { HomeScreen(prefs, openApps = {}) })

    @Test @Config(qualifiers = "+el") fun homeRunningGreek() {
        install("com.instagram.android"); install("com.google.android.youtube")
        protectionRunning(); seedStats()
        shoot("home_running_el", { HomeScreen(prefs, openApps = {}) })
    }

    @Test fun homeRunningEnglish() {
        install("com.instagram.android"); install("com.google.android.youtube")
        protectionRunning(); seedStats()
        shoot("home_running_en", { HomeScreen(prefs, openApps = {}) })
    }

    @Test @Config(qualifiers = "+el") fun appsGreek() {
        install("com.instagram.android"); install("com.google.android.youtube")
        seedStats()
        shoot("apps_el", { AppsScreen(prefs) })
    }

    @Test @Config(qualifiers = "+el") fun appsGreekScopeOpen() {
        install("com.instagram.android")
        shoot("apps_scope_el", { AppsScreen(prefs) }) {
            rule.onNodeWithText("Τι καλύπτεται").performClick()
        }
    }

    @Test @Config(qualifiers = "+el") fun settingsGreek() {
        protectionRunning()
        SupportDiagnostics.setEnabled(context, true)
        shoot("settings_el", { SettingsScreen() })
    }
}
