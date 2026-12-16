package com.resolvecommunity.awaydoomscrollin

import android.content.SharedPreferences
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Divider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
internal fun AppsScreen(prefs: SharedPreferences) {
    val version = rememberPrefsVersion(prefs)
    var confirmOff by remember { mutableStateOf<ProtectedApp?>(null) }

    ScreenColumn {
        ScreenTitle(stringResource(R.string.tab_apps))
        Muted(stringResource(R.string.apps_intro))
        ProtectedApp.entries.forEach { app ->
            AppCard(app, prefs, version, onTurnOff = { confirmOff = app })
        }
        Muted(stringResource(R.string.detection_note))
    }

    confirmOff?.let { app ->
        AlertDialog(
            onDismissRequest = { confirmOff = null },
            containerColor = Ui.surface,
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
private fun AppCard(app: ProtectedApp, prefs: SharedPreferences, version: Int, onTurnOff: () -> Unit) {
    val context = LocalContext.current
    val installed = rememberOnResume { InstalledApps.isAvailable(context, app) }
    val enabled = remember(version) { ProtectionPreferences.isEnabled(prefs, app) }
    val mode = remember(version) { ProtectionPreferences.getMode(prefs, app) }
    var showScope by remember { mutableStateOf(false) }

    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AppIcon(app)
            Spacer(Modifier.width(12.dp))
            Text(app.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f), color = if (installed) Ui.text else Ui.textMuted)
            if (installed) {
                AppSwitch(enabled, onCheckedChange = { on ->
                    if (on) ProtectionPreferences.setEnabled(prefs, app, true) else onTurnOff()
                })
            }
        }
        when {
            !installed -> Muted(stringResource(R.string.apps_not_installed))
            !enabled -> Muted(stringResource(R.string.apps_off_state, app.displayName))
            else -> {
                ModeSelector(mode, onSelect = { ProtectionPreferences.setMode(prefs, app, it) })
                Text(ProtectionCopy.modeSummary(app, mode), style = MaterialTheme.typography.bodyMedium)
                TextButton(onClick = { showScope = !showScope }, contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)) {
                    Text(stringResource(if (showScope) R.string.apps_scope_hide else R.string.apps_scope_show), color = Ui.accent)
                }
                if (showScope) ScopeDetails(ProtectionCopy.scope(app), mode)
                if (app == ProtectedApp.INSTAGRAM) {
                    Divider(color = Ui.outline)
                    val openInMessages = remember(version) { ProtectionPreferences.opensInstagramInMessages(prefs) }
                    SettingRow(stringResource(R.string.apps_open_messages), stringResource(R.string.apps_open_messages_body)) {
                        AppSwitch(openInMessages, onCheckedChange = { ProtectionPreferences.setOpensInstagramInMessages(prefs, it) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeSelector(mode: ProtectionMode, onSelect: (ProtectionMode) -> Unit) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ProtectionMode.entries.forEach { option ->
            val selected = option == mode
            Surface(
                modifier = Modifier.weight(1f).fillMaxHeight().selectable(selected, role = Role.RadioButton, onClick = { onSelect(option) }),
                shape = RoundedCornerShape(12.dp),
                color = if (selected) Ui.surfaceHigh else Ui.surface,
                border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) Ui.accent else Ui.outline)
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                    Text(modeName(option), style = MaterialTheme.typography.titleSmall,
                        color = if (selected) Ui.text else Ui.textMuted)
                    if (option == ProtectionMode.STRICT) {
                        Text(stringResource(R.string.mode_recommended), style = MaterialTheme.typography.labelSmall,
                            color = Ui.textMuted)
                    } else {
                        Text(stringResource(R.string.mode_flexible), style = MaterialTheme.typography.labelSmall,
                            color = Ui.textMuted)
                    }
                }
            }
        }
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
