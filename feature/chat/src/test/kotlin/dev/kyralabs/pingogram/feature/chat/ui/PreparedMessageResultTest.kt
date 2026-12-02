package dev.kyralabs.pingogram.feature.chat.ui

import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.navigation.PreparedMessageResult
import dev.kyralabs.pingogram.feature.chat.ui.bots.PreparedMessageClose
import dev.kyralabs.pingogram.feature.chat.ui.bots.toResult
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * What the prepared message's sheet hands to the Mini App beneath it (`docs/adr/0044-mini-apps.md` point 6): how it
 * ended, a failure's reason in words and Telegram's own text, through the Mini App destination's saved state.
 */
class PreparedMessageResultTest {
    private fun notice(error: DomainError) = "notice of $error"

    @Test
    fun `each way the sheet ends becomes the Mini App's result`() {
        assertEquals(PreparedMessageResult.Sent, PreparedMessageClose.Sent.toResult(::notice))
        assertEquals(PreparedMessageResult.Cancelled, PreparedMessageClose.Cancelled.toResult(::notice))
        assertEquals(PreparedMessageResult.Unsupported, PreparedMessageClose.Unsupported.toResult(::notice))
    }

    @Test
    fun `a failure carries its reason in words, and Telegram's text where it gave one`() {
        val unknown = DomainError.Unknown(400, "CHAT_SEND_INLINE_FORBIDDEN")

        assertEquals(
            PreparedMessageResult.Failed("notice of $unknown", "CHAT_SEND_INLINE_FORBIDDEN"),
            PreparedMessageClose.Failed(unknown).toResult(::notice),
        )
        assertEquals(
            PreparedMessageResult.Failed("notice of ${DomainError.Network}", null),
            PreparedMessageClose.Failed(DomainError.Network).toResult(::notice),
        )
    }

    @Test
    fun `every result survives the saved state, and anything else reads as none`() {
        val results =
            listOf(
                PreparedMessageResult.Sent,
                PreparedMessageResult.Cancelled,
                PreparedMessageResult.Unsupported,
                PreparedMessageResult.Failed("No connection", null),
                PreparedMessageResult.Failed("Something went wrong", "MESSAGE_ID_INVALID"),
            )

        assertEquals(results, results.map { PreparedMessageResult.fromSaved(it.toSaved()) })
        assertNull(PreparedMessageResult.fromSaved(null))
        assertNull(PreparedMessageResult.fromSaved(arrayOf("failed")))
        assertNull(PreparedMessageResult.fromSaved(arrayOf("later")))
    }
}
