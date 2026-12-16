package com.resolvecommunity.awaydoomscrollin

import android.content.Context
import android.content.pm.PackageManager

/**
 * Which protected apps the settings screens should offer. An app that is not
 * installed, or a preinstalled one the user disabled (YouTube on de-Googled
 * phones), is shown dimmed without a switch. Its stored preference is kept,
 * so reinstalling the app brings protection back as the user left it.
 * Visibility comes from the manifest's <queries> entries.
 */
internal object InstalledApps {
    fun isAvailable(context: Context, app: ProtectedApp): Boolean =
        installedPackage(context, app) != null

    fun installedPackage(context: Context, app: ProtectedApp): String? =
        app.packageName.takeIf {
            try {
                context.packageManager.getApplicationInfo(it, 0).enabled
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
        }

    fun available(context: Context): Set<ProtectedApp> =
        ProtectedApp.entries.filterTo(mutableSetOf()) { isAvailable(context, it) }
}
