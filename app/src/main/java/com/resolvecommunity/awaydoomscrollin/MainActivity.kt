package com.resolvecommunity.awaydoomscrollin

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay

private const val KEY_SETUP_DONE = "onboarding_completed"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) window.isNavigationBarContrastEnforced = false
        super.onCreate(savedInstanceState)
        AppText.init(this)
        val prefs = getSharedPreferences(ProtectionPreferences.PREFS_NAME, Context.MODE_PRIVATE)
        setContent {
            AppTheme {
                var setupDone by remember { mutableStateOf(prefs.getBoolean(KEY_SETUP_DONE, false)) }
                if (!setupDone) {
                    SetupScreen(onDone = {
                        prefs.edit().putBoolean(KEY_SETUP_DONE, true).apply()
                        setupDone = true
                    })
                } else {
                    MainScreens(prefs)
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val running = ProtectionServiceStatus.read(this) == ProtectionServiceState.RUNNING
        // Only noted in the troubleshooting log; nothing is shown.
        ProtectionStopWatch.consumeUnexpectedStop(this, running)
        AccessibilityStreakPolicy.syncState(this, running)
    }
}

private enum class Tab(val label: Int, val icon: Int) {
    HOME(R.string.tab_home, R.drawable.ic_nav_home),
    APPS(R.string.tab_apps, R.drawable.ic_nav_apps),
    SETTINGS(R.string.tab_settings, R.drawable.ic_settings)
}

@Composable
private fun MainScreens(prefs: SharedPreferences) {
    var tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    Scaffold(
        containerColor = Ui.background,
        // Each screen keeps clear of the status bar itself, so Home's curtain can hang from it.
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            NavigationBar(containerColor = Ui.background, tonalElevation = 0.dp) {
                Tab.entries.forEach { item ->
                    NavigationBarItem(
                        selected = tab == item,
                        onClick = { tab = item },
                        icon = { Icon(painterResource(item.icon), contentDescription = null) },
                        label = { Text(stringResource(item.label)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Ui.accent,
                            indicatorColor = Ui.raised,
                            selectedTextColor = Ui.text,
                            unselectedIconColor = Ui.textMuted,
                            unselectedTextColor = Ui.textMuted
                        )
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding)) {
            when (tab) {
                Tab.HOME -> HomeScreen(prefs, openApps = { tab = Tab.APPS })
                Tab.APPS -> AppsScreen(prefs)
                Tab.SETTINGS -> SettingsScreen()
            }
        }
    }
}

/** A scrolling screen column with the app's margins. */
@Composable
internal fun ScreenColumn(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 32.dp)),
        verticalArrangement = Arrangement.spacedBy(32.dp)
    ) { content() }
}

/** Whether the system really runs protection; read again on every resume. */
@Composable
internal fun rememberProtectionState(): ProtectionServiceState {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var state by remember { mutableStateOf(ProtectionServiceStatus.read(context)) }
    var resumes by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                state = ProtectionServiceStatus.read(context)
                resumes++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    // Right after the switch is turned on, the system may not have bound the
    // service yet: look again before calling it stuck.
    LaunchedEffect(resumes, state) {
        if (state == ProtectionServiceState.LISTED_NOT_RUNNING) {
            delay(1500)
            state = ProtectionServiceStatus.read(context)
        }
    }
    return state
}

/** A value read again whenever the app returns to the front (permissions, battery). */
@Composable
internal fun <T> rememberOnResume(read: () -> T): T {
    val lifecycleOwner = LocalLifecycleOwner.current
    var value by remember { mutableStateOf(read()) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) value = read()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return value
}

/** Increments whenever the preferences change, so screens re-read stats the service writes. */
@Composable
internal fun rememberPrefsVersion(prefs: SharedPreferences): Int {
    var version by remember { mutableIntStateOf(0) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> version++ }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return version
}
