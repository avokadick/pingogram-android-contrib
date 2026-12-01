package dev.kyralabs.pingogram.feature.chat.ui.content

import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.kyralabs.pingogram.core.ui.theme.PingogramTheme
import dev.kyralabs.pingogram.core.ui.theme.sizes
import dev.kyralabs.pingogram.feature.chat.ui.ComponentActivityRegistration
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A round video message grows into the player without being measured again in each frame
 * (`docs/audit/smoothness-audit-2026-12.md`, F14): its full width is set in the layout once as it starts, and given
 * back once it has shrunk; the spring between only scales it.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class VideoNoteGrowthTest {
    @get:Rule(order = 0)
    val componentActivity = ComponentActivityRegistration()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var playback by mutableStateOf(Playback.Stopped)
    private var small = IntSize.Zero
    private var full = IntSize.Zero

    private fun showNote() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            PingogramTheme(dynamicColor = false) {
                val sizes = MaterialTheme.sizes
                with(LocalDensity.current) {
                    val side = sizes.videoNote.roundToPx()
                    val width = minOf(sizes.bubbleMaxWidth.roundToPx(), WINDOW_WIDTH_DP.dp.roundToPx())
                    small = IntSize(side, side)
                    full = IntSize(width, width)
                }
                MessageVideoNote(
                    content = ContentPreviewData.videoNote(minithumbnail = null, isViewed = true),
                    onPlayPause = {},
                    playback = playback,
                )
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
    }

    private fun noteSize(): IntSize =
        composeRule
            .onNode(hasContentDescription("Round video message", substring = true), useUnmergedTree = true)
            .fetchSemanticsNode()
            .size

    /** The note's size in each frame for [frames] frames: its layout, which the list measures. */
    private fun sizesOver(frames: Int): List<IntSize> =
        List(frames) {
            composeRule.mainClock.advanceTimeByFrame()
            noteSize()
        }

    /** [sizes] with repeats in a row dropped: each size the layout took, in order. */
    private fun changes(sizes: List<IntSize>): List<IntSize> =
        sizes.filterIndexed { i, size ->
            i == 0 ||
                size != sizes[i - 1]
        }

    @Test
    fun `the full width is set once as playing starts, never in between while the circle grows`() {
        showNote()
        assertEquals(small, noteSize())

        playback = Playback(isPlaying = true, progress = { 0f })

        assertEquals(listOf(small, full), changes(listOf(small) + sizesOver(SPRING_FRAMES)))
    }

    @Test
    fun `the full width is held while the circle shrinks back, and given back once, when it has`() {
        showNote()
        playback = Playback(isPlaying = true, progress = { 0f })
        assertEquals(full, sizesOver(SETTLED_FRAMES).last())

        playback = Playback.Stopped

        assertEquals(listOf(full, small), changes(listOf(full) + sizesOver(SETTLED_FRAMES)))
    }

    private companion object {
        /** The width of the test's window ([Config] qualifiers). */
        const val WINDOW_WIDTH_DP = 411

        /** Frames into the spring: about half a second. */
        const val SPRING_FRAMES = 30

        /** Frames until the spring has settled: about two seconds. */
        const val SETTLED_FRAMES = 120
    }
}
