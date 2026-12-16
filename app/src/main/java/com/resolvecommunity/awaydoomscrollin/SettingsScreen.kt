package com.resolvecommunity.awaydoomscrollin

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PersistableBundle
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Divider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun SettingsScreen() {
    val context = LocalContext.current
    val state = rememberProtectionState()
    val openAccessibility = rememberOpenAccessibility()
    val notifications = rememberOnResume { notificationsAllowed(context) }
    val battery = rememberOnResume { SystemSettings.isBatteryUnrestricted(context) }
    val hasAutostart = remember { SystemSettings.hasAutostartSetting(context) }
    var showDisclosure by remember { mutableStateOf(false) }

    ScreenColumn {
        ScreenTitle(stringResource(R.string.tab_settings))

        SectionLabel(stringResource(R.string.settings_protection))
        Card {
            ProtectionStatusLine(state)
            if (state != ProtectionServiceState.RUNNING) {
                Muted(stringResource(R.string.setup_access_path, SystemSettings.accessibilityPath(context)))
            }
            SecondaryButton(stringResource(R.string.action_open_accessibility), onClick = openAccessibility)
            TextButton(onClick = { showDisclosure = !showDisclosure }, contentPadding = PaddingValues(0.dp)) {
                Text(stringResource(if (showDisclosure) R.string.settings_reads_hide else R.string.settings_reads_show),
                    color = Ui.accent)
            }
            if (showDisclosure) Muted(stringResource(R.string.disclosure_text))
        }

        SectionLabel(stringResource(R.string.settings_keep_running))
        Card {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                SettingRow(
                    stringResource(R.string.setup_notifications_title),
                    stringResource(if (notifications) R.string.state_allowed else R.string.settings_notifications_off)
                ) {
                    if (!notifications) SecondaryButton(stringResource(R.string.action_allow), onClick = {
                        runCatching {
                            context.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName))
                        }.onFailure { SystemSettings.openAppInfo(context) }
                    })
                }
                Divider(color = Ui.outline)
            }
            SettingRow(
                stringResource(R.string.settings_battery),
                stringResource(if (battery) R.string.battery_unrestricted else R.string.settings_battery_limited)
            ) {
                if (!battery) SecondaryButton(stringResource(R.string.action_change),
                    onClick = { SystemSettings.requestBatteryUnrestricted(context) })
            }
            if (hasAutostart) {
                Divider(color = Ui.outline)
                SettingRow(stringResource(R.string.settings_autostart), stringResource(R.string.autostart_body)) {
                    SecondaryButton(stringResource(R.string.action_open), onClick = { SystemSettings.openAutostart(context) })
                }
            }
        }

        SectionLabel(stringResource(R.string.settings_log))
        TroubleshootingLogCard()

        SectionLabel(stringResource(R.string.settings_about))
        Card {
            val versionName = remember {
                runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull().orEmpty()
            }
            Text(stringResource(R.string.settings_version, versionName))
            Muted(stringResource(R.string.settings_offline))
            Muted(stringResource(R.string.settings_license))
        }
    }
}

@Composable
private fun TroubleshootingLogCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var on by remember { mutableStateOf(SupportDiagnostics.isEnabled(context)) }
    var count by remember { mutableIntStateOf(-1) }
    var copying by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }

    LaunchedEffect(on, refresh) {
        count = if (on) withContext(Dispatchers.IO) { SupportDiagnostics.entryCount(context) } else 0
    }

    Card {
        SettingRow(stringResource(R.string.log_title), stringResource(R.string.log_body)) {
            AppSwitch(on, onCheckedChange = {
                SupportDiagnostics.setEnabled(context, it)
                on = it
                copied = false
            })
        }
        if (on) {
            Muted(when (count) {
                -1 -> ""
                0 -> stringResource(R.string.log_empty)
                else -> plural(R.plurals.log_entries, count)
            })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(stringResource(if (copying) R.string.log_copying else R.string.log_copy), enabled = !copying,
                    onClick = {
                        copying = true
                        scope.launch {
                            val report = withContext(Dispatchers.IO) { SupportDiagnostics.buildReport(context) }
                            copyToClipboard(context, report)
                            copying = false
                            copied = true
                        }
                    })
                SecondaryButton(stringResource(R.string.log_delete), enabled = count > 0, onClick = { confirmDelete = true })
            }
            if (copied) StatusLine(Tone.GOOD, stringResource(R.string.log_copied))
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Ui.surface,
            title = { Text(stringResource(R.string.log_delete_title)) },
            text = { Text(stringResource(R.string.log_delete_body), color = Ui.textMuted) },
            confirmButton = {
                TextButton(onClick = {
                    SupportDiagnostics.clear(context)
                    confirmDelete = false
                    copied = false
                    refresh++
                }) { Text(stringResource(R.string.log_delete), color = Ui.bad) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.action_cancel), color = Ui.accent) }
            }
        )
    }
}

/** Marked sensitive, so Android 13+ does not preview it in the clipboard popup. */
private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    val clip = ClipData.newPlainText(context.getString(R.string.log_title), text)
    clip.description.extras = PersistableBundle().apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        } else {
            putBoolean("android.content.extra.IS_SENSITIVE", true)
        }
    }
    clipboard.setPrimaryClip(clip)
}
