package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.core.testing.FakeMiniAppRepository
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppEvent
import dev.kyralabs.pingogram.feature.miniapp.bridge.RequestAnswers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A page's data and custom methods (`docs/adr/0044-mini-apps.md` point 6): only a reply keyboard button's Mini App
 * sends data, once, then closes; a custom method is answered with the bot's result or the error; write access is
 * allowed at once where the bot can already write, and waits for the user's answer otherwise; the phone number is
 * sent only on the user's "Share" (Robolectric for `org.json`).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class MiniAppRequestsTest {
    private val repository = FakeMiniAppRepository()
    private val effects = mutableListOf<MiniAppEffect>()
    private val questions = mutableListOf<MiniAppQuestion?>()
    private var closes = 0

    /** The screen's one question, which other handlers ask too; the latest [requests]' own. */
    private var shown = MiniAppQuestions { questions += it }

    private fun TestScope.requests(
        source: MiniAppSource = MiniAppSource.Keyboard,
        buttonText: String = "Order",
    ) = MiniAppRequests(
        MiniAppRoute(BOT, CHAT, source.name, url = "https://app.example", buttonText = buttonText),
        repository,
        this,
        { effects += it },
        { closes++ },
        MiniAppQuestions { questions += it }.also { shown = it },
    )

    @Test
    fun `a reply keyboard button's Mini App sends its data once, with the button's text, then closes`() =
        runTest {
            val requests = requests()

            assertTrue(requests.handle(MiniAppEvent.SendData("{\"size\":2}")))
            requests.handle(MiniAppEvent.SendData("again"))
            runCurrent()

            assertEquals(listOf("Order" to "{\"size\":2}"), repository.sentData)
            assertEquals(1, closes)
            assertTrue(effects.isEmpty())
        }

    @Test
    fun `any other Mini App, or one without the button's text, sends no data`() =
        runTest {
            val others = MiniAppSource.entries.filter { it != MiniAppSource.Keyboard }
            for (source in others) requests(source).handle(MiniAppEvent.SendData("x"))
            requests(buttonText = "").handle(MiniAppEvent.SendData("x"))
            runCurrent()

            assertTrue(repository.sentData.isEmpty())
            assertEquals(0, closes)
        }

    @Test
    fun `data that could not be sent shows why, stays open, and can be sent again`() =
        runTest {
            repository.sendDataResult = Outcome.Failure(DomainError.Network)
            val requests = requests()

            requests.handle(MiniAppEvent.SendData("x"))
            runCurrent()
            repository.sendDataResult = Outcome.Success(Unit)
            requests.handle(MiniAppEvent.SendData("x"))
            runCurrent()

            assertEquals(listOf<MiniAppEffect>(MiniAppEffect.Failed(DomainError.Network)), effects)
            assertEquals(2, repository.sentData.size)
            assertEquals(1, closes)
        }

    @Test
    fun `a custom method is answered with the bot's result under its request id`() =
        runTest {
            repository.customResult = Outcome.Success("[1,2]")

            requests(MiniAppSource.Button).handle(MiniAppEvent.InvokeCustomMethod("r1", "getItems", "{\"page\":1}"))
            runCurrent()

            assertEquals(listOf("getItems" to "{\"page\":1}"), repository.customRequests)
            assertEquals(listOf(answer("r1", "[1,2]", null)), effects)
        }

    @Test
    fun `a custom method that failed is answered with Telegram's error`() =
        runTest {
            val requests = requests(MiniAppSource.Button)
            val errors =
                mapOf(
                    DomainError.Unknown(400, "METHOD_INVALID") to "METHOD_INVALID",
                    DomainError.FloodWait(3) to "FLOOD_WAIT_3",
                    DomainError.NotFound to "NOT_FOUND",
                )
            for ((error, text) in errors) {
                repository.customResult = Outcome.Failure(error)
                requests.handle(MiniAppEvent.InvokeCustomMethod(text, "m", "{}"))
                runCurrent()
            }

            assertEquals(errors.values.map { answer(it, null, it) }, effects)
        }

    @Test
    fun `a bot that can already write to the user is allowed at once, without a dialog`() =
        runTest {
            repository.canWriteResult = Outcome.Success(Unit)

            requests(MiniAppSource.Button).handle(MiniAppEvent.RequestWriteAccess)
            runCurrent()

            assertTrue(questions.isEmpty())
            assertEquals(listOf("canWriteToUser($BOT)"), repository.calls)
            assertEquals(listOf(writeAccess(allowed = true)), effects)
        }

    @Test
    fun `a bot that cannot write yet is asked about once in Pingogram's dialog, and only Allow lets it`() =
        runTest {
            val requests = requests(MiniAppSource.Button)

            requests.handle(MiniAppEvent.RequestWriteAccess)
            runCurrent()
            assertEquals(listOf<MiniAppQuestion?>(MiniAppQuestion.WriteAccess), questions)
            assertEquals(listOf("canWriteToUser($BOT)"), repository.calls)
            assertTrue(effects.isEmpty())

            requests.answer(yes = true)
            runCurrent()

            assertEquals(listOf(MiniAppQuestion.WriteAccess, null), questions)
            assertEquals(listOf("canWriteToUser($BOT)", "allowWriteAccess($BOT)"), repository.calls)
            assertEquals(listOf(writeAccess(allowed = true)), effects)
        }

    @Test
    fun `where the check fails, offline or with an error, the user is asked`() =
        runTest {
            for (error in listOf(DomainError.Network, DomainError.Unknown(500, "INTERNAL"))) {
                repository.canWriteResult = Outcome.Failure(error)
                questions.clear()

                requests(MiniAppSource.Button).handle(MiniAppEvent.RequestWriteAccess)
                runCurrent()

                assertEquals(listOf<MiniAppQuestion?>(MiniAppQuestion.WriteAccess), questions)
            }
            assertTrue(effects.isEmpty())
        }

    @Test
    fun `Cancel on write access changes nothing and answers cancelled`() =
        runTest {
            val requests = requests(MiniAppSource.Button)
            requests.handle(MiniAppEvent.RequestWriteAccess)
            runCurrent()

            requests.answer(yes = false)
            requests.answer(yes = true)
            runCurrent()

            assertEquals(listOf("canWriteToUser($BOT)"), repository.calls)
            assertEquals(listOf(writeAccess(allowed = false)), effects)
        }

    @Test
    fun `write access that could not be given shows why and answers cancelled`() =
        runTest {
            repository.allowResult = Outcome.Failure(DomainError.Network)
            val requests = requests(MiniAppSource.Button)
            requests.handle(MiniAppEvent.RequestWriteAccess)
            runCurrent()

            requests.answer(yes = true)
            runCurrent()

            assertEquals(listOf(MiniAppEffect.Failed(DomainError.Network), writeAccess(allowed = false)), effects)
        }

    @Test
    fun `the phone number is asked, and only Share sends the user's contact to the bot`() =
        runTest {
            val requests = requests(MiniAppSource.Button)

            requests.handle(MiniAppEvent.RequestPhone)
            runCurrent()
            assertEquals(listOf<MiniAppQuestion?>(MiniAppQuestion.Phone), questions)
            assertTrue(repository.calls.isEmpty())

            requests.answer(yes = true)
            runCurrent()

            assertEquals(listOf("sharePhone($BOT)"), repository.calls)
            assertEquals(listOf(phone(sent = true)), effects)
        }

    @Test
    fun `Cancel on the phone number sends nothing, and a failed send shows why`() =
        runTest {
            val requests = requests(MiniAppSource.Button)
            requests.handle(MiniAppEvent.RequestPhone)
            requests.answer(yes = false)
            repository.shareResult = Outcome.Failure(DomainError.Network)
            requests.handle(MiniAppEvent.RequestPhone)
            requests.answer(yes = true)
            runCurrent()

            assertEquals(listOf("sharePhone($BOT)"), repository.calls)
            assertEquals(
                listOf(phone(sent = false), MiniAppEffect.Failed(DomainError.Network), phone(sent = false)),
                effects,
            )
        }

    @Test
    fun `requests for the user while one is checked or asked are answered cancelled at once`() =
        runTest {
            val requests = requests(MiniAppSource.Button)

            requests.handle(MiniAppEvent.RequestWriteAccess)
            requests.handle(MiniAppEvent.RequestPhone)
            requests.handle(MiniAppEvent.RequestWriteAccess)
            assertEquals(listOf(phone(sent = false), writeAccess(allowed = false)), effects)

            runCurrent()
            requests.handle(MiniAppEvent.RequestWriteAccess)
            requests.handle(MiniAppEvent.RequestPhone)

            assertEquals(listOf<MiniAppQuestion?>(MiniAppQuestion.WriteAccess), questions)
            assertEquals(listOf("canWriteToUser($BOT)"), repository.calls)
            assertEquals(
                listOf(
                    phone(sent = false),
                    writeAccess(allowed = false),
                    writeAccess(allowed = false),
                    phone(sent = false),
                ),
                effects,
            )
        }

    @Test
    fun `while a question already shows on the screen, requests for the user are answered cancelled at once`() =
        runTest {
            val requests = requests(MiniAppSource.Button)
            shown.ask(MiniAppQuestion.Phone)

            requests.handle(MiniAppEvent.RequestWriteAccess)
            runCurrent()

            assertEquals(listOf(writeAccess(allowed = false)), effects)
            assertEquals(listOf<MiniAppQuestion?>(MiniAppQuestion.Phone), questions)
            assertTrue(repository.calls.isEmpty())
        }

    @Test
    fun `other events are not these requests`() =
        runTest {
            assertFalse(requests().handle(MiniAppEvent.Expand))
        }

    private fun writeAccess(allowed: Boolean) = MiniAppEffect.Answer(RequestAnswers.writeAccessRequested(allowed))

    private fun phone(sent: Boolean) = MiniAppEffect.Answer(RequestAnswers.phoneRequested(sent))

    private fun answer(
        requestId: String,
        result: String?,
        error: String?,
    ) = MiniAppEffect.Answer(RequestAnswers.customMethodInvoked(requestId, result, error))

    private companion object {
        const val BOT = 7L
        const val CHAT = 9L
    }
}
