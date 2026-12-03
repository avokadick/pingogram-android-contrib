package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.MiniAppUserAction
import dev.kyralabs.pingogram.core.domain.repository.MiniAppRepository
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppAnswer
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
 * - **Write access** (`web_app_request_write_access`): where the bot can already send the user messages
 *   (`canBotSendMessages`), the page hears "allowed" at once. Otherwise, or where that check failed, the user is asked
 *   in Pingogram's own dialog ([questions]), and only "Allow" lets the bot write (`allowBotToSendMessages`); "Cancel"
 *   changes nothing.
 * - **The phone number** (`web_app_request_phone`): always asked; only "Share" sends the user's own contact into the
 *   bot's chat (`docs/adr/0044-mini-apps.md` point 6), "Cancel" sends nothing.
 *
 * While one is checked or asked, or another question shows, the page's further requests for the user are answered
 * cancelled at once.
 */
internal class MiniAppRequests(
    private val route: MiniAppRoute,
    private val repository: MiniAppRepository,
    private val scope: CoroutineScope,
    private val onEffect: (MiniAppEffect) -> Unit,
    private val onClose: () -> Unit,
    private val questions: MiniAppQuestions,
) {
    /** Whether the data is on its way or sent: a keyboard button's Mini App answers once. */
    private var sendingData = false

    /** What the user is being asked; null when nothing. */
    private var question: MiniAppQuestion? = null

    /** Whether the bot's write access is being checked, before the user may be asked. */
    private var checkingWriteAccess = false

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

            MiniAppEvent.RequestWriteAccess -> {
                forUser(RequestAnswers::writeAccessRequested, ::checkWriteAccess)
                true
            }

            MiniAppEvent.RequestPhone -> {
                forUser(RequestAnswers::phoneRequested) { ask(MiniAppQuestion.Phone) }
                true
            }

            else -> {
                false
            }
        }

    private fun sendData(data: String) {
        if (route.source != MiniAppRoute.SOURCE_KEYBOARD || route.buttonText.isEmpty() || sendingData) return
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

    /** The user answered the open question: "Allow" when [yes]. */
    fun answer(yes: Boolean) {
        val asked = question ?: return
        question = null
        questions.close(asked)
        when (asked) {
            MiniAppQuestion.WriteAccess -> {
                act(
                    yes,
                    MiniAppUserAction.AllowWriteAccess,
                    RequestAnswers::writeAccessRequested,
                )
            }

            MiniAppQuestion.Phone -> {
                act(yes, MiniAppUserAction.SharePhone, RequestAnswers::phoneRequested)
            }

            // MiniAppLocation asks this one, never these requests.
            MiniAppQuestion.Location -> {
                return
            }
        }
    }

    /**
     * Starts [request] for the user; while another is checked or asked, answers this one cancelled ([answer] false) at
     * once, so the page never waits for an answer that would not come.
     */
    private fun forUser(
        answer: (done: Boolean) -> MiniAppAnswer,
        request: () -> Unit,
    ) {
        if (questions.shown != null || checkingWriteAccess) onEffect(MiniAppEffect.Answer(answer(false))) else request()
    }

    /** Asks [asked]; where another question came first meanwhile, answers it cancelled. */
    private fun ask(asked: MiniAppQuestion) {
        if (questions.ask(asked)) {
            question = asked
        } else {
            onEffect(MiniAppEffect.Answer(cancelled(asked)))
        }
    }

    private fun cancelled(asked: MiniAppQuestion): MiniAppAnswer =
        when (asked) {
            MiniAppQuestion.Phone -> RequestAnswers.phoneRequested(sent = false)
            else -> RequestAnswers.writeAccessRequested(allowed = false)
        }

    private fun checkWriteAccess() {
        checkingWriteAccess = true
        scope.launch {
            val can = repository.actForUser(route.botUserId, MiniAppUserAction.CheckWriteAccess)
            checkingWriteAccess = false
            if (can is Outcome.Success) {
                onEffect(MiniAppEffect.Answer(RequestAnswers.writeAccessRequested(allowed = true)))
            } else {
                ask(MiniAppQuestion.WriteAccess)
            }
        }
    }

    /** Does [action] where the user said [yes], and answers the page [answer]: done, or not where it failed. */
    private fun act(
        yes: Boolean,
        action: MiniAppUserAction,
        answer: (done: Boolean) -> MiniAppAnswer,
    ) {
        if (!yes) {
            onEffect(MiniAppEffect.Answer(answer(false)))
            return
        }
        scope.launch {
            val done = repository.actForUser(route.botUserId, action)
            if (done is Outcome.Failure) onEffect(MiniAppEffect.Failed(done.error))
            onEffect(MiniAppEffect.Answer(answer(done is Outcome.Success)))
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
