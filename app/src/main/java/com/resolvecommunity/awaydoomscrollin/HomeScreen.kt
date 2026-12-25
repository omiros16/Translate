package com.resolvecommunity.awaydoomscrollin

import android.content.SharedPreferences
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle as UiTextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.util.Locale

@Composable
internal fun HomeScreen(prefs: SharedPreferences, openApps: () -> Unit) {
    val context = LocalContext.current
    val state = rememberProtectionState()
    val version = rememberPrefsVersion(prefs)
    val battery = rememberOnResume { SystemSettings.isBatteryUnrestricted(context) }
    val openAccessibility = rememberOpenAccessibility()
    val today = remember(version) { LocalDate.now() }
    val protectedApps = remember(version) {
        ProtectedApp.entries.filter { ProtectionPreferences.isEnabled(prefs, it) && InstalledApps.isAvailable(context, it) }
    }

    val running = state == ProtectionServiceState.RUNNING && protectedApps.isNotEmpty()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        Curtain(when {
            running -> 1f
            state == ProtectionServiceState.LISTED_NOT_RUNNING -> 0.5f
            else -> 0f
        })
        Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(32.dp)) {
            Status(state, protectedApps, remember(version) { ProtectionPreferences.isLocked(prefs) },
                openAccessibility, openApps)
            if (running && !battery) Panel {
                StatusLine(Tone.WARNING, stringResource(R.string.home_battery_title))
                Muted(stringResource(R.string.home_battery_body))
                SecondaryButton(stringResource(R.string.action_battery),
                    onClick = { SystemSettings.requestBatteryUnrestricted(context) })
            }
            if (remember(version) { BlockStats.total(prefs) } == 0) {
                Section(stringResource(R.string.home_empty_title)) { Muted(stringResource(R.string.home_empty_body)) }
            } else {
                Today(prefs, protectedApps, today, version)
                Week(prefs, today, version)
                Recent(prefs, version)
            }
        }
    }
}

/** Is protection running, and if not, what to tap. */
@Composable
private fun Status(
    state: ProtectionServiceState,
    protectedApps: List<ProtectedApp>,
    locked: Boolean,
    openAccessibility: () -> Unit,
    openApps: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            state == ProtectionServiceState.OFF -> {
                ScreenTitle(stringResource(R.string.status_off))
                Muted(stringResource(R.string.home_off_body))
                PrimaryButton(stringResource(R.string.action_turn_on), onClick = openAccessibility)
            }
            state == ProtectionServiceState.LISTED_NOT_RUNNING -> {
                ScreenTitle(stringResource(R.string.status_stuck))
                Muted(stringResource(R.string.stuck_hint))
                PrimaryButton(stringResource(R.string.action_open_accessibility), onClick = openAccessibility)
            }
            protectedApps.isEmpty() -> {
                ScreenTitle(stringResource(R.string.home_no_apps))
                Muted(stringResource(R.string.home_no_apps_body))
                PrimaryButton(stringResource(R.string.action_choose_apps), onClick = openApps)
            }
            else -> {
                ScreenTitle(stringResource(R.string.status_running))
                if (locked) Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(painterResource(R.drawable.ic_lock), contentDescription = null, tint = Ui.accent,
                        modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Muted(stringResource(R.string.home_locked))
                }
            }
        }
    }
}

@Composable
internal fun modeName(mode: ProtectionMode): String = stringResource(
    if (mode == ProtectionMode.STRICT) R.string.mode_strict else R.string.mode_balanced
)

@Composable
private fun Today(prefs: SharedPreferences, apps: List<ProtectedApp>, today: LocalDate, version: Int) {
    val streak = remember(version) { prefs.getInt(AccessibilityStreakPolicy.KEY_STREAK_DAYS, 0) }
    val curtainMs = remember(version) {
        InstagramProtectionMetrics.todayMs(prefs) + YouTubeProtectionMetrics.todayMs(prefs)
    }
    Section(stringResource(R.string.home_blocks_today)) {
        apps.forEach { app ->
            val blocks = remember(version, today) { BlockStats.onDay(prefs, today, app) }
            Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                AppIcon(app)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(app.displayName, style = MaterialTheme.typography.titleMedium)
                    Muted(modeName(ProtectionPreferences.getMode(prefs, app)))
                }
                val spoken = plural(R.plurals.blocks, blocks)
                Text(blocks.toString(), style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.semantics { contentDescription = spoken })
            }
        }
        Fact(stringResource(R.string.home_curtain_time), formatMeasuredDuration(curtainMs),
            stringResource(R.string.home_curtain_time_body))
        Fact(stringResource(R.string.home_streak), plural(R.plurals.days, streak),
            stringResource(R.string.home_streak_body))
    }
}

@Composable
private fun Fact(title: String, value: String, body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row {
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.titleMedium)
        }
        Muted(body)
    }
}

