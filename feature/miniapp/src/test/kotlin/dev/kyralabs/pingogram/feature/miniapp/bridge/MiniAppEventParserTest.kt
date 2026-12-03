package dev.kyralabs.pingogram.feature.miniapp.bridge

import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * [MiniAppEventParser] against the payloads of https://core.telegram.org/api/web-events: each supported event, the
 * documented answers of refused ones, and what a page may send wrong (Robolectric for `org.json`).
 */
@RunWith(RobolectricTestRunner::class)
class MiniAppEventParserTest {
    private fun parse(
        type: String,
        data: String? = null,
    ) = MiniAppEventParser.parse(type, data)

    @Test
    fun `events without data parse from null, nothing or an empty object`() {
        assertEquals(MiniAppEvent.Close, parse("web_app_close", "{\"return_back\":true}"))
        assertEquals(MiniAppEvent.Ready, parse("web_app_ready", "null"))
        assertEquals(MiniAppEvent.Expand, parse("web_app_expand", ""))
        assertEquals(MiniAppEvent.Request(Requested.Viewport), parse("web_app_request_viewport"))
        assertEquals(MiniAppEvent.Request(Requested.ContentSafeArea), parse("web_app_request_content_safe_area", "{}"))
        assertEquals(MiniAppEvent.Fullscreen(isFullscreen = false), parse("web_app_exit_fullscreen"))
    }

    @Test
    fun `the main button takes the documented defaults and colors`() {
        val event = parse("web_app_setup_main_button", "{\"is_visible\":true,\"text\":\" Pay \",\"color\":\"#2481cc\"}")

        val button = MiniAppButton(true, true, "Pay", 0x2481CC, null, isProgressVisible = false, hasShineEffect = false)
        assertEquals(MiniAppEvent.SetupMainButton(button), event)
    }

    @Test
    fun `the secondary button is on the left unless placed`() {
        val left = parse("web_app_setup_secondary_button", "{\"text\":\"Later\"}") as MiniAppEvent.SetupSecondaryButton
        val top = parse("web_app_setup_secondary_button", "{\"position\":\"top\"}") as MiniAppEvent.SetupSecondaryButton

        assertEquals(SecondaryButtonPosition.Left, left.position)
        assertEquals(SecondaryButtonPosition.Top, top.position)
    }

    @Test
    fun `a popup keeps its buttons in order, the app naming ok, close and cancel`() {
        val data =
            """{"title":"Delete?","message":"For good","buttons":[{"id":"d","type":"destructive","text":"Delete"},""" +
                """{"id":"c","type":"cancel"}]}"""

        val popup =
            MiniAppPopup(
                "Delete?",
                "For good",
                persistentListOf(
                    PopupButton("d", PopupButtonType.Destructive, "Delete"),
                    PopupButton("c", PopupButtonType.Cancel, null),
                ),
            )
        assertEquals(MiniAppEvent.OpenPopup(popup), parse("web_app_open_popup", data))
    }

    @Test
    fun `a popup without a message, without buttons, with four or with an unnamed default button is ignored`() {
        val ok = """{"id":"a","type":"ok"}"""
        assertNull(parse("web_app_open_popup", """{"message":"","buttons":[$ok]}"""))
        assertNull(parse("web_app_open_popup", """{"message":"Hi","buttons":[]}"""))
        assertNull(parse("web_app_open_popup", """{"message":"Hi","buttons":[$ok,$ok,$ok,$ok]}"""))
        assertNull(parse("web_app_open_popup", """{"message":"Hi","buttons":[{"id":"a","type":"default"}]}"""))
        assertNull(parse("web_app_open_popup", """{"message":"Hi","buttons":[{"id":"a","type":"blink","text":"x"}]}"""))
    }

    @Test
    fun `colors are the page's hex or the theme's it names`() {
        assertEquals(
            MiniAppEvent.SetColor(ColorArea.Header, PageColor.ThemeSecondaryBackground),
            parse("web_app_set_header_color", "{\"color_key\":\"secondary_bg_color\"}"),
        )
        assertEquals(
            MiniAppEvent.SetColor(ColorArea.Background, PageColor.Rgb(0xFFAA00)),
            parse("web_app_set_background_color", "{\"color\":\"#fa0\"}"),
        )
        assertNull(parse("web_app_set_bottom_bar_color", "{\"color\":\"red\"}"))
        assertNull(parse("web_app_set_bottom_bar_color", "{\"color\":\"#12345g\"}"))
    }

