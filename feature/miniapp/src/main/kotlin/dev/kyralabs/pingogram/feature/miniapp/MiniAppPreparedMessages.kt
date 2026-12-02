package dev.kyralabs.pingogram.feature.miniapp

import androidx.lifecycle.SavedStateHandle
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.core.navigation.PreparedMessageResult
import dev.kyralabs.pingogram.core.navigation.PreparedMessageRoute
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppEvent
import dev.kyralabs.pingogram.feature.miniapp.bridge.RequestAnswers

/**
 * A page's prepared messages (`web_app_send_prepared_message`, `docs/adr/0044-mini-apps.md` point 6): the sheet that
 * previews the message and lists the chats it may go to opens above the Mini App
 * ([MiniAppEffect.OpenPreparedMessage]), one at a time, and how it ended ([ended]) answers the page:
 *
 * - **Sent**: `prepared_message_sent`.
 * - **Dismissed**: `prepared_message_failed` with `USER_DECLINED`.
 * - **A message Pingogram cannot show yet**: `MESSAGE_SEND_FAILED`, and a snackbar says so
 *   ([MiniAppEffect.PreparedMessageUnsupported]), as nothing happened that the user could see.
 * - **Reading or sending it failed**: Telegram's own error text, or `MESSAGE_SEND_FAILED` without one, and the
 *   reason's snackbar ([MiniAppEffect.PreparedMessageFailed]).
 *
 * While the sheet shows, the page's further requests do nothing; a result with no sheet open (the Mini App recreated
 * after process death, its page loaded again) answers nothing.
 */
internal class MiniAppPreparedMessages(
    private val route: MiniAppRoute,
    private val onEffect: (MiniAppEffect) -> Unit,
) {
    /** Whether the sheet shows for one of the page's requests. */
    private var open = false

    /** Handles [event] where it is a prepared message; false for any other. */
    fun handle(event: MiniAppEvent): Boolean {
        if (event !is MiniAppEvent.SendPreparedMessage) return false
        if (!open) {
            open = true
            onEffect(MiniAppEffect.OpenPreparedMessage(PreparedMessageRoute(route.botUserId, event.id)))
        }
        return true
    }

    /** Answers the page as [result], how the sheet ended, says. */
    fun ended(result: PreparedMessageResult) {
        if (!open) return
        open = false
        when (result) {
            PreparedMessageResult.Sent -> {
                onEffect(MiniAppEffect.Answer(RequestAnswers.preparedMessageSent()))
            }

            PreparedMessageResult.Cancelled -> {
                failed(USER_DECLINED)
            }

            PreparedMessageResult.Unsupported -> {
                failed(SEND_FAILED)
                onEffect(MiniAppEffect.PreparedMessageUnsupported)
            }

            is PreparedMessageResult.Failed -> {
                failed(result.telegramError ?: SEND_FAILED)
                onEffect(MiniAppEffect.PreparedMessageFailed(result.notice))
            }
        }
    }

    /** Takes each result the app leaves in [saved], the Mini App destination's, so that it answers the page once. */
    suspend fun takeResults(saved: SavedStateHandle) {
        saved.getStateFlow<Array<String>?>(PreparedMessageResult.KEY, null).collect { stored ->
            val result = PreparedMessageResult.fromSaved(stored) ?: return@collect
            saved.remove<Array<String>>(PreparedMessageResult.KEY)
            ended(result)
        }
    }

    private fun failed(error: String) = onEffect(MiniAppEffect.Answer(RequestAnswers.preparedMessageFailed(error)))

    private companion object {
        const val USER_DECLINED = "USER_DECLINED"
        const val SEND_FAILED = "MESSAGE_SEND_FAILED"
    }
}
