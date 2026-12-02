package dev.kyralabs.pingogram.feature.chat.ui.content

import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * Clips to [shape] without a path clip (`docs/PERFORMANCE.md`, "No path clips on scrolling content"). Compose hands
 * Android a round rect only where all four corners match, and anything else as a path, which the GPU turns into a mask
 * on every draw; a bubble's media has unequal corners (grouped bubbles, a square side under a header or above a
 * caption). So the corners are cut by a few round rects that each have one radius all round and reach that radius past
 * the sides whose corners they leave to another: their intersection is [shape], corner for corner. A rect clip without
 * round corners; a plain clip for a shape that is not corner-based or needs more than [MAX_PARTS] round rects.
 */
internal fun Modifier.clipCorners(shape: Shape): Modifier {
    if (shape !is CornerBasedShape) return clip(shape)
    val parts = cornerClipCount(shape)
    return when {
        parts == 0 -> clip(RectangleShape)
        parts > MAX_PARTS -> clip(shape)
        else -> (0 until parts).fold(this) { clipped, part -> clipped.clip(CornerClip(shape, part)) }
    }
}

/**
 * How many round rects [clipCorners] cuts [shape]'s corners with: corners of one size share one where they lie along
 * a side, or all round. Sizes equal here are equal in pixels; sizes that differ here but match in pixels take fewer.
 */
private fun cornerClipCount(shape: CornerBasedShape): Int =
    Corner.entries
        .zip(listOf(shape.topStart, shape.topEnd, shape.bottomEnd, shape.bottomStart))
        .filter { (_, size) -> size != ZeroCornerSize }
        .groupBy({ it.second }, { it.first })
        .values
        .sumOf { partsOf(it.toSet()).size }

/** [part] of [clipCorners]'s round rects for [shape], by its corners' radii in pixels; the bounds if there is none. */
@Immutable
internal class CornerClip(
    private val shape: CornerBasedShape,
    private val part: Int,
) : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val outline = shape.createOutline(size, layoutDirection, density)
        val cut = (outline as? Outline.Rounded)?.let { cutsOf(it.roundRect).getOrNull(part) }
        return if (cut == null) {
            Outline.Rectangle(outline.bounds)
        } else {
            Outline.Rounded(roundRectOf(cut.second, cut.first, size))
        }
    }

    override fun equals(other: Any?): Boolean = other is CornerClip && other.shape == shape && other.part == part

    override fun hashCode(): Int = HASH * shape.hashCode() + part
}

/**
 * [round]'s corners as round rects of one radius each, in order: the radius, and the corners it rounds. Its corners are
 * absolute, already mirrored in right-to-left layouts and capped to the size.
 */
private fun cutsOf(round: RoundRect): List<Pair<Float, Set<Corner>>> =
    listOf(
        Corner.TopLeft to round.topLeftCornerRadius.x,
        Corner.TopRight to round.topRightCornerRadius.x,
        Corner.BottomRight to round.bottomRightCornerRadius.x,
        Corner.BottomLeft to round.bottomLeftCornerRadius.x,
    ).filter { (_, radius) -> radius > 0f }
        .groupBy({ it.second }, { it.first })
        .flatMap { (radius, corners) -> partsOf(corners.toSet()).map { radius to it } }

/** A corner of a box. */
private enum class Corner { TopLeft, TopRight, BottomRight, BottomLeft }

/** The box's sides, by their two corners. */
private val TOP = setOf(Corner.TopLeft, Corner.TopRight)
private val RIGHT = setOf(Corner.TopRight, Corner.BottomRight)
private val BOTTOM = setOf(Corner.BottomRight, Corner.BottomLeft)
private val LEFT = setOf(Corner.BottomLeft, Corner.TopLeft)
private val SIDES = listOf(TOP, RIGHT, BOTTOM, LEFT)

/**
 * [corners] of one size as round rects of that size, each rounding only its own: all four, two along a side, or one
 * take one; two across a diagonal take two, three a side and one.
 */
private fun partsOf(corners: Set<Corner>): List<Set<Corner>> =
    when {
        corners.size == Corner.entries.size || corners.size == 1 || corners in SIDES -> listOf(corners)
        corners.size == 2 -> corners.map { setOf(it) }
        else -> SIDES.first { corners.containsAll(it) }.let { side -> listOf(side, corners - side) }
    }

/**
 * A round rect of [radius] all round, over a box of [size], whose corners other than [corners] fall outside it: it
 * reaches [radius] past every side none of [corners] is on, so it meets the box's other corners with straight sides.
 */
private fun roundRectOf(
    corners: Set<Corner>,
    radius: Float,
    size: Size,
): RoundRect {
    fun past(side: Set<Corner>) = if (corners.none { it in side }) radius else 0f
    return RoundRect(
        left = -past(LEFT),
        top = -past(TOP),
        right = size.width + past(RIGHT),
        bottom = size.height + past(BOTTOM),
        cornerRadius = CornerRadius(radius),
    )
}

/** The most round rects [clipCorners] cuts with: a bubble's media needs three at most, a grouped album cell too. */
private const val MAX_PARTS = 3

private const val HASH = 31
