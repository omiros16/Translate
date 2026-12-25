package com.resolvecommunity.awaydoomscrollin

import android.content.SharedPreferences
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

@Composable
internal fun AppsScreen(prefs: SharedPreferences) {
    val version = rememberPrefsVersion(prefs)
    var confirmOff by remember { mutableStateOf<ProtectedApp?>(null) }

    ScreenColumn {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ScreenTitle(stringResource(R.string.tab_apps))
            Muted(stringResource(R.string.apps_intro))
        }
        ProtectedApp.entries.forEach { app ->
            AppSection(app, prefs, version, onTurnOff = { confirmOff = app })
        }
        LockPanel(prefs, version)
        Muted(stringResource(R.string.detection_note))
    }

    confirmOff?.let { app ->
        AlertDialog(
            onDismissRequest = { confirmOff = null },
            containerColor = Ui.raised,
            title = { Text(stringResource(R.string.apps_off_title, app.displayName)) },
            text = { Text(stringResource(R.string.apps_off_body), color = Ui.textMuted) },
            confirmButton = {
                TextButton(onClick = {
                    ProtectionPreferences.setEnabled(prefs, app, enabled = false, resetStreak = true)
                    confirmOff = null
                }) { Text(stringResource(R.string.action_turn_off), color = Ui.bad) }
            },
            dismissButton = {
                TextButton(onClick = { confirmOff = null }) { Text(stringResource(R.string.action_cancel), color = Ui.accent) }
            }
        )
    }
}

@Composable
private fun AppSection(app: ProtectedApp, prefs: SharedPreferences, version: Int, onTurnOff: () -> Unit) {
    val context = LocalContext.current
    val installed = rememberOnResume { InstalledApps.isAvailable(context, app) }
    val enabled = remember(version) { ProtectionPreferences.isEnabled(prefs, app) }
    val mode = remember(version) { ProtectionPreferences.getMode(prefs, app) }
    val locked = remember(version) { ProtectionPreferences.isLocked(prefs) }
    var showScope by remember { mutableStateOf(false) }

    Section {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app)
            Spacer(Modifier.width(12.dp))
            Text(app.displayName, style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f), color = if (installed) Ui.text else Ui.textMuted)
            if (installed && locked) {
                Icon(painterResource(R.drawable.ic_lock), stringResource(R.string.lock_on_title), tint = Ui.accent)
            } else if (installed) {
                AppSwitch(enabled, onCheckedChange = { on ->
                    if (on) ProtectionPreferences.setEnabled(prefs, app, true) else onTurnOff()
                })
            }
        }
        when {
            !installed -> Muted(stringResource(R.string.apps_not_installed))
            !enabled -> Muted(stringResource(R.string.apps_off_state, app.displayName))
            else -> {
                ModeSelector(app, mode, onSelect = { ProtectionPreferences.setMode(prefs, app, it) })
                TextButton(onClick = { showScope = !showScope }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                    Text(stringResource(if (showScope) R.string.apps_scope_hide else R.string.apps_scope_show), color = Ui.accent)
                }
                if (showScope) ScopeDetails(ProtectionCopy.scope(app), mode)
                if (app == ProtectedApp.INSTAGRAM) {
                    val openInMessages = remember(version) { ProtectionPreferences.opensInstagramInMessages(prefs) }
                    SettingRow(stringResource(R.string.apps_open_messages), stringResource(R.string.apps_open_messages_body)) {
                        AppSwitch(openInMessages, onCheckedChange = { ProtectionPreferences.setOpensInstagramInMessages(prefs, it) })
                    }
                }
            }
        }
    }
}

/** Each choice says what it does, so both can be compared before tapping. */
@Composable
private fun ModeSelector(app: ProtectedApp, mode: ProtectionMode, onSelect: (ProtectionMode) -> Unit) {
    Column(Modifier.selectableGroup()) {
        ProtectionMode.entries.forEach { option ->
            val selected = option == mode
            Row(
                Modifier.fillMaxWidth().clip(Ui.buttonShape)
                    .selectable(selected, role = Role.RadioButton, onClick = { onSelect(option) })
                    .padding(vertical = 10.dp)
            ) {
                RadioButton(selected, onClick = null, modifier = Modifier.size(24.dp),
                    colors = RadioButtonDefaults.colors(selectedColor = Ui.accent, unselectedColor = Ui.textMuted))
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(modeName(option), style = MaterialTheme.typography.titleMedium)
                    Muted(ProtectionCopy.modeSummary(app, option))
                }
            }
        }
    }
}

/** One-way: after it, only uninstalling the app ends protection. */
@Composable
private fun LockPanel(prefs: SharedPreferences, version: Int) {
    val locked = remember(version) { ProtectionPreferences.isLocked(prefs) }
    var confirm by remember { mutableStateOf(false) }
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(painterResource(R.drawable.ic_lock), contentDescription = null, tint = Ui.accent)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(if (locked) R.string.lock_on_title else R.string.lock_title),
                style = MaterialTheme.typography.titleLarge)
        }
        Muted(stringResource(if (locked) R.string.lock_on_body else R.string.lock_body))
        if (!locked) SecondaryButton(stringResource(R.string.lock_action), onClick = { confirm = true })
    }
    if (confirm) {
        AlertDialog(
            onDismissRequest = { confirm = false },
            containerColor = Ui.raised,
            title = { Text(stringResource(R.string.lock_confirm_title)) },
            text = { Text(stringResource(R.string.lock_confirm_body), color = Ui.textMuted) },
            confirmButton = {
                TextButton(onClick = {
                    ProtectionPreferences.lock(prefs)
                    confirm = false
                }) { Text(stringResource(R.string.lock_confirm_action), color = Ui.bad) }
            },
            dismissButton = {
                TextButton(onClick = { confirm = false }) { Text(stringResource(R.string.action_cancel), color = Ui.accent) }
            }
        )
    }
}

@Composable
private fun ScopeDetails(scope: ProtectionCopy.ModeScope, mode: ProtectionMode) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ScopePart(stringResource(R.string.scope_both), scope.both, highlighted = true)
        ScopePart(modeName(ProtectionMode.BALANCED), scope.balanced, highlighted = mode == ProtectionMode.BALANCED)
        ScopePart(modeName(ProtectionMode.STRICT), scope.strict, highlighted = mode == ProtectionMode.STRICT)
    }
}

@Composable
private fun ScopePart(title: String, body: String, highlighted: Boolean) {
    Column {
        Text(title, style = MaterialTheme.typography.labelLarge, color = if (highlighted) Ui.accent else Ui.textMuted)
        Text(body, style = MaterialTheme.typography.bodyMedium, color = if (highlighted) Ui.text else Ui.textMuted)
    }
}
