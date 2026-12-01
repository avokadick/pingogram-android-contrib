package dev.kyralabs.pingogram.push

/**
 * The push server behind a UnifiedPush address (`docs/adr/0043-unifiedpush-for-foss.md`): the test push is posted to it
 * as Telegram posts its pushes. [HttpsPushServer] is the app's only call to a server that isn't Telegram's.
 */
internal fun interface PushServer {
    /** Posts [body], an `aes128gcm` Web Push message, to [endpoint]; null when no answer came (offline, timeout). */
    suspend fun post(
        endpoint: String,
        body: ByteArray,
    ): Answer?

    /** The server's answer: its status [code], its `Retry-After` header and the start of its body. */
    data class Answer(
        val code: Int,
        val retryAfter: String? = null,
        val body: String = "",
    )
}
