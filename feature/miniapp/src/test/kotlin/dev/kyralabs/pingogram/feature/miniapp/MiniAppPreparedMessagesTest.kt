package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.core.navigation.PreparedMessageResult
import dev.kyralabs.pingogram.core.navigation.PreparedMessageRoute
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppEvent
import dev.kyralabs.pingogram.feature.miniapp.bridge.RequestAnswers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A page's prepared messages (`docs/adr/0044-mini-apps.md` point 6): the sheet opens above the Mini App, one at a
 * time, and how it ended answers the page: sent, `USER_DECLINED`, or an error with a snackbar saying why, a message
 * Pingogram cannot show yet included (Robolectric for `org.json`).
 */
@RunWith(RobolectricTestRunner::class)
class MiniAppPreparedMessagesTest {
    private val effects = mutableListOf<MiniAppEffect>()
    private val prepared = MiniAppPreparedMessages(MiniAppRoute(BOT, CHAT, MiniAppSource.Button.name)) { effects += it }

    private fun share(id: String = "msg-1") = prepared.handle(MiniAppEvent.SendPreparedMessage(id))

    private fun failed(error: String) = MiniAppEffect.Answer(RequestAnswers.preparedMessageFailed(error))

    @Test
    fun `the page's request opens the sheet for its bot's message, one at a time`() {
        assertTrue(share("msg-1"))
        assertTrue(share("msg-2"))

        assertEquals(listOf(MiniAppEffect.OpenPreparedMessage(PreparedMessageRoute(BOT, "msg-1"))), effects)
        assertFalse(prepared.handle(MiniAppEvent.RequestPhone))
    }

    @Test
    fun `a message sent answers the page sent, and the page may share again`() {
        share()
        prepared.ended(PreparedMessageResult.Sent)
        share("msg-2")

        assertEquals(MiniAppEffect.Answer(RequestAnswers.preparedMessageSent()), effects[1])
        assertEquals(MiniAppEffect.OpenPreparedMessage(PreparedMessageRoute(BOT, "msg-2")), effects[2])
    }

    @Test
    fun `dismissing the sheet answers the page that the user declined, with no snackbar`() {
        share()
        prepared.ended(PreparedMessageResult.Cancelled)

        assertEquals(listOf(failed("USER_DECLINED")), effects.drop(1))
    }

    @Test
    fun `a message Pingogram cannot show yet answers an error and shows a snackbar saying so`() {
        share()
        prepared.ended(PreparedMessageResult.Unsupported)

        assertEquals(listOf(failed("MESSAGE_SEND_FAILED"), MiniAppEffect.PreparedMessageUnsupported), effects.drop(1))
    }

    @Test
    fun `a failure answers Telegram's text, or a send failure without one, and shows its reason`() {
        share()
        prepared.ended(PreparedMessageResult.Failed("Something went wrong", "CHAT_SEND_INLINE_FORBIDDEN"))
        share()
        prepared.ended(PreparedMessageResult.Failed("No connection", null))

        assertEquals(
            listOf(
                failed("CHAT_SEND_INLINE_FORBIDDEN"),
                MiniAppEffect.PreparedMessageFailed("Something went wrong"),
                failed("MESSAGE_SEND_FAILED"),
                MiniAppEffect.PreparedMessageFailed("No connection"),
            ),
            effects.filterNot { it is MiniAppEffect.OpenPreparedMessage },
        )
    }

    @Test
    fun `a result with no sheet open answers nothing`() {
        prepared.ended(PreparedMessageResult.Sent)

        assertTrue(effects.isEmpty())
    }

    private companion object {
        const val BOT = 20L
        const val CHAT = 10L
    }
}
