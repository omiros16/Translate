package com.resolvecommunity.awaydoomscrollin

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import java.util.Locale

/** Android settings pages the app sends the user to, and what the phone allows. */
internal object SystemSettings {
    private val manufacturer get() = Build.MANUFACTURER.lowercase(Locale.US)

    /** The path to the app's accessibility switch on this phone's Settings. */
    fun accessibilityPath(context: Context): String = context.getString(
        with(manufacturer) {
            when {
                contains("honor") || contains("huawei") -> R.string.path_huawei
                contains("xiaomi") || contains("redmi") || contains("poco") ||
                    contains("oppo") || contains("realme") || contains("oneplus") -> R.string.path_xiaomi
                contains("samsung") -> R.string.path_samsung
                contains("vivo") || contains("iqoo") -> R.string.path_vivo
                else -> R.string.path_default
            }
        }
    )

    fun openAccessibility(context: Context) {
        runCatching {
            context.startActivity(AccessibilitySettingsLink.intent(context, newTask = context !is android.app.Activity))
        }.onFailure {
            runCatching { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
        }
    }

    fun isBatteryUnrestricted(context: Context): Boolean =
        context.getSystemService(PowerManager::class.java)
            ?.isIgnoringBatteryOptimizations(context.packageName) == true

    /** Android's "Allow / Deny" dialog for running without battery optimization; app info if a vendor hides it. */
    @SuppressLint("BatteryLife")
    fun requestBatteryUnrestricted(context: Context) {
        val request = Intent(
            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
            Uri.fromParts("package", context.packageName, null)
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { context.startActivity(request) }.onFailure { openAppInfo(context) }
    }

    /** The app's info page: Battery on every vendor, Autostart on Xiaomi and POCO, notification settings. */
    fun openAppInfo(context: Context) {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /**
     * Xiaomi, Redmi and POCO (MIUI / HyperOS) stop apps in the background the
     * way a force stop does, and Android then switches the accessibility
     * service off until the user turns it on again.
     */
    fun isXiaomiFamily(): Boolean =
        manufacturer.let { it.contains("xiaomi") || it.contains("redmi") || it.contains("poco") }

    private val autostartComponent = ComponentName(
        "com.miui.securitycenter",
        "com.miui.permcenter.autostart.AutoStartManagementActivity"
    )

    /**
     * Asks the package manager whether Xiaomi's Autostart page exists (needs
     * the com.miui.securitycenter <queries> entry on Android 11+).
     */
    private fun autostartPageAvailable(context: Context): Boolean = runCatching {
        context.packageManager.resolveActivity(Intent().setComponent(autostartComponent), 0) != null
    }.getOrDefault(false)

    /** Whether this phone has Xiaomi's Autostart switch at all. */
    fun hasAutostartSetting(context: Context): Boolean = isXiaomiFamily() || autostartPageAvailable(context)

    /** Xiaomi's Autostart list when it exists, the app's info page otherwise (for notifications). */
    fun autostartIntent(context: Context): Intent =
        if (autostartPageAvailable(context)) {
            Intent().setComponent(autostartComponent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    fun openAutostart(context: Context) {
        runCatching { context.startActivity(autostartIntent(context)) }.onFailure { openAppInfo(context) }
    }
}
