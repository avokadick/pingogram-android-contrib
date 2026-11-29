package dev.kyralabs.pingogram.feature.miniapp.bridge

import org.json.JSONException
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Every request `docs/adr/0044-mini-apps.md` point 6 refuses, answered as https://core.telegram.org/api/web-events
 * says (Robolectric for `org.json`).
 */
@RunWith(RobolectricTestRunner::class)
class MiniAppRefusalsTest {
    private fun answer(
        eventType: String,
        data: String = "{}",
    ) = MiniAppRefusals.answer(eventType, JSONObject(data))

    @Test
    fun `a clipboard read gets no text, under its request id`() {
        val answer = answer("web_app_read_text_from_clipboard", "{\"req_id\":\"r1\"}")

        assertEquals("clipboard_text_received", answer?.eventType)
        assertEquals("{\"req_id\":\"r1\"}", answer?.json)
    }

    @Test
    fun `storage fails for every request with its id`() {
        val requests =
            mapOf(
                "web_app_device_storage_get_key" to "device_storage_failed",
                "web_app_secure_storage_restore_key" to "secure_storage_failed",
            )
        for ((eventType, failed) in requests) {
            val answer = answer(eventType, "{\"req_id\":\"r2\",\"key\":\"k\"}")

            assertEquals(failed, answer?.eventType)
            assertEquals("{\"req_id\":\"r2\",\"error\":\"UNSUPPORTED\"}", answer?.json)
        }
        assertFalse("web_app_device_storage_restore_key" in MiniAppRefusals)
    }

    @Test
    fun `a request without its id is malformed`() {
        val missing = runCatching { answer("web_app_secure_storage_save_key") }.exceptionOrNull()

        assertTrue(missing is JSONException)
    }

    @Test
    fun `biometry, sensors, shortcuts and emoji status are unavailable`() {
        assertEquals("{\"available\":false}", answer("web_app_biometry_request_access")?.json)
        assertEquals("{\"status\":\"failed\"}", answer("web_app_biometry_request_auth")?.json)
        assertEquals("biometry_token_updated", answer("web_app_biometry_update_token")?.eventType)
        assertEquals("gyroscope_failed", answer("web_app_start_gyroscope")?.eventType)
        assertEquals("{\"error\":\"UNSUPPORTED\"}", answer("web_app_add_to_home_screen")?.json)
        assertEquals("{\"status\":\"unsupported\"}", answer("web_app_check_home_screen")?.json)
        assertEquals("emoji_status_failed", answer("web_app_set_emoji_status")?.eventType)
        assertEquals("{\"status\":\"cancelled\"}", answer("web_app_request_emoji_status_access")?.json)
        assertEquals("{\"status\":\"cancelled\"}", answer("web_app_request_file_download")?.json)
        assertEquals("null", answer("web_app_open_scan_qr_popup")?.json)
    }

    @Test
    fun `refused requests without a documented answer get none`() {
        val unanswered = listOf("web_app_share_to_story", "web_app_stop_accelerometer", "web_app_close_scan_qr_popup")
        for (eventType in unanswered) {
            assertTrue(eventType in MiniAppRefusals)
            assertNull(answer(eventType))
        }
    }

    @Test
    fun `what Pingogram offers is not refused`() {
        assertFalse("web_app_open_popup" in MiniAppRefusals)
        assertNull(answer("web_app_unknown_event"))
    }

    @Test
    fun `an invoice is always closed unpaid, and there is no location`() {
        assertEquals("{\"slug\":\"abc\",\"status\":\"cancelled\"}", MiniAppRefusals.invoiceCancelled("abc").json)
        assertEquals("invoice_closed", MiniAppRefusals.invoiceCancelled("abc").eventType)
        assertEquals("{\"available\":false}", MiniAppRefusals.locationUnavailable(request = true).json)
        assertEquals("location_requested", MiniAppRefusals.locationUnavailable(request = true).eventType)
        assertEquals("location_checked", MiniAppRefusals.locationUnavailable(request = false).eventType)
    }
}
