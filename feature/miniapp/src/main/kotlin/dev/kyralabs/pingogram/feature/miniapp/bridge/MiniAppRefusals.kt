package dev.kyralabs.pingogram.feature.miniapp.bridge

import org.json.JSONObject

/**
 * What Mini Apps never get (`docs/adr/0044-mini-apps.md` point 6): payments, clipboard reads, biometry, device and
 * secure storage, sensors, home screen shortcuts, emoji status, story sharing and the rest Pingogram does not offer.
 * Each refused request gets its documented failure answer, so a page never waits for one that does not come.
 */
object MiniAppRefusals {
    /** Whether [eventType] is a request Pingogram refuses. */
    operator fun contains(eventType: String) = eventType in ANSWERS

    /**
     * The documented answer to refused request [eventType] sent with [data], or null where none is documented.
     * Throws `JSONException` when [data] lacks the request's id.
     */
    fun answer(
        eventType: String,
        data: JSONObject,
    ): MiniAppAnswer? = ANSWERS[eventType]?.invoke(data)

    /** An invoice is always closed unpaid: Pingogram takes no payments. */
    fun invoiceCancelled(slug: String) = MiniAppAnswer("invoice_closed", mapOf("slug" to slug, "status" to "cancelled"))

    /** No location: the answer to both requests until the user allows it (ADR 0006, platform location). */
    fun locationUnavailable(request: Boolean) =
        MiniAppAnswer(if (request) "location_requested" else "location_checked", mapOf("available" to false))
}

private val ANSWERS: Map<String, (JSONObject) -> MiniAppAnswer?> =
    buildMap {
        fun refuse(
            eventType: String,
            answer: String?,
            fields: (JSONObject) -> Map<String, Any?> = { emptyMap() },
        ) = put(eventType) { data: JSONObject -> answer?.let { MiniAppAnswer(it, fields(data)) } }

        fun requestId(data: JSONObject) = data.getString("req_id")

        refuse("web_app_read_text_from_clipboard", "clipboard_text_received") { mapOf("req_id" to requestId(it)) }
        refuse("web_app_request_chat", "requested_chat_failed") { mapOf("req_id" to requestId(it)) }
        put("web_app_open_scan_qr_popup") { MiniAppAnswer("scan_qr_popup_closed") }
        refuse("web_app_request_file_download", "file_download_requested") { mapOf("status" to "cancelled") }
        for (sensor in listOf("accelerometer", "gyroscope", "device_orientation")) {
            refuse("web_app_start_$sensor", "${sensor}_failed") { mapOf("error" to UNSUPPORTED) }
            refuse("web_app_stop_$sensor", answer = null)
        }
        refuse("web_app_add_to_home_screen", "home_screen_failed") { mapOf("error" to UNSUPPORTED) }
        refuse("web_app_check_home_screen", "home_screen_checked") { mapOf("status" to "unsupported") }
        refuse("web_app_set_emoji_status", "emoji_status_failed") { mapOf("error" to UNSUPPORTED) }
        refuse("web_app_request_emoji_status_access", "emoji_status_access_requested") {
            mapOf("status" to "cancelled")
        }
        refuse("web_app_biometry_get_info", "biometry_info_received") { mapOf("available" to false) }
        refuse("web_app_biometry_request_access", "biometry_info_received") { mapOf("available" to false) }
        refuse("web_app_biometry_update_token", "biometry_token_updated") { mapOf("status" to "failed") }
        refuse("web_app_biometry_request_auth", "biometry_auth_requested") { mapOf("status" to "failed") }
        for (storage in listOf("device_storage", "secure_storage")) {
            val restore = "restore_key".takeIf { storage == "secure_storage" }
            val requests = listOf("save_key", "get_key", "clear") + listOfNotNull(restore)
            for (request in requests) {
                refuse("web_app_${storage}_$request", "${storage}_failed") {
                    mapOf("req_id" to requestId(it), "error" to UNSUPPORTED)
                }
            }
        }
        // No answer is documented for these.
        listOf("web_app_share_to_story", "web_app_close_scan_qr_popup", "web_app_biometry_open_settings").forEach {
            refuse(it, answer = null)
        }
    }
