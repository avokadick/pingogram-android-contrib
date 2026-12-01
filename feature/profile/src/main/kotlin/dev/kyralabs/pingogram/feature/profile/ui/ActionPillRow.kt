package dev.kyralabs.pingogram.feature.profile.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import dev.kyralabs.pingogram.core.ui.theme.spacing
import kotlin.math.roundToInt
import kotlin.math.sign

/**
 * The action pills sharing a row in equal parts, or stacked one under the other (board 24): from 150% font, and
 * wherever a pill's label would not fit its part on one line (German, a fourth pill at 360 dp), so no label is ever cut
 * off or broken; it is stacked rather than shortened (owner decision 2026-12-01). Whether a label fits is each pill's
 * one-line width (its maximum intrinsic width), so nothing is measured twice and nothing changes after the first frame.
 */
@Composable
internal fun ActionPillRow(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val fontStacked = LocalDensity.current.fontScale >= STACKED_PILLS_FONT_SCALE
    val gap = MaterialTheme.spacing.small
    Layout(content, modifier.fillMaxWidth()) { pills, constraints ->
        val gapPx = gap.roundToPx()
        val width = constraints.maxWidth
        val part = if (pills.isEmpty()) width else (width - gapPx * (pills.size - 1)) / pills.size
        val stacked = fontStacked || pills.any { it.maxIntrinsicWidth(Constraints.Infinity) > part }
        val placeables =
            if (stacked) {
                pills.map { it.measure(Constraints.fixedWidth(width)) }
            } else {
                // Equal parts, rounded as a row of weights rounds them, so the pixels fall where they did before.
                val room = width - gapPx * (pills.size - 1)
                val rounded = (room.toFloat() / pills.size).roundToInt()
                var remainder = room - rounded * pills.size
                pills.map { pill ->
                    val pillWidth = rounded + remainder.sign
                    remainder -= remainder.sign
                    pill.measure(Constraints.fixedWidth(pillWidth))
                }
            }
        val height =
            if (stacked) {
                placeables.sumOf { it.height } + gapPx * (placeables.size - 1).coerceAtLeast(0)
            } else {
                placeables.maxOfOrNull { it.height } ?: 0
            }
        layout(width, height) {
            var x = 0
            var y = 0
            placeables.forEach { placeable ->
                placeable.placeRelative(x, y)
                if (stacked) y += placeable.height + gapPx else x += placeable.width + gapPx
            }
        }
    }
}

/** The font scale from which the action pills stack. */
private const val STACKED_PILLS_FONT_SCALE = 1.5f
