package dev.kyralabs.pingogram.feature.miniapp.bridge

import dev.kyralabs.pingogram.core.domain.model.MiniAppTheme
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * [MiniAppAnswer], [PageAnswers] and [RequestAnswers] against the payloads of https://core.telegram.org/api/web-events
 * (Robolectric for `org.json`).
 */
@RunWith(RobolectricTestRunner::class)
class MiniAppAnswerTest {
    private fun MiniAppAnswer.data() = JSONObject(json)

    @Test
    fun `a button press carries no data`() {
        assertEquals("null", PageAnswers.buttonPressed(PageButton.Main).json)
        assertEquals(
            "window.Telegram.WebView.receiveEvent(\"back_button_pressed\", null);",
            PageAnswers.buttonPressed(PageButton.Back).script(),
        )
        assertEquals("settings_button_pressed", PageAnswers.buttonPressed(PageButton.Settings).eventType)
    }

    @Test
    fun `the script escapes what it hands the page`() {
        val answer = RequestAnswers.customMethodInvoked("1", null, "</script>\"); alert(1); (\"")

        val expected = "window.Telegram.WebView.receiveEvent(\"custom_method_invoked\", ${answer.json});"
        assertEquals(expected, answer.script())
        assertEquals("</script>\"); alert(1); (\"", answer.data().getString("error"))
    }

    @Test
    fun `a popup closed by a button names it, a dismissed one is empty`() {
        assertEquals("ok", PageAnswers.popupClosed("ok").data().getString("button_id"))
        assertEquals("{}", PageAnswers.popupClosed(null).json)
    }

    @Test
    fun `the viewport and safe areas are in the documented fields`() {
        val viewport = PageAnswers.viewportChanged(height = 640, isStateStable = false).data()
        val area = PageAnswers.safeAreaChanged(MiniAppInsets(top = 24, bottom = 16, left = 0, right = 0))
        val content = PageAnswers.safeAreaChanged(MiniAppInsets(0, 0, 0, 0), content = true)

        val fields = listOf(viewport["height"], viewport["is_state_stable"], viewport["is_expanded"])
        assertEquals(listOf(640, false, true), fields)
        assertEquals("safe_area_changed", area.eventType)
        assertEquals("{\"top\":24,\"bottom\":16,\"left\":0,\"right\":0}", area.json)
        assertEquals("content_safe_area_changed", content.eventType)
    }

    @Test
    fun `full screen answers its state or why it failed`() {
        assertEquals("{\"is_fullscreen\":true}", PageAnswers.fullscreenChanged(true).json)
        assertEquals("{\"error\":\"ALREADY_FULLSCREEN\"}", PageAnswers.fullscreenFailed(alreadyFullscreen = true).json)
        assertEquals("{\"error\":\"UNSUPPORTED\"}", PageAnswers.fullscreenFailed(alreadyFullscreen = false).json)
    }

    @Test
    fun `a custom method's result is JSON, not a string`() {
        val answer = RequestAnswers.customMethodInvoked("7", "{\"count\":2}", null).data()

        assertEquals("7", answer.getString("req_id"))
        assertEquals(2, answer.getJSONObject("result").getInt("count"))
        assertFalse(answer.has("error"))
    }

    @Test
    fun `a custom method's result may be any JSON value, and one that is not JSON is an error`() {
        val array = RequestAnswers.customMethodInvoked("1", "[1,2]", null).data()
        val text = RequestAnswers.customMethodInvoked("2", "\"ok\"", null).data()
        val number = RequestAnswers.customMethodInvoked("3", "42", null).data()

        assertEquals(2, array.getJSONArray("result").length())
        assertEquals("ok", text.getString("result"))
        assertEquals(42, number.getInt("result"))
        for (json in listOf("not json {", "{\"a\":1} trailing", "")) {
            val answer = RequestAnswers.customMethodInvoked("4", json, null).data()
            assertEquals(json, "INVALID_RESULT", answer.optString("error"))
            assertFalse(json, answer.has("result"))
        }
    }

    @Test
    fun `the user's answers carry the documented status`() {
        assertEquals("{\"status\":\"cancelled\"}", RequestAnswers.writeAccessRequested(allowed = false).json)
        assertEquals("{\"status\":\"allowed\"}", RequestAnswers.writeAccessRequested(allowed = true).json)
        assertEquals("{\"status\":\"sent\"}", RequestAnswers.phoneRequested(sent = true).json)
        assertEquals("null", RequestAnswers.preparedMessageSent().json)
        assertEquals("{\"error\":\"USER_DECLINED\"}", RequestAnswers.preparedMessageFailed("USER_DECLINED").json)
    }

    @Test
    fun `the theme carries the documented 15 colors as hex without alpha`() {
        val theme = MiniAppTheme(0xFF102030.toInt(), 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 0xFFFFFFFF.toInt())

        val params = PageAnswers.themeChanged(theme).data().getJSONObject("theme_params")

        val keys = params.keys().asSequence().toSet()
        assertEquals(THEME_KEYS, keys)
        assertEquals("#102030", params.getString("bg_color"))
        assertEquals("#ffffff", params.getString("button_text_color"))
        assertEquals("#000002", params.getString("secondary_bg_color"))
    }

    @Test
    fun `answers are equal by event and data, and never print their data`() {
        assertEquals(PageAnswers.popupClosed("a"), PageAnswers.popupClosed("a"))
        assertEquals("MiniAppAnswer(phone_requested)", RequestAnswers.phoneRequested(sent = true).toString())
    }

    private companion object {
        /** https://core.telegram.org/bots/webapps#themeparams */
        val THEME_KEYS =
            setOf(
                "bg_color",
                "text_color",
                "hint_color",
                "link_color",
                "button_color",
                "button_text_color",
                "secondary_bg_color",
                "header_bg_color",
                "bottom_bar_bg_color",
                "accent_text_color",
                "section_bg_color",
                "section_header_text_color",
                "section_separator_color",
                "subtitle_text_color",
                "destructive_text_color",
            )
    }
}
