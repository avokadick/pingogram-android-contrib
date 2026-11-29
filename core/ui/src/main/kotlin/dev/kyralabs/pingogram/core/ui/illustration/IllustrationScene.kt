package dev.kyralabs.pingogram.core.ui.illustration

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.PathParser

/**
 * One illustration of `docs/adr/0046-illustrations.md`: its still frame as paths in drawing order, the groups that
 * move, and the motion, all generated from `art/illustrations` ([Illustrations]). Drawn by [Illustration].
 */
@Immutable
class IllustrationScene internal constructor(
    internal val id: String,
    internal val frame: Frame,
    internal val timing: Timing,
    internal val groups: List<Group>,
    internal val paths: List<PathSpec>,
    internal val tracks: List<Track>,
) {
    /** The paths, parsed the first time the scene draws and kept for every later one. */
    internal val parsedPaths: List<Path> by lazy { paths.map { PathParser().parsePathString(it.data).toPath() } }

    /**
     * The size in dp, which is also the paths' viewport, and whether right-to-left layouts mirror the scene; scenes
     * that show time do not (16 and 37).
     */
    @Immutable
    internal class Frame(
        val width: Int,
        val height: Int,
        val mirrors: Boolean,
    )

    /** How long the entrance and one loop last, and how many times the loop plays before the still frame. */
    @Immutable
    internal class Timing(
        val entranceMillis: Int,
        val loopMillis: Int,
        val loops: Int,
    )

    /** A group that moves, about its pivot, in viewport units. */
    @Immutable
    internal class Group(
        val id: String,
        val pivotX: Float,
        val pivotY: Float,
    )

    /**
     * One path, in [group] (an index in [groups], or -1 for a still one), painted with [ink] at its resting [alpha].
     */
    @Immutable
    internal class PathSpec(
        val name: String?,
        val group: Int,
        val ink: Ink,
        val alpha: Alpha,
        val data: String,
    )

    /** A path's color slot, whether it is filled, stroked or both, and its stroke, in viewport units. */
    @Immutable
    internal class Ink(
        val slot: Slot,
        val paint: Paint,
        val strokeWidth: Float,
        val cap: StrokeCap,
        val join: StrokeJoin,
    )

    /** A path's resting fill and stroke alphas. */
    @Immutable
    internal class Alpha(
        val fill: Float,
        val stroke: Float,
    )

    /**
     * One property of one group (transforms) or path (alphas), through its keyframes, spread evenly over its [window].
     * Entrances go from their first value to rest; loops start and end at rest.
     */
    @Immutable
    internal class Track(
        val phase: Phase,
        val target: Int,
        val property: Property,
        val values: FloatArray,
        val window: Window,
    )

    /** When a track moves within its phase, and how it eases: [delayMillis] in, for [durationMillis]. */
    @Immutable
    internal class Window(
        val durationMillis: Int,
        val delayMillis: Int,
        val easing: EasingToken,
    )

    /** The seven color slots of ADR 0046, point 3, each a color role. */
    internal enum class Slot {
        Primary,
        PrimaryContainer,
        SecondaryContainer,
        TertiaryContainer,
        SurfaceHigh,
        Line,
        Accent,
    }

    internal enum class Paint { Fill, Stroke, FillAndStroke }

    internal enum class Phase { Entrance, Loop }

    internal enum class Property { TranslateX, TranslateY, ScaleX, ScaleY, Rotation, FillAlpha, StrokeAlpha }

    /** The motion spec's easings: the motion scheme's spatial spring, or one of Material 3's easing tokens. */
    internal enum class EasingToken {
        Spring,
        Emphasized,
        EmphasizedDecelerate,
        EmphasizedAccelerate,
        Standard,
        StandardDecelerate,
        StandardAccelerate,
    }
}
