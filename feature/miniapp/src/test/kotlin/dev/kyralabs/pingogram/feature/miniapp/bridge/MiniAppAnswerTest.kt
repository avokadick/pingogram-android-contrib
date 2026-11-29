package dev.kyralabs.pingogram.feature.miniapp.bridge

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** [MiniAppAnswer] against the payloads of https://core.telegram.org/api/web-events (Robolectric for `org.json`). */
@RunWith(RobolectricTestRunner::class)
class MiniAppAnswerTest {
    private fun MiniAppAnswer.data() = JSONObject(json)

    @Test
    fun `a button press carries no data`() {
        assertEquals("null", MiniAppAnswer.mainButtonPressed().json)
        assertEquals(
            "window.Telegram.WebView.receiveEvent(\"back_button_pressed\", null);",
            MiniAppAnswer.backButtonPressed().script(),
        )
    }

    @Test
    fun `the script escapes what it hands the page`() {
        val answer = MiniAppAnswer.customMethodInvoked("1", null, "</script>\"); alert(1); (\"")

        val script = answer.script()

        assertEquals(
            "window.Telegram.WebView.receiveEvent(\"custom_method_invoked\", ${answer.json});",
            script,
        )
        assertEquals("</script>\"); alert(1); (\"", answer.data().getString("error"))
    }

    @Test
    fun `a popup closed by a button names it, a dismissed one is empty`() {
        assertEquals("ok", MiniAppAnswer.popupClosed("ok").data().getString("button_id"))
        assertEquals("{}", MiniAppAnswer.popupClosed(null).json)
    }

    @Test
    fun `the viewport and safe areas are in the documented fields`() {
        val viewport = MiniAppAnswer.viewportChanged(height = 640, isStateStable = false).data()
        val area = MiniAppAnswer.safeAreaChanged(MiniAppInsets(top = 24, bottom = 16, left = 0, right = 0)).data()

        val fields = listOf(viewport["height"], viewport["is_state_stable"], viewport["is_expanded"])
        assertEquals(listOf(640, false, true), fields)
        val content = MiniAppAnswer.contentSafeAreaChanged(MiniAppInsets(0, 0, 0, 0))
        assertEquals("content_safe_area_changed", content.eventType)
        assertEquals(listOf(24, 16, 0, 0), listOf(area["top"], area["bottom"], area["left"], area["right"]))
    }

    @Test
    fun `a custom method's result is JSON, not a string`() {
        val answer = MiniAppAnswer.customMethodInvoked("7", "{\"count\":2}", null).data()

        assertEquals("7", answer.getString("req_id"))
        assertEquals(2, answer.getJSONObject("result").getInt("count"))
        assertFalse(answer.has("error"))
    }

    @Test
    fun `an invoice is always closed unpaid`() {
        val answer = MiniAppAnswer.invoiceCancelled("abc")

        assertEquals("invoice_closed", answer.eventType)
        assertEquals("{\"slug\":\"abc\",\"status\":\"cancelled\"}", answer.json)
    }

    @Test
    fun `refusals carry the documented status or error`() {
        assertEquals("{\"status\":\"cancelled\"}", MiniAppAnswer.writeAccessRequested(allowed = false).json)
        assertEquals("{\"status\":\"sent\"}", MiniAppAnswer.phoneRequested(sent = true).json)
        assertEquals("{\"error\":\"ALREADY_FULLSCREEN\"}", MiniAppAnswer.fullscreenFailed(true).json)
        assertEquals("{\"available\":false}", MiniAppAnswer.locationUnavailable(request = true).json)
        assertEquals("location_checked", MiniAppAnswer.locationUnavailable(request = false).eventType)
        assertEquals("{\"req_id\":\"r1\"}", MiniAppAnswer.clipboardEmpty("r1").json)
        assertEquals("{\"error\":\"USER_DECLINED\"}", MiniAppAnswer.preparedMessageFailed("USER_DECLINED").json)
    }

    @Test
    fun `answers are equal by event and data, and never print their data`() {
        assertEquals(MiniAppAnswer.clipboardEmpty("r1"), MiniAppAnswer.clipboardEmpty("r1"))
        assertEquals("MiniAppAnswer(clipboard_text_received)", MiniAppAnswer.clipboardEmpty("secret").toString())
    }
}
