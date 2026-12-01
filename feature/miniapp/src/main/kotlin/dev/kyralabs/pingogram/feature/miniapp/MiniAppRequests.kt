package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.repository.MiniAppRepository
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppEvent
import dev.kyralabs.pingogram.feature.miniapp.bridge.RequestAnswers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What a page asks of its bot through Telegram (`docs/adr/0044-mini-apps.md` point 6):
 *
 * - **Data** (`web_app_data_send`): only a reply keyboard button's Mini App answers, once, with the button's text
 *   ([MiniAppRoute.buttonText], `sendWebAppData`), which Telegram shows in the chat as a service message; then it
 *   closes ([onClose]). Any other Mini App has no answer to send, and a second one is not sent. A failure is a
 *   snackbar, the Mini App staying open.
 * - **Custom methods** (`web_app_invoke_custom_method`): the bot's own calls to its backend through Telegram
 *   (`sendWebAppCustomRequest`), answered with the backend's result or the error.
 */
internal class MiniAppRequests(
    private val route: MiniAppRoute,
    private val source: MiniAppSource,
    private val repository: MiniAppRepository,
    private val scope: CoroutineScope,
    private val onEffect: (MiniAppEffect) -> Unit,
    private val onClose: () -> Unit,
) {
    /** Whether the data is on its way or sent: a keyboard button's Mini App answers once. */
    private var sendingData = false

    /** Handles [event] where it is one of these requests; false for any other. */
    fun handle(event: MiniAppEvent): Boolean =
        when (event) {
            is MiniAppEvent.SendData -> {
                sendData(event.data)
                true
            }

            is MiniAppEvent.InvokeCustomMethod -> {
                invoke(event)
                true
            }

            else -> {
                false
            }
        }

    private fun sendData(data: String) {
        if (source != MiniAppSource.Keyboard || route.buttonText.isEmpty() || sendingData) return
        sendingData = true
        scope.launch {
            when (val sent = repository.sendData(route.botUserId, route.buttonText, data)) {
                is Outcome.Success -> {
                    onClose()
                }

                is Outcome.Failure -> {
                    sendingData = false
                    onEffect(MiniAppEffect.Failed(sent.error))
                }
            }
        }
    }

    private fun invoke(event: MiniAppEvent.InvokeCustomMethod) {
        scope.launch {
            val answer =
                when (val result = repository.customRequest(route.botUserId, event.method, event.params)) {
                    is Outcome.Success -> RequestAnswers.customMethodInvoked(event.requestId, result.value, null)
                    is Outcome.Failure -> RequestAnswers.customMethodInvoked(event.requestId, null, result.error.text())
                }
            onEffect(MiniAppEffect.Answer(answer))
        }
    }
}

/** What the page hears of [this]: Telegram's own error text where there is one. */
private fun DomainError.text(): String =
    when (this) {
        is DomainError.Unknown -> message
        is DomainError.FloodWait -> "FLOOD_WAIT_$seconds"
        else -> javaClass.simpleName.replace(Regex("(?<=[a-z])(?=[A-Z])"), "_").uppercase()
    }
