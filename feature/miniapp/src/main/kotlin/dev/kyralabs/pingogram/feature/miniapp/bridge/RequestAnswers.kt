package dev.kyralabs.pingogram.feature.miniapp.bridge

import org.json.JSONObject

/** The answers to what a page asks of the user, each given only after the user's tap in Pingogram's own dialog. */
object RequestAnswers {
    fun writeAccessRequested(allowed: Boolean) =
        MiniAppAnswer("write_access_requested", mapOf("status" to if (allowed) "allowed" else "cancelled"))

    fun phoneRequested(sent: Boolean) =
        MiniAppAnswer("phone_requested", mapOf("status" to if (sent) "sent" else "cancelled"))

    /** Telegram's [result] (JSON) of custom method [requestId], or its [error]. */
    fun customMethodInvoked(
        requestId: String,
        result: String?,
        error: String?,
    ) = MiniAppAnswer(
        "custom_method_invoked",
        mapOf("req_id" to requestId, "result" to result?.let(::JSONObject), "error" to error),
    )

    fun preparedMessageSent() = MiniAppAnswer("prepared_message_sent")

    /** [error] is `USER_DECLINED`, `MESSAGE_SEND_FAILED` or Telegram's error text. */
    fun preparedMessageFailed(error: String) = MiniAppAnswer("prepared_message_failed", mapOf("error" to error))
}
