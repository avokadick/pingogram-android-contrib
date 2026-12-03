package dev.kyralabs.pingogram.feature.miniapp

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

/** What a page may do only right after the user's tap in it, for 10 seconds. */
class MiniAppTapsTest {
    private val clock = TestTimeSource()
    private val taps = MiniAppTaps(clock)

    @Test
    fun `no tap is never recent`() {
        clock += 1.seconds

        assertFalse(taps.recent())
    }

    @Test
    fun `a tap is recent for 10 seconds, and the latest counts`() {
        taps.tapped()
        clock += 10.seconds
        assertTrue(taps.recent())

        clock += 1.milliseconds
        assertFalse(taps.recent())

        taps.tapped()
        assertTrue(taps.recent())
    }
}