    @Test
    fun `haptics name their style or type`() {
        assertEquals(
            MiniAppEvent.Haptic(HapticFeedback.Impact(HapticFeedback.ImpactStyle.Rigid)),
            parse("web_app_trigger_haptic_feedback", "{\"type\":\"impact\",\"impact_style\":\"rigid\"}"),
        )
        assertEquals(
            MiniAppEvent.Haptic(HapticFeedback.SelectionChange),
            parse("web_app_trigger_haptic_feedback", "{\"type\":\"selection_change\"}"),
        )
        assertNull(parse("web_app_trigger_haptic_feedback", "{\"type\":\"notification\"}"))
    }

    @Test
    fun `requests that act for the user parse to wait for the user's tap`() {
        assertEquals(MiniAppEvent.SendData("{}"), parse("web_app_data_send", "{\"data\":\"{}\"}"))
        assertEquals(
            MiniAppEvent.SwitchInlineQuery("cats", setOf(InlineQueryChatType.Users, InlineQueryChatType.Groups)),
            parse("web_app_switch_inline_query", """{"query":"cats","chat_types":["users","groups","planets"]}"""),
        )
        assertEquals(
            MiniAppEvent.InvokeCustomMethod("1", "getScore", "{\"level\":2}"),
            parse("web_app_invoke_custom_method", """{"req_id":"1","method":"getScore","params":{"level":2}}"""),
        )
        assertEquals(
            MiniAppEvent.OpenTelegramLink("/bot?start=1"),
            parse("web_app_open_tg_link", """{"path_full":"/bot?start=1"}"""),
        )
        val link = parse("web_app_open_link", """{"url":"https://example.org","try_instant_view":true}""")
        assertEquals(MiniAppEvent.OpenLink("https://example.org"), link)
        assertEquals(MiniAppEvent.RequestWriteAccess, parse("web_app_request_write_access"))
        assertEquals(MiniAppEvent.SendPreparedMessage("p1"), parse("web_app_send_prepared_message", """{"id":"p1"}"""))
    }

    @Test
    fun `what acts for the user never prints what the page gave it`() {
        assertEquals("SendData(…)", MiniAppEvent.SendData("secret").toString())
        assertEquals("OpenLink(…)", MiniAppEvent.OpenLink("https://example.org/?token=1").toString())
        val method = MiniAppEvent.InvokeCustomMethod("1", "getScore", "{\"key\":\"secret\"}")
        assertEquals("InvokeCustomMethod(1, getScore, …)", method.toString())
    }

    @Test
    fun `refused requests carry their documented answer, invoices and location wait for the screen`() {
        val clipboard = parse("web_app_read_text_from_clipboard", "{\"req_id\":\"r1\"}")
        val gyroscope = parse("web_app_start_gyroscope", "{\"refresh_rate\":100}")

        val empty = MiniAppAnswer("clipboard_text_received", mapOf("req_id" to "r1"))
        assertEquals(MiniAppEvent.Unsupported(empty), clipboard)
        assertEquals("gyroscope_failed", (gyroscope as MiniAppEvent.Unsupported).answer?.eventType)
        assertEquals(MiniAppEvent.Unsupported(null), parse("web_app_share_to_story", """{"media_url":"https://a"}"""))
        assertEquals(MiniAppEvent.OpenInvoice("abc"), parse("web_app_open_invoice", "{\"slug\":\"abc\"}"))
        assertEquals(MiniAppEvent.Location(request = true), parse("web_app_request_location"))
        assertEquals(MiniAppEvent.OpenLocationSettings, parse("web_app_open_location_settings"))
    }

    @Test
    fun `unknown events, malformed JSON and missing fields are ignored`() {
        assertNull(parse("web_app_teleport", "{}"))
        assertNull(parse("payment_form_submit", "{}"))
        assertNull(parse("web_app_setup_back_button", "{\"is_visible\":"))
        assertNull(parse("web_app_open_popup", "[1,2]"))
        assertNull(parse("web_app_setup_back_button", "{}"))
        assertNull(parse("web_app_read_text_from_clipboard", "{}"))
        assertNull(parse("web_app_open_link", "{\"url\":"))
        assertNull(parse("web_app_data_send", "{}"))
    }
}
