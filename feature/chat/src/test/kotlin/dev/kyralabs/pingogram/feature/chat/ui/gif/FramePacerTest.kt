package dev.kyralabs.pingogram.feature.chat.ui.gif

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** A GIF's frames show at their time, at 30 frames per second at most, from the first frame of each loop. */
class FramePacerTest {
    private var now = 0L
    private val pacer = FramePacer { now }

    @Test
    fun `a GIF of 30 frames per second or fewer keeps every frame`() {
        assertEquals(30, shownOf(framesPerSecond = 30))
        assertEquals(24, shownOf(framesPerSecond = 24))
    }

    @Test
    fun `a faster GIF drops frames to stay at 30 frames per second`() {
        assertEquals(30, shownOf(framesPerSecond = 60))
    }

    @Test
    fun `the first frame of each loop shows`() {
        pacer.shown(presentationUs = 2_000_000)

        pacer.restart()

        assertTrue(pacer.shows(presentationUs = 0))
    }

    @Test
    fun `a frame waits for its time from the loop's start`() {
        now = 1_000_000_000

        pacer.restart()

        assertEquals(500, pacer.millisUntil(presentationUs = 500_000))
        now += 600_000_000
        assertTrue(pacer.millisUntil(presentationUs = 500_000) < 0)
    }

    /** How many frames of a loop's first second at [framesPerSecond] show. */
    private fun shownOf(framesPerSecond: Int): Int =
        (0 until framesPerSecond)
            .also { pacer.restart() }
            .map { frame -> frame * MICROS_PER_SECOND / framesPerSecond }
            .count { presentationUs -> pacer.shows(presentationUs).also { if (it) pacer.shown(presentationUs) } }

    private companion object {
        const val MICROS_PER_SECOND = 1_000_000L
    }
}
