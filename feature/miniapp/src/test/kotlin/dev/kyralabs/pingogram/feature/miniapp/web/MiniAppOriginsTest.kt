package dev.kyralabs.pingogram.feature.miniapp.web

import dev.kyralabs.pingogram.core.domain.model.MiniAppUrl
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Which messages reach the app: the main frame, over HTTPS, from the launch's origin where it must be the same. */
class MiniAppOriginsTest {
    private val same = MiniAppUrl("https://Example.org:8443/app?x=1#tgWebAppData=a", requireSameOrigin = true)
    private val any = same.copy(requireSameOrigin = false)

    @Test
    fun `the bridge is installed for the launch's origin only where it must be the same`() {
        assertEquals(setOf("https://example.org:8443"), MiniAppOrigins.rules(same))
        assertEquals(setOf("*"), MiniAppOrigins.rules(any))
    }

    @Test
    fun `only the main frame over HTTPS is heard`() {
        assertTrue(MiniAppOrigins.accepts(any, "https://other.example", isMainFrame = true))
        assertFalse(MiniAppOrigins.accepts(any, "https://other.example", isMainFrame = false))
        assertFalse(MiniAppOrigins.accepts(any, "http://other.example", isMainFrame = true))
        assertFalse(MiniAppOrigins.accepts(any, "null", isMainFrame = true))
    }

    @Test
    fun `where the origin must be the same, another one is not heard`() {
        assertTrue(MiniAppOrigins.accepts(same, "https://example.org:8443", isMainFrame = true))
        assertFalse(MiniAppOrigins.accepts(same, "https://example.org", isMainFrame = true))
        assertFalse(MiniAppOrigins.accepts(same, "https://evil.example", isMainFrame = true))
    }
}
