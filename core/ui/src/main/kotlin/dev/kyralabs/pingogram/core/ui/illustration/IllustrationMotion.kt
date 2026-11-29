package dev.kyralabs.pingogram.core.ui.illustration

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.MotionDurationScale
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.EasingToken
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationTimeline.Driver
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationTimeline.Step
import dev.kyralabs.pingogram.core.ui.theme.EmphasizedAccelerateEasing
import dev.kyralabs.pingogram.core.ui.theme.EmphasizedDecelerateEasing
import dev.kyralabs.pingogram.core.ui.theme.EmphasizedEasing
import dev.kyralabs.pingogram.core.ui.theme.StandardAccelerateEasing
import dev.kyralabs.pingogram.core.ui.theme.StandardDecelerateEasing
import dev.kyralabs.pingogram.core.ui.theme.StandardEasing
import dev.kyralabs.pingogram.core.ui.theme.illustrationClock
import dev.kyralabs.pingogram.core.ui.theme.illustrationTween
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Plays one drawn [IllustrationScene] (`docs/adr/0046-illustrations.md`, point 5): an [Animatable] per entrance
 * driver, then a linear clock through each loop. [step], the drivers and the clock are state read in the draw phase, so
 * playing redraws the scene without recomposing it. Every clock follows the animator duration scale.
 */
internal class IllustrationMotion(
    private val scene: IllustrationScene,
    first: Step,
) : IllustrationTimeline.Clocks {
    var step by mutableStateOf(first)
        private set

    private val drivers: Map<Driver, Animatable<Float, AnimationVector1D>> =
        IllustrationTimeline.entranceDrivers(scene).associateWith { Animatable(0f) }

    private val clock = Animatable(0f)

    override val loopMillis: Float get() = clock.value

    override fun progress(driver: Driver): Float = drivers[driver]?.value ?: 1f

    /** Plays [steps] in turn, the entrance's springs on [spring]; returns on the last, the still frame. */
    suspend fun play(
        steps: List<Step>,
        spring: FiniteAnimationSpec<Float>,
    ) {
        steps.forEach { next ->
            step = next
            when (next) {
                Step.Entrance -> {
                    coroutineScope {
                        drivers.forEach { (driver, clock) ->
                            launch { run(driver, clock, spring) }
                        }
                    }
                }

                is Step.Loop -> {
                    runLoop()
                }

                Step.Still -> {}
            }
        }
    }

    private suspend fun run(
        driver: Driver,
        clock: Animatable<Float, AnimationVector1D>,
        spring: FiniteAnimationSpec<Float>,
    ) {
        when (driver) {
            is Driver.Spring -> {
                // A spring has no delay of its own: wait, scaled as the spring's own time is.
                val scale = currentCoroutineContext()[MotionDurationScale]?.scaleFactor ?: 1f
                delay((driver.delayMillis * scale).toLong())
                clock.animateTo(1f, spring)
            }

            is Driver.Fade -> {
                clock.animateTo(
                    1f,
                    illustrationTween(driver.durationMillis, driver.delayMillis, easingOf(driver.easing)),
                )
            }
        }
    }

    private suspend fun runLoop() {
        clock.snapTo(0f)
        clock.animateTo(scene.timing.loopMillis.toFloat(), illustrationClock(scene.timing.loopMillis))
    }

    companion object {
        /** The theme's easing token for [token]; loops never spring (the generator refuses it). */
        fun easingOf(token: EasingToken): Easing =
            when (token) {
                EasingToken.Emphasized -> EmphasizedEasing
                EasingToken.EmphasizedDecelerate -> EmphasizedDecelerateEasing
                EasingToken.EmphasizedAccelerate -> EmphasizedAccelerateEasing
                EasingToken.Standard -> StandardEasing
                EasingToken.StandardDecelerate -> StandardDecelerateEasing
                EasingToken.StandardAccelerate -> StandardAccelerateEasing
                EasingToken.Spring -> error("A spring runs on the motion scheme, not an easing curve")
            }
    }
}
