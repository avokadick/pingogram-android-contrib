package dev.kyralabs.pingogram.core.data.usecase

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.usecase.CHAT_PREFETCH_TIMEOUT
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** [DefaultPrefetchChatHistory]: a tap waits for its chat's messages at most the timeout, one chat at a time. */
@OptIn(ExperimentalCoroutinesApi::class)
class DefaultPrefetchChatHistoryTest {
    private val reads = mutableListOf<Long>()
    private val cancelled = mutableListOf<Long>()
    private val finished = mutableListOf<Long>()
    private val answers = mutableMapOf<Long, CompletableDeferred<Unit>>()

    private fun TestScope.prefetch() =
        DefaultPrefetchChatHistory(
            read = { chatId ->
                reads += chatId
                try {
                    answers.getOrPut(chatId) { CompletableDeferred() }.await()
                    finished += chatId
                    Outcome.Success(Unit)
                } catch (cancellation: CancellationException) {
                    cancelled += chatId
                    throw cancellation
                }
            },
            scope = backgroundScope,
        )

    @Test
    fun `ready before the timeout, the tap goes on at once`() =
        runTest {
            answers[CHAT] = CompletableDeferred(Unit)

            val ready = prefetch().prefetch(CHAT)

            assertTrue(ready)
            assertEquals(0L, currentTime)
        }

    @Test
    fun `not ready in time, the tap goes on at the timeout and the reading goes on for the conversation`() =
        runTest {
            val prefetch = prefetch()

            val ready = prefetch.prefetch(CHAT)
            val waited = currentTime
            answers.getValue(CHAT).complete(Unit)
            runCurrent()

            assertFalse(ready)
            assertEquals(CHAT_PREFETCH_TIMEOUT.inWholeMilliseconds, waited)
            assertEquals(listOf(CHAT), finished)
        }

    @Test
    fun `a tap on another chat cancels the first reading and starts its own`() =
        runTest {
            val prefetch = prefetch()

            val first = async { prefetch.prefetch(CHAT) }
            runCurrent()
            val second = async { prefetch.prefetch(OTHER_CHAT) }
            runCurrent()

            assertFalse(first.await())
            assertEquals(listOf(CHAT, OTHER_CHAT), reads)
            assertEquals(listOf(CHAT), cancelled)
            second.cancel()
        }

    @Test
    fun `the same chat again waits for the reading under way, without a second one`() =
        runTest {
            val prefetch = prefetch()

            val first = async { prefetch.prefetch(CHAT) }
            runCurrent()
            val again = async { prefetch.prefetch(CHAT) }
            runCurrent()
            answers.getValue(CHAT).complete(Unit)

            assertTrue(first.await() && again.await())
            assertEquals(listOf(CHAT), reads)
        }

    @Test
    fun `the chat list leaving cancels the reading under way`() =
        runTest {
            val prefetch = prefetch()

            val tap = async { prefetch.prefetch(CHAT) }
            runCurrent()
            prefetch.cancel()
            runCurrent()

            assertFalse(tap.await())
            assertEquals(listOf(CHAT), cancelled)
        }

    private companion object {
        const val CHAT = 100L
        const val OTHER_CHAT = 200L
    }
}