@Composable
private fun Week(prefs: SharedPreferences, today: LocalDate, version: Int) {
    val days = remember(today) { (6 downTo 0).map { today.minusDays(it.toLong()) } }
    val counts = remember(version, today) { days.map { BlockStats.onDay(prefs, it) } }
    val busiest = remember(version, today) {
        val hours = BlockStats.byHour(prefs, today, 7)
        hours.indices.maxByOrNull { hours[it] * 24 - it }?.takeIf { hours[it] > 0 }
    }
    var selected by remember { mutableIntStateOf(6) }
    val locale = Locale.getDefault()
    Section(stringResource(R.string.home_week)) {
        val day = days[selected]
        val dayName = if (day == today) stringResource(R.string.today)
            else day.dayOfWeek.getDisplayName(TextStyle.FULL, locale).replaceFirstChar { it.titlecase(locale) }
        Text("$dayName: ${plural(R.plurals.blocks, counts[selected], counts[selected])}",
            style = MaterialTheme.typography.titleSmall)
        WeekBars(counts, selected, onSelect = { selected = it },
            labels = days.map { d -> d.dayOfWeek.getDisplayName(TextStyle.SHORT, locale) },
            descriptions = days.mapIndexed { i, d ->
                "${d.dayOfWeek.getDisplayName(TextStyle.FULL, locale)}: ${counts[i]}"
            })
        if (busiest != null) {
            val range = "%02d:00–%02d:00".format(busiest, (busiest + 1) % 24)
            Muted(stringResource(R.string.home_busiest_hour, range))
        }
    }
}

/** Seven columns from one baseline; tap a column to read its value above the chart. */
@Composable
private fun WeekBars(
    counts: List<Int>,
    selected: Int,
    onSelect: (Int) -> Unit,
    labels: List<String>,
    descriptions: List<String>
) {
    val max = (counts.maxOrNull() ?: 0).coerceAtLeast(1)
    val measurer = rememberTextMeasurer()
    val valueStyle = UiTextStyle(fontFamily = Ui.body, color = Ui.text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    Row(Modifier.fillMaxWidth().height(132.dp)) {
        counts.forEachIndexed { index, count ->
            Column(
                Modifier.weight(1f).clickable { onSelect(index) }
                    .semantics { contentDescription = descriptions[index] },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Canvas(Modifier.fillMaxWidth().weight(1f)) {
                    // Room above the tallest bar for its value label.
                    val labelSpace = 18.dp.toPx()
                    val plot = size.height - labelSpace
                    val barWidth = minOf(20.dp.toPx(), size.width * 0.6f)
                    val left = (size.width - barWidth) / 2f
                    // Baseline across the whole slot, then the bar with a rounded top only.
                    drawLine(Ui.outline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                    var barTop = size.height
                    if (count > 0) {
                        val h = (plot * count / max).coerceAtLeast(3.dp.toPx())
                        val r = minOf(4.dp.toPx(), h / 2f)
                        val top = size.height - h
                        val path = Path().apply {
                            addRoundRect(androidx.compose.ui.geometry.RoundRect(
                                left = left, top = top, right = left + barWidth, bottom = size.height,
                                topLeftCornerRadius = CornerRadius(r, r), topRightCornerRadius = CornerRadius(r, r),
                                bottomLeftCornerRadius = CornerRadius.Zero, bottomRightCornerRadius = CornerRadius.Zero
                            ))
                        }
                        drawPath(path, if (index == selected) Ui.accent else Ui.accentDim)
                        barTop = top
                    }
                    if (index == selected) {
                        // The selected value sits on the bar's cap.
                        val label = measurer.measure(count.toString(), valueStyle)
                        drawText(label, topLeft = Offset((size.width - label.size.width) / 2f,
                            barTop - label.size.height - 2.dp.toPx()))
                    }
                }
                Text(labels[index], fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp),
                    color = if (index == selected) Ui.text else Ui.textMuted,
                    fontWeight = if (index == selected) FontWeight.SemiBold else FontWeight.Normal)
            }
        }
    }
}

@Composable
private fun Recent(prefs: SharedPreferences, version: Int) {
    val recent = remember(version) { BlockStats.recent(prefs).take(5) }
    if (recent.isEmpty()) return
    val zone = ZoneId.systemDefault()
    val today = LocalDate.now()
    val time = remember { DateTimeFormatter.ofPattern("HH:mm") }
    val date = remember { DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM) }
    val todayLabel = stringResource(R.string.today)
    val yesterdayLabel = stringResource(R.string.yesterday)
    Section(stringResource(R.string.home_recent)) {
        recent.forEach { item ->
            val at = java.time.Instant.ofEpochMilli(item.timeMs).atZone(zone)
            val day = when (at.toLocalDate()) {
                today -> todayLabel
                today.minusDays(1) -> yesterdayLabel
                else -> at.format(date)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(item.app)
                Spacer(Modifier.width(12.dp))
                Text(item.app.displayName, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                Muted("$day ${at.format(time)}")
            }
        }
    }
}
