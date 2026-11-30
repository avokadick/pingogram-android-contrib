package dev.kyralabs.pingogram.feature.miniapp.web

import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What the bridge's script posts, and what the app makes of it (Robolectric for `org.json`). */
@RunWith(RobolectricTestRunner::class)
class MiniAppBridgeTest {
    @Test
    fun `the script defines the proxy Telegram's script posts to, forwarding to the listener only`() {
        assertTrue(MiniAppBridge.SCRIPT.contains("window.TelegramWebviewProxy = Object.freeze("))
        assertTrue(MiniAppBridge.SCRIPT.contains("var bridge = window.${MiniAppBridge.LISTENER};"))
    }

    @Test
    fun `a posted event becomes the page's event, its data null or JSON`() {
        val posted = """{"eventType":"web_app_setup_back_button","eventData":"{\"is_visible\":true}"}"""
        val back = MiniAppBridge.event(posted)

        assertEquals(MiniAppEvent.SetupBackButton(isVisible = true), back)
        assertEquals(MiniAppEvent.Ready, MiniAppBridge.event("""{"eventType":"web_app_ready","eventData":null}"""))
    }

    @Test
    fun `anything else is ignored`() {
        assertNull(MiniAppBridge.event("not json"))
        assertNull(MiniAppBridge.event("""{"eventData":"{}"}"""))
        assertNull(MiniAppBridge.event("""{"eventType":"web_app_teleport","eventData":null}"""))
    }
}
