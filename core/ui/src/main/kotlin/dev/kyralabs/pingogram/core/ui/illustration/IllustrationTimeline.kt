package dev.kyralabs.pingogram.core.ui.illustration

import androidx.compose.animation.core.Easing
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.EasingToken
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.Phase
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.Track
import kotlin.math.min

/**
 * An [IllustrationScene]'s motion as functions of time (`docs/adr/0046-illustrations.md`, point 5): the entrance, then
 * the loop [IllustrationScene.Timing.loops] times, then the still frame. [Illustration] runs the clocks; this says what
 * each group and path looks like at a moment, so tests need no clock.
 */
internal object IllustrationTimeline {
    /** What plays when a scene appears: the still frame at once with reduced motion or once it has played. */
    fun steps(
        scene: IllustrationScene,
        reducedMotion: Boolean,
        played: Boolean,
    ): List<Step> =
        if (reducedMotion || played) {
            listOf(Step.Still)
        } else {
            listOf(Step.Entrance) + List(scene.timing.loops) { Step.Loop(it) } + Step.Still
        }

    /**
     * The entrance's clocks: one per start delay for the springs, which run on the motion scheme's spatial spec,
     * and one per fade, which runs on its own token, duration and delay.
     */
    fun entranceDrivers(scene: IllustrationScene): List<Driver> =
        scene.tracks
            .filter { it.phase == Phase.Entrance }
            .map(::driverOf)
            .distinct()

    fun driverOf(track: Track): Driver =
        if (track.window.easing == EasingToken.Spring) {
            Driver.Spring(track.window.delayMillis)
        } else {
            Driver.Fade(track.window.delayMillis, track.window.durationMillis, track.window.easing)
        }

    /** An entrance track's value at [progress] of its driver, from its first value to rest; a spring may overshoot. */
    fun entranceValue(
        track: Track,
        progress: Float,
    ): Float = track.values[0] + (track.values[1] - track.values[0]) * progress

    /**
     * A loop track's value [timeMillis] into the loop: its keyframes spread evenly over its window (its delay, then its
     * duration), each step between two of them eased by [easing]; before and after the window it rests.
     */
    fun loopValue(
        track: Track,
        timeMillis: Float,
        easing: Easing,
    ): Float {
        val local = ((timeMillis - track.window.delayMillis) / track.window.durationMillis).coerceIn(0f, 1f)
        val steps = track.values.size - 1
        val position = local * steps
        val step = min(position.toInt(), steps - 1)
        val from = track.values[step]
        return from + (track.values[step + 1] - from) * easing.transform(position - step)
    }

    /** Sets [pose] for [step]: the still frame, the entrance at [clocks]' drivers, or the loop at [clocks]' time. */
    fun pose(
        step: Step,
        pose: IllustrationPose,
        clocks: Clocks,
        easing: (EasingToken) -> Easing,
    ) {
        pose.rest()
        val tracks = pose.scene.tracks
        when (step) {
            Step.Still -> {}

            Step.Entrance -> {
                tracks.forEach { track ->
                    if (track.phase == Phase.Entrance) {
                        pose.set(track, entranceValue(track, clocks.progress(driverOf(track))))
                    }
                }
            }

            is Step.Loop -> {
                tracks.forEach { track ->
                    if (track.phase == Phase.Loop) {
                        pose.set(track, loopValue(track, clocks.loopMillis, easing(track.window.easing)))
                    }
                }
            }
        }
    }

    /** A part of what a scene plays. */
    sealed interface Step {
        data object Entrance : Step

        /** The [index]th time through the loop, from 0. */
        data class Loop(
            val index: Int,
        ) : Step

        data object Still : Step
    }

    /** One entrance clock. */
    sealed interface Driver {
        /** The springs that start [delayMillis] in, on the motion scheme's spatial spec. */
        data class Spring(
            val delayMillis: Int,
        ) : Driver

        /** A fade on its own token, duration and delay. */
        data class Fade(
            val delayMillis: Int,
            val durationMillis: Int,
            val easing: EasingToken,
        ) : Driver
    }

    /** Where the clocks are: each entrance driver's progress, and how far into the current loop. */
    interface Clocks {
        /** [driver]'s progress through the entrance, 0 to 1, beyond 1 while a spring overshoots. */
        fun progress(driver: Driver): Float

        /** How far into the current loop, in milliseconds. */
        val loopMillis: Float
    }
}
