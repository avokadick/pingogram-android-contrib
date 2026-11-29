package dev.kyralabs.pingogram.feature.miniapp.bridge

import org.json.JSONObject

/**
 * An event the app sends a Mini App's page (`window.Telegram.WebView.receiveEvent`,
 * https://core.telegram.org/api/web-events): [eventType] with [data], a JSON object, or none.
 */
class MiniAppAnswer private constructor(
    val eventType: String,
    private val data: JSONObject?,
) {
    /** The JSON the page receives: the object, or `null`. */
    val json: String get() = data?.toString() ?: "null"

    /** The script that hands it to the page, every value escaped as JSON. */
    fun script(): String = "window.Telegram.WebView.receiveEvent(${JSONObject.quote(eventType)}, $json);"

    override fun equals(other: Any?) = other is MiniAppAnswer && other.eventType == eventType && other.json == json

    override fun hashCode() = 31 * eventType.hashCode() + json.hashCode()

    // The data may carry what the user typed into the page.
    override fun toString() = "MiniAppAnswer($eventType)"

    companion object {
        private fun of(
            eventType: String,
            vararg fields: Pair<String, Any?>,
        ) = MiniAppAnswer(eventType, JSONObject().apply { fields.forEach { (key, value) -> put(key, value) } })

        private fun empty(eventType: String) = MiniAppAnswer(eventType, null)

        fun mainButtonPressed() = empty("main_button_pressed")

        fun secondaryButtonPressed() = empty("secondary_button_pressed")

        fun backButtonPressed() = empty("back_button_pressed")

        fun settingsButtonPressed() = empty("settings_button_pressed")

        fun visibilityChanged(isVisible: Boolean) = of("visibility_changed", "is_visible" to isVisible)

        /** The [height] the page can draw in, in CSS pixels, without the bottom bar. */
        fun viewportChanged(
            height: Int,
            isStateStable: Boolean,
            isExpanded: Boolean = true,
        ) = of("viewport_changed", "height" to height, "is_state_stable" to isStateStable, "is_expanded" to isExpanded)

        fun safeAreaChanged(insets: MiniAppInsets) = insets("safe_area_changed", insets)

        fun contentSafeAreaChanged(insets: MiniAppInsets) = insets("content_safe_area_changed", insets)

        private fun insets(
            eventType: String,
            insets: MiniAppInsets,
        ) = with(insets) { of(eventType, "top" to top, "bottom" to bottom, "left" to left, "right" to right) }

        /** The button pressed, by its id; null when the popup was dismissed. */
        fun popupClosed(buttonId: String?) = of("popup_closed", "button_id" to buttonId)

        fun fullscreenChanged(isFullscreen: Boolean) = of("fullscreen_changed", "is_fullscreen" to isFullscreen)

        fun fullscreenFailed(alreadyFullscreen: Boolean) =
            of("fullscreen_failed", "error" to if (alreadyFullscreen) "ALREADY_FULLSCREEN" else "UNSUPPORTED")

        fun writeAccessRequested(allowed: Boolean) =
            of("write_access_requested", "status" to if (allowed) "allowed" else "cancelled")

        fun phoneRequested(sent: Boolean) = of("phone_requested", "status" to if (sent) "sent" else "cancelled")

        /** Telegram's [result] (JSON) of custom method [requestId], or its [error]. */
        fun customMethodInvoked(
            requestId: String,
            result: String?,
            error: String?,
        ) = of(
            "custom_method_invoked",
            "req_id" to requestId,
            "result" to result?.let { JSONObject(it) },
            "error" to error,
        )

        fun preparedMessageSent() = empty("prepared_message_sent")

        /** [error] is `USER_DECLINED`, `MESSAGE_SEND_FAILED` or Telegram's error text. */
        fun preparedMessageFailed(error: String) = of("prepared_message_failed", "error" to error)

        /** Payments are refused (`docs/adr/0044-mini-apps.md` point 6): the invoice is always closed unpaid. */
        fun invoiceCancelled(slug: String) = of("invoice_closed", "slug" to slug, "status" to "cancelled")

        /** No location: the answer to both requests until the user allows it (ADR 0006, ADR 0044 point 6). */
        fun locationUnavailable(request: Boolean) =
            of(if (request) "location_requested" else "location_checked", "available" to false)

        /** A clipboard read, always without text: Mini Apps never read the clipboard (ADR 0044 point 6). */
        fun clipboardEmpty(requestId: String) = of("clipboard_text_received", "req_id" to requestId)

        fun scanQrPopupClosed() = empty("scan_qr_popup_closed")

        fun fileDownloadCancelled() = of("file_download_requested", "status" to "cancelled")

        fun requestedChatFailed(requestId: String) = of("requested_chat_failed", "req_id" to requestId)

        /** `…_failed` with `error: UNSUPPORTED` for the sensors, `home_screen_failed`, `emoji_status_failed`. */
        fun unsupported(failedEvent: String) = of(failedEvent, "error" to UNSUPPORTED)

        /** Device and secure storage's failure, with the request's id. */
        fun storageUnsupported(
            failedEvent: String,
            requestId: String,
        ) = of(failedEvent, "req_id" to requestId, "error" to UNSUPPORTED)

        fun homeScreenUnsupported() = of("home_screen_checked", "status" to "unsupported")

        fun biometryUnavailable() = of("biometry_info_received", "available" to false)

        fun biometryTokenFailed() = of("biometry_token_updated", "status" to "failed")

        fun biometryAuthFailed() = of("biometry_auth_requested", "status" to "failed")

        fun emojiStatusAccessCancelled() = of("emoji_status_access_requested", "status" to "cancelled")

        private const val UNSUPPORTED = "UNSUPPORTED"
    }
}
