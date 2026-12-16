package com.resolvecommunity.awaydoomscrollin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Tokens from DESIGN.md. */
internal object Ui {
    val background = Color(0xFF070A12)
    val surface = Color(0xFF121826)
    val surfaceHigh = Color(0xFF1A2233)
    val outline = Color(0xFF263043)
    val text = Color(0xFFE8EDF5)
    val textMuted = Color(0xFF9AA6B8)
    val accent = Color(0xFF5EE7F2)
    val onAccent = Color(0xFF04222A)
    val good = Color(0xFF4ADE80)
    val warning = Color(0xFFF5B83D)
    val bad = Color(0xFFF87171)
    val chart = Color(0xFF2AA9B8)
    val cardShape = RoundedCornerShape(16.dp)
}

@Composable
internal fun AppTheme(content: @Composable () -> Unit) {
    val base = Typography()
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Ui.background,
            surface = Ui.surface,
            surfaceVariant = Ui.surfaceHigh,
            primary = Ui.accent,
            onPrimary = Ui.onAccent,
            secondary = Ui.accent,
            onSecondary = Ui.onAccent,
            error = Ui.bad,
            outline = Ui.outline,
            onBackground = Ui.text,
            onSurface = Ui.text,
            onSurfaceVariant = Ui.textMuted
        ),
        // Material's fixed line heights leave wide gaps when a smaller size is set.
        typography = base.copy(
            bodyLarge = base.bodyLarge.copy(lineHeight = 1.4.em),
            bodyMedium = base.bodyMedium.copy(lineHeight = 1.4.em),
            bodySmall = base.bodySmall.copy(lineHeight = 1.4.em),
            titleMedium = base.titleMedium.copy(lineHeight = 1.3.em),
            titleLarge = base.titleLarge.copy(lineHeight = 1.3.em)
        ),
    ) {
        // Sets the text color for everything below; without it text is black on the dark background.
        Surface(Modifier.fillMaxSize(), color = Ui.background, contentColor = Ui.text, content = content)
    }
}

@Composable
internal fun Card(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = Ui.cardShape,
        color = Ui.surface,
        border = BorderStroke(1.dp, Ui.outline)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun ScreenTitle(text: String) {
    Text(text, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
}

@Composable
internal fun SectionLabel(text: String) {
    Text(text, color = Ui.textMuted, style = MaterialTheme.typography.titleSmall,
        modifier = Modifier.padding(top = 12.dp))
}

@Composable
internal fun Muted(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Ui.textMuted, style = MaterialTheme.typography.bodyMedium, modifier = modifier)
}

/** A state word with its icon and color; never color alone. */
internal enum class Tone(val color: Color, val icon: Int) {
    GOOD(Ui.good, R.drawable.ic_check),
    WARNING(Ui.warning, R.drawable.ic_warning_triangle),
    BAD(Ui.bad, R.drawable.ic_close),
    NEUTRAL(Ui.textMuted, R.drawable.ic_info)
}

@Composable
internal fun StatusLine(tone: Tone, text: String, modifier: Modifier = Modifier) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Icon(painterResource(tone.icon), contentDescription = null, tint = tone.color, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, color = tone.color, style = MaterialTheme.typography.titleSmall)
    }
}

@Composable
internal fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    Button(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth(),
        colors = ButtonDefaults.buttonColors(containerColor = Ui.accent, contentColor = Ui.onAccent)) {
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = modifier,
        border = BorderStroke(1.dp, if (enabled) Ui.accent.copy(alpha = 0.6f) else Ui.outline),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = Ui.accent)) {
        Text(text)
    }
}

@Composable
internal fun AppSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, enabled: Boolean = true) {
    Switch(
        checked = checked, onCheckedChange = onCheckedChange, enabled = enabled,
        colors = SwitchDefaults.colors(
            checkedThumbColor = Ui.onAccent,
            checkedTrackColor = Ui.accent,
            checkedBorderColor = Ui.accent,
            uncheckedThumbColor = Ui.textMuted,
            uncheckedTrackColor = Ui.surfaceHigh,
            uncheckedBorderColor = Ui.textMuted
        )
    )
}

/** A row with a title, an explanation and a control on the right. */
@Composable
internal fun SettingRow(
    title: String,
    body: String?,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (body != null) Muted(body)
        }
        Spacer(Modifier.width(12.dp))
        trailing()
    }
}

@Composable
internal fun AppIcon(app: ProtectedApp, modifier: Modifier = Modifier) {
    Icon(
        painterResource(if (app == ProtectedApp.INSTAGRAM) R.drawable.ic_instagram else R.drawable.ic_youtube),
        contentDescription = null, tint = Ui.text, modifier = modifier.size(24.dp)
    )
}

/** A quantity string; the count is passed as its argument unless others are given. */
@Composable
internal fun plural(id: Int, count: Int, vararg args: Any): String =
    androidx.compose.ui.platform.LocalContext.current.resources.getQuantityString(
        id, count, *(if (args.isEmpty()) arrayOf<Any>(count) else args)
    )
