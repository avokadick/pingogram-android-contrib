package dev.kyralabs.pingogram.core.ui.illustration

import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.Paint
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.Slot
import dev.kyralabs.pingogram.core.ui.transition.isReducedMotion
import kotlin.math.roundToInt

/**
 * Whether every [Illustration] below shows its still frame at once. Screenshot tests that capture without a test
 * clock set it: such a capture draws whatever frame the entrance has reached, which varies from run to run, and goldens
 * record the still frame (`docs/adr/0046-illustrations.md`).
 */
val LocalIllustrationStill = staticCompositionLocalOf { false }

/**
 * Draws [scene] (`docs/adr/0046-illustrations.md`): its paths in the theme's color roles, decorative, so screen readers
 * skip it. When it first appears it enters on the motion scheme's spatial spring, plays its loop twice and rests on its
 * still frame; with reduced motion, in previews and after a rotation or a process restore, the still frame shows at
 * once. Every frame is drawn in the draw phase, so playing never recomposes.
 *
 * Its size is the scene's in dp, never wider than the space it gets nor taller than a third of the height it has (the
 * window's, inside a scrolling column), keeping its proportions. Right-to-left layouts mirror it unless it shows time.
 */
@Composable
fun Illustration(
    scene: IllustrationScene,
    modifier: Modifier = Modifier,
) {
    val reducedMotion = isReducedMotion() || LocalInspectionMode.current || LocalIllustrationStill.current
    var played by rememberSaveable(scene.id) { mutableStateOf(false) }
    // Decided once, as the scene appears: a later change of the setting or of [played] does not restart it.
    val steps = remember(scene) { IllustrationTimeline.steps(scene, reducedMotion, played) }
    val motion = remember(scene) { IllustrationMotion(scene, steps.first()) }
    val spring = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    LaunchedEffect(motion) {
        if (steps.size > 1) {
            played = true
            motion.play(steps, spring)
        }
    }
    val colors = MaterialTheme.colorScheme
    val mirrored = scene.frame.mirrors && LocalLayoutDirection.current == LayoutDirection.Rtl
    val windowHeight = LocalWindowInfo.current.containerSize.height
    Spacer(
        modifier
            .illustrationSize(scene, windowHeight)
            .drawWithCache {
                val painter = ScenePainter(scene)
                onDrawBehind {
                    IllustrationTimeline.pose(motion.step, painter.pose, motion, IllustrationMotion::easingOf)
                    val scale = size.width / scene.frame.width
                    withTransform({
                        if (mirrored) scale(scaleX = -1f, scaleY = 1f, pivot = center)
                        scale(scaleX = scale, scaleY = scale, pivot = Offset.Zero)
                    }) {
                        with(painter) { draw(colors) }
                    }
                }
            },
    )
}

/** Draws one scene at its [pose], which the caller sets each frame; made once per size, so a frame allocates little. */
private class ScenePainter(
    private val scene: IllustrationScene,
) {
    val pose = IllustrationPose(scene)
    private val strokes = scene.paths.map { Stroke(width = it.ink.strokeWidth, cap = it.ink.cap, join = it.ink.join) }

    /** The paths in order, each run of a group's paths under its transform, about its pivot. */
    fun DrawScope.draw(colors: ColorScheme) {
        var index = 0
        while (index < scene.paths.size) {
            val group = scene.paths[index].group
            var end = index + 1
            while (end < scene.paths.size && scene.paths[end].group == group) end++
            if (group < 0) {
                drawPaths(index, end, colors)
            } else {
                val pivot = Offset(scene.groups[group].pivotX, scene.groups[group].pivotY)
                val from = index
                withTransform({
                    translate(pose.translateX[group], pose.translateY[group])
                    rotate(pose.rotation[group], pivot)
                    scale(pose.scaleX[group], pose.scaleY[group], pivot)
                }) { drawPaths(from, end, colors) }
            }
            index = end
        }
    }

    /** The paths from [from] until [until]: fill, stroke or both, in their slot's color at their alphas. */
    private fun DrawScope.drawPaths(
        from: Int,
        until: Int,
        colors: ColorScheme,
    ) {
        for (index in from until until) {
            val ink = scene.paths[index].ink
            val path = scene.parsedPaths[index]
            val color = colors.slotColor(ink.slot)
            if (ink.paint != Paint.Stroke) drawPath(path, color, alpha = pose.fillAlpha[index])
            if (ink.paint != Paint.Fill) drawPath(path, color, alpha = pose.strokeAlpha[index], style = strokes[index])
        }
    }
}

/** The color role of each of the seven slots (ADR 0046, point 3). */
private fun ColorScheme.slotColor(slot: Slot): Color =
    when (slot) {
        Slot.Primary -> primary
        Slot.PrimaryContainer -> primaryContainer
        Slot.SecondaryContainer -> secondaryContainer
        Slot.TertiaryContainer -> tertiaryContainer
        Slot.SurfaceHigh -> surfaceContainerHigh
        Slot.Line -> onSurface
        Slot.Accent -> tertiary
    }

/**
 * The scene's size in dp, within the width it gets and a third of the height it has ([windowHeight] where that is
 * unbounded, as in a scrolling column), keeping its proportions.
 */
private fun Modifier.illustrationSize(
    scene: IllustrationScene,
    windowHeight: Int,
): Modifier =
    layout { measurable, constraints ->
        val width =
            scene.frame.width.dp
                .toPx()
        val height =
            scene.frame.height.dp
                .toPx()
        val available =
            when {
                constraints.hasBoundedHeight -> constraints.maxHeight
                windowHeight > 0 -> windowHeight
                else -> Constraints.Infinity
            }
        val fit = minOf(1f, constraints.maxWidth / width, available / THIRD / height)
        val placeable =
            measurable.measure(Constraints.fixed((width * fit).roundToInt(), (height * fit).roundToInt()))
        layout(placeable.width, placeable.height) { placeable.place(0, 0) }
    }

/** An illustration takes at most a third of the height it has (ADR 0046, point 4). */
private const val THIRD = 3f
