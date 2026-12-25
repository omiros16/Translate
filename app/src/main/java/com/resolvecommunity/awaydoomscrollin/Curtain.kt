package com.resolvecommunity.awaydoomscrollin

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp

private const val PLEATS = 7
private val foldShadow = Color(0xFF8F6420)
private val foldLight = Color(0xFFF2C566)

/**
 * What the app does, drawn: a curtain in front of a feed. [closed] is 1 while
 * protection covers the feeds and 0 while they are open; a change is shown by
 * the curtain moving. The words below it say the same, so it has no label.
 */
@Composable
internal fun Curtain(closed: Float) {
    val drawn by animateFloatAsState(closed, tween(900, easing = FastOutSlowInEasing), label = "curtain")
    Column(Modifier.fillMaxWidth().statusBarsPadding()) {
        Canvas(Modifier.fillMaxWidth().height(208.dp)) {
            val rail = 6.dp.toPx()
            feedBehind(rail)
            // Gathered at the sides it still takes some room; closed, the halves meet.
            val half = size.width * (0.13f + 0.37f * drawn)
            for (i in 0 until PLEATS) {
                pleat(half / PLEATS * i, half / PLEATS, rail)
                pleat(size.width - half + half / PLEATS * i, half / PLEATS, rail)
            }
            drawRect(Ui.outline, size = Size(size.width, rail))
        }
    }
}

private fun DrawScope.pleat(left: Float, width: Float, top: Float) {
    val hem = 7.dp.toPx()
    val bottom = size.height - hem
    val fabric = Path().apply {
        moveTo(left, top)
        lineTo(left + width, top)
        lineTo(left + width, bottom)
        quadraticBezierTo(left + width / 2, bottom + hem * 2, left, bottom)
        close()
    }
    drawPath(fabric, Brush.horizontalGradient(
        0f to foldShadow, 0.35f to Ui.accent, 0.55f to foldLight, 0.75f to Ui.accent, 1f to foldShadow,
        startX = left, endX = left + width
    ))
}

/** Rows of posts, only seen while the curtain is open. */
private fun DrawScope.feedBehind(top: Float) {
    val gap = 6.dp.toPx()
    val side = (size.width - gap * 4) / 3
    var y = top + gap
    while (y < size.height - 14.dp.toPx()) {
        val height = minOf(side, size.height - 14.dp.toPx() - y)
        for (column in 0 until 3) {
            drawRoundRect(Ui.raised, Offset(gap + (side + gap) * column, y), Size(side, height), CornerRadius(gap))
        }
        y += side + gap
    }
}
