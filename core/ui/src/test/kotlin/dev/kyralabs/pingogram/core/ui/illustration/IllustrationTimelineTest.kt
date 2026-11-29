package dev.kyralabs.pingogram.core.ui.illustration

import androidx.compose.animation.core.Easing
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.Alpha
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.EasingToken
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.Frame
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.Group
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.Ink
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.Paint
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.PathSpec
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.Phase
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.Property
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.Slot
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.Timing
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.Track
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationScene.Window
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationTimeline.Driver
import dev.kyralabs.pingogram.core.ui.illustration.IllustrationTimeline.Step
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** [IllustrationTimeline] on a small scene: what plays, and each group's and path's values at a moment. */
class IllustrationTimelineTest {
    private val enter =
        Track(Phase.Entrance, 0, Property.TranslateY, floatArrayOf(12f, 0f), Window(500, 0, EasingToken.Spring))
    private val fade =
        Track(
            Phase.Entrance,
            1,
            Property.FillAlpha,
            floatArrayOf(0f, 0.35f),
            Window(300, 250, EasingToken.StandardDecelerate),
        )
    private val turn =
        Track(
            Phase.Loop,
            0,
            Property.Rotation,
            floatArrayOf(0f, -8f, 6f, 0f),
            Window(1200, 600, EasingToken.Emphasized),
        )
    private val pulse =
        Track(Phase.Loop, 1, Property.FillAlpha, floatArrayOf(0.35f, 1f, 0.35f), Window(800, 0, EasingToken.Standard))
    private val scene =
        IllustrationScene(
            id = "test",
            frame = Frame(240, 180, mirrors = true),
            timing = Timing(entranceMillis = 550, loopMillis = 3200, loops = 2),
            groups = listOf(Group("anim-dart", 88f, 110f)),
            paths = listOf(path(group = 0, fillAlpha = 1f), path(group = -1, fillAlpha = 0.35f)),
            tracks = listOf(enter, fade, turn, pulse),
        )

    @Test
    fun `a scene enters, plays its loop twice and rests, and with reduced motion or once played it rests at once`() {
        assertEquals(
            listOf(Step.Entrance, Step.Loop(0), Step.Loop(1), Step.Still),
            IllustrationTimeline.steps(scene, reducedMotion = false, played = false),
        )
        assertEquals(listOf(Step.Still), IllustrationTimeline.steps(scene, reducedMotion = true, played = false))
        assertEquals(listOf(Step.Still), IllustrationTimeline.steps(scene, reducedMotion = false, played = true))
    }

    @Test
    fun `springs share a clock per start delay, and each fade has its own`() {
        assertEquals(
            listOf(Driver.Spring(0), Driver.Fade(250, 300, EasingToken.StandardDecelerate)),
            IllustrationTimeline.entranceDrivers(scene),
        )
    }

    @Test
    fun `an entrance goes from its value to rest, and a spring's overshoot goes past rest`() {
        assertEquals(12f, IllustrationTimeline.entranceValue(enter, 0f))
        assertEquals(6f, IllustrationTimeline.entranceValue(enter, 0.5f))
        assertEquals(0f, IllustrationTimeline.entranceValue(enter, 1f))
        assertEquals(-1.2f, IllustrationTimeline.entranceValue(enter, 1.1f), DELTA)
    }

    @Test
    fun `a loop rests outside its window and spreads its keyframes evenly within it`() {
        assertEquals(0f, IllustrationTimeline.loopValue(turn, 0f, LINEAR))
        assertEquals(0f, IllustrationTimeline.loopValue(turn, 599f, LINEAR))
        assertEquals(-8f, IllustrationTimeline.loopValue(turn, 1000f, LINEAR))
        assertEquals(-1f, IllustrationTimeline.loopValue(turn, 1200f, LINEAR), DELTA)
        assertEquals(6f, IllustrationTimeline.loopValue(turn, 1400f, LINEAR))
        assertEquals(0f, IllustrationTimeline.loopValue(turn, 1800f, LINEAR))
        assertEquals(0f, IllustrationTimeline.loopValue(turn, 3200f, LINEAR))
    }

    @Test
    fun `each step between two keyframes is eased on its own`() {
        // Half way through the first step, an easing that reaches 0.8 there gives 80% of the way to -8°.
        val easing = Easing { if (it == 0.5f) 0.8f else it }

        assertEquals(-6.4f, IllustrationTimeline.loopValue(turn, 800f, easing), DELTA)
    }

    @Test
    fun `the pose is the still frame, the entrance at its clocks, or the loop at its time`() {
        val pose = IllustrationPose(scene)
        val clocks = Clocks(progress = mapOf(Driver.Spring(0) to 0.5f), loopMillis = 1000f)

        IllustrationTimeline.pose(Step.Entrance, pose, clocks) { LINEAR }
        assertEquals(6f, pose.translateY[0])
        assertEquals(0.35f, pose.fillAlpha[1], DELTA)

        IllustrationTimeline.pose(Step.Loop(1), pose, clocks) { LINEAR }
        assertEquals(0f, pose.translateY[0])
        assertEquals(-8f, pose.rotation[0])
        assertEquals(0.35f, pose.fillAlpha[1], DELTA)

        IllustrationTimeline.pose(Step.Still, pose, clocks) { LINEAR }
        assertEquals(0f, pose.rotation[0])
        assertEquals(1f, pose.fillAlpha[0])
        assertEquals(0.35f, pose.fillAlpha[1])
    }

    @Test
    fun `alphas stay within 0 and 1 while a value overshoots`() {
        val pose = IllustrationPose(scene)

        pose.set(pulse, 1.2f)

        assertEquals(1f, pose.fillAlpha[1])
    }

    private class Clocks(
        private val progress: Map<Driver, Float>,
        override val loopMillis: Float,
    ) : IllustrationTimeline.Clocks {
        override fun progress(driver: Driver): Float = progress[driver] ?: 1f
    }

    private companion object {
        const val DELTA = 1e-4f
        val LINEAR = Easing { it }

        fun path(
            group: Int,
            fillAlpha: Float,
        ) = PathSpec(
            name = null,
            group = group,
            ink = Ink(Slot.Primary, Paint.Fill, 0f, StrokeCap.Butt, StrokeJoin.Miter),
            alpha = Alpha(fillAlpha, 1f),
            data = "M0,0L1,1Z",
        )
    }
}
