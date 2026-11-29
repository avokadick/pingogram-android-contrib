package dev.kyralabs.pingogram.core.ui.illustration

import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.Property
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.Track

/**
 * Where an [IllustrationScene] is at one frame: each group's transform and each path's alphas. One per drawn scene,
 * filled anew in the draw phase ([IllustrationTimeline.pose]), so drawing allocates nothing.
 */
internal class IllustrationPose(
    val scene: IllustrationScene,
) {
    val translateX = FloatArray(scene.groups.size)
    val translateY = FloatArray(scene.groups.size)
    val scaleX = FloatArray(scene.groups.size)
    val scaleY = FloatArray(scene.groups.size)
    val rotation = FloatArray(scene.groups.size)
    val fillAlpha = FloatArray(scene.paths.size)
    val strokeAlpha = FloatArray(scene.paths.size)

    init {
        rest()
    }

    /** The still frame: no transform, every path at its resting alphas. */
    fun rest() {
        translateX.fill(0f)
        translateY.fill(0f)
        scaleX.fill(1f)
        scaleY.fill(1f)
        rotation.fill(0f)
        scene.paths.forEachIndexed { index, path ->
            fillAlpha[index] = path.alpha.fill
            strokeAlpha[index] = path.alpha.stroke
        }
    }

    /** Sets [track]'s property of its group or path to [value]; alphas are kept within 0 to 1. */
    fun set(
        track: Track,
        value: Float,
    ) {
        val target = track.target
        when (track.property) {
            Property.TranslateX -> translateX[target] = value
            Property.TranslateY -> translateY[target] = value
            Property.ScaleX -> scaleX[target] = value
            Property.ScaleY -> scaleY[target] = value
            Property.Rotation -> rotation[target] = value
            Property.FillAlpha -> fillAlpha[target] = value.coerceIn(0f, 1f)
            Property.StrokeAlpha -> strokeAlpha[target] = value.coerceIn(0f, 1f)
        }
    }
}
