package com.resolvecommunity.awaydoomscrollin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/** Tokens from DESIGN.md. */
internal object Ui {
    val background = Color(0xFF0F2A26)
    val raised = Color(0xFF1B3D36)
    val outline = Color(0xFF3B6056)
    val text = Color(0xFFF1EFE4)
    val textMuted = Color(0xFFABC0B6)
    /** The curtain's fabric; also buttons, links and what is selected. */
    val accent = Color(0xFFE3A93C)
    val accentDim = Color(0xFFA07A34)
    val onAccent = Color(0xFF14211B)
    val good = Color(0xFF8FD9AC)
    val warning = Color(0xFFFFBE98)
    val bad = Color(0xFFFF8D75)
    val buttonShape = RoundedCornerShape(12.dp)
    val display = FontFamily(Font(R.font.commissioner_display, FontWeight.Bold))
    val body = FontFamily(
        Font(R.font.commissioner_regular, FontWeight.Normal),
        Font(R.font.commissioner_semibold, FontWeight.SemiBold)
    )
}

@Composable
internal fun AppTheme(content: @Composable () -> Unit) {
    fun style(size: Int, line: Float, weight: FontWeight = FontWeight.Normal, family: FontFamily = Ui.body) =
        TextStyle(fontFamily = family, fontWeight = weight, fontSize = size.sp, lineHeight = line.em)
    MaterialTheme(
        colorScheme = darkColorScheme(
            background = Ui.background,
            surface = Ui.background,
            surfaceVariant = Ui.raised,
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
        typography = Typography(
            headlineMedium = style(31, 1.15f, FontWeight.Bold, Ui.display),
            headlineSmall = style(24, 1.25f, FontWeight.Bold, Ui.display),
            titleLarge = style(20, 1.3f, FontWeight.Bold, Ui.display),
            titleMedium = style(17, 1.35f, FontWeight.SemiBold),
            titleSmall = style(15, 1.35f, FontWeight.SemiBold),
            bodyLarge = style(17, 1.45f),
            bodyMedium = style(15, 1.45f),
            bodySmall = style(13, 1.4f),
            labelLarge = style(15, 1.3f, FontWeight.SemiBold),
            labelMedium = style(13, 1.3f, FontWeight.SemiBold),
            labelSmall = style(12, 1.3f)
        )
    ) {
        // Sets the text color for everything below; without it text is black on the dark background.
        Surface(Modifier.fillMaxSize(), color = Ui.background, contentColor = Ui.text, content = content)
    }
}

/** A titled part of a screen. Space sets parts apart, not boxes. */
@Composable
internal fun Section(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (title != null) Text(title, style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() })
        content()
    }
}

/** For the one thing on a screen that asks for a decision. */
@Composable
internal fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = Ui.raised, contentColor = Ui.text) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun ScreenTitle(text: String) {
    Text(text, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.semantics { heading() })
}

@Composable
internal fun Muted(text: String, modifier: Modifier = Modifier) {
    Text(text, color = Ui.textMuted, style = MaterialTheme.typography.bodyMedium, modifier = modifier)
}

/** A state word with its icon and color; never color alone. */
internal enum class Tone(val color: Color, val icon: Int) {
    GOOD(Ui.good, R.drawable.ic_check),
    WARNING(Ui.warning, R.drawable.ic_warning_triangle),
    BAD(Ui.bad, R.drawable.ic_close)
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
    Button(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth().heightIn(min = 52.dp), shape = Ui.buttonShape,
        colors = ButtonDefaults.buttonColors(containerColor = Ui.accent, contentColor = Ui.onAccent)) {
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
internal fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = modifier.heightIn(min = 48.dp), shape = Ui.buttonShape,
        border = BorderStroke(1.dp, if (enabled) Ui.accentDim else Ui.outline),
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
            uncheckedTrackColor = Ui.raised,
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
