package dev.kyralabs.pingogram.feature.miniapp.bridge

import org.json.JSONException
import org.json.JSONTokener

/** The answers to what a page asks of the user, each given only after the user's tap in Pingogram's own dialog. */
object RequestAnswers {
    fun writeAccessRequested(allowed: Boolean) =
        MiniAppAnswer("write_access_requested", mapOf("status" to if (allowed) "allowed" else "cancelled"))

    fun phoneRequested(sent: Boolean) =
        MiniAppAnswer("phone_requested", mapOf("status" to if (sent) "sent" else "cancelled"))

    /**
     * Telegram's [result] of custom method [requestId], any JSON value the bot answered (an object, an array, a string
     * or a number), or its [error]; a result that is not JSON is that error.
     */
    fun customMethodInvoked(
        requestId: String,
        result: String?,
        error: String?,
    ): MiniAppAnswer {
        val value = result?.let(::jsonValue)
        val failure = error ?: INVALID_RESULT.takeIf { result != null && value == null }
        return MiniAppAnswer(
            "custom_method_invoked",
            mapOf("req_id" to requestId, "result" to value.takeIf { failure == null }, "error" to failure),
        )
    }

    fun preparedMessageSent() = MiniAppAnswer("prepared_message_sent")

    /** [error] is `USER_DECLINED`, `MESSAGE_SEND_FAILED` or Telegram's error text. */
    fun preparedMessageFailed(error: String) = MiniAppAnswer("prepared_message_failed", mapOf("error" to error))
}

/**
 * [json] as one JSON value; null where it is not JSON. Android's tokener takes an unquoted word as a string, so a
 * string must be quoted, and nothing may follow the value.
 */
private fun jsonValue(json: String): Any? =
    try {
        val tokener = JSONTokener(json)
        val value = tokener.nextValue()
        val quoted = value !is String || json.trimStart().startsWith('"')
        value.takeIf { quoted && tokener.nextClean() == END }
    } catch (_: JSONException) {
        null
    }

private const val END = '\u0000'

private const val INVALID_RESULT = "INVALID_RESULT"
