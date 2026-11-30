package dev.kyralabs.pingogram.feature.miniapp

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** A web link the page opens is the user's only right after their tap in the page. */
class MiniAppLinksTest {
    @Test
    fun `a link within a second of a tap is the user's`() {
        assertTrue(isUserLink(lastTap = 10_000, now = 10_000))
        assertTrue(isUserLink(lastTap = 10_000, now = 11_000))
    }

    @Test
    fun `a link later, before any tap or from a clock gone back is not`() {
        assertFalse(isUserLink(lastTap = 10_000, now = 11_001))
        assertFalse(isUserLink(lastTap = -1, now = 500))
        assertFalse(isUserLink(lastTap = 10_000, now = 9_000))
    }
}
