package com.resolvecommunity.awaydoomscrollin

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat

/**
 * Opens Android's accessibility settings, after the in-app disclosure has
 * been accepted once (the service switches itself off without it). Returns
 * the action; the disclosure dialog is drawn by this composable when needed.
 */
@Composable
internal fun rememberOpenAccessibility(): () -> Unit {
    val context = LocalContext.current
    var showDisclosure by remember { mutableStateOf(false) }
    val open = {
        SystemSettings.openAccessibility(context)
        Toast.makeText(context, SystemSettings.accessibilityPath(context), Toast.LENGTH_LONG).show()
    }
    if (showDisclosure) {
        AlertDialog(
            onDismissRequest = { showDisclosure = false },
            containerColor = Ui.surface,
            title = { Text(stringResource(R.string.disclosure_title)) },
            text = {
                Text(stringResource(R.string.disclosure_text), color = Ui.textMuted,
                    modifier = Modifier.verticalScroll(rememberScrollState()))
            },
            confirmButton = {
                TextButton(onClick = {
                    showDisclosure = false
                    if (AccessibilityConsent.accept(context)) open()
                }) { Text(stringResource(R.string.disclosure_accept), color = Ui.accent) }
            },
            dismissButton = {
                TextButton(onClick = { showDisclosure = false }) {
                    Text(stringResource(R.string.action_not_now), color = Ui.textMuted)
                }
            }
        )
    }
    return { if (AccessibilityConsent.isAccepted(context)) open() else showDisclosure = true }
}

internal fun notificationsAllowed(context: Context): Boolean =
    Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
        PackageManager.PERMISSION_GRANTED

/** The protection state as one line: what it is, with its tone. */
@Composable
internal fun ProtectionStatusLine(state: ProtectionServiceState) {
    when (state) {
        ProtectionServiceState.RUNNING -> StatusLine(Tone.GOOD, stringResource(R.string.status_running))
        ProtectionServiceState.LISTED_NOT_RUNNING -> StatusLine(Tone.WARNING, stringResource(R.string.status_stuck))
        ProtectionServiceState.OFF -> StatusLine(Tone.BAD, stringResource(R.string.status_off))
    }
}

@Composable
internal fun SetupScreen(onDone: () -> Unit) {
    val context = LocalContext.current
    val state = rememberProtectionState()
    val openAccessibility = rememberOpenAccessibility()
    var notificationsOk by remember { mutableStateOf(notificationsAllowed(context)) }
    val battery = rememberOnResume { SystemSettings.isBatteryUnrestricted(context) }
    val askNotifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        notificationsOk = it
    }
    val showNotificationsStep = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val hasAutostart = remember { SystemSettings.hasAutostartSetting(context) }

    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)
            .padding(top = 48.dp, bottom = 24.dp).navigationBarsPadding(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.SemiBold)
        Text(stringResource(R.string.setup_intro), color = Ui.textMuted, style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(4.dp))

        SetupStep(1, stringResource(R.string.setup_access_title)) {
            Muted(stringResource(R.string.setup_access_body))
            ProtectionStatusLine(state)
            if (state != ProtectionServiceState.RUNNING) {
                PrimaryButton(stringResource(R.string.action_turn_on), onClick = openAccessibility)
                Muted(stringResource(R.string.setup_access_path, SystemSettings.accessibilityPath(context)))
                if (state == ProtectionServiceState.LISTED_NOT_RUNNING) {
                    Muted(stringResource(R.string.stuck_hint))
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Muted(stringResource(R.string.setup_restricted_hint))
                    SecondaryButton(stringResource(R.string.action_app_info), onClick = { SystemSettings.openAppInfo(context) })
                }
            }
        }

        if (showNotificationsStep) {
            SetupStep(2, stringResource(R.string.setup_notifications_title)) {
                Muted(stringResource(R.string.setup_notifications_body))
                if (notificationsOk) {
                    StatusLine(Tone.GOOD, stringResource(R.string.state_allowed))
                } else {
                    SecondaryButton(stringResource(R.string.action_allow),
                        onClick = { askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) })
                }
            }
        }

        SetupStep(if (showNotificationsStep) 3 else 2, stringResource(R.string.setup_background_title)) {
            Muted(stringResource(R.string.setup_background_body))
            if (battery) {
                StatusLine(Tone.GOOD, stringResource(R.string.battery_unrestricted))
            } else {
                SecondaryButton(stringResource(R.string.action_battery),
                    onClick = { SystemSettings.requestBatteryUnrestricted(context) })
            }
            if (hasAutostart) {
                Muted(stringResource(R.string.autostart_body))
                SecondaryButton(stringResource(R.string.action_autostart), onClick = { SystemSettings.openAutostart(context) })
            }
        }

        Spacer(Modifier.height(8.dp))
        if (state == ProtectionServiceState.RUNNING) {
            PrimaryButton(stringResource(R.string.setup_done), onClick = onDone)
        } else {
            // Turning protection on is the one primary action here; finishing without it is secondary.
            SecondaryButton(stringResource(R.string.setup_done), onClick = onDone, modifier = Modifier.fillMaxWidth())
            Text(stringResource(R.string.setup_done_later), color = Ui.textMuted, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun SetupStep(number: Int, title: String, content: @Composable () -> Unit) {
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = CircleShape, color = Ui.surfaceHigh, modifier = Modifier.size(28.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text(number.toString(), color = Ui.accent, style = MaterialTheme.typography.labelLarge)
                }
            }
            Spacer(Modifier.width(12.dp))
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.fillMaxWidth())
        }
        content()
    }
}
