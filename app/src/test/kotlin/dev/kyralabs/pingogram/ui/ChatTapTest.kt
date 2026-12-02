package dev.kyralabs.pingogram.ui

import dev.kyralabs.pingogram.core.domain.usecase.PrefetchChatHistory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import kotlin.time.Duration

/** [ChatTap]: a tap on a chat opens its conversation once its messages are read, or at the timeout, at most once. */
@OptIn(ExperimentalCoroutinesApi::class)
class ChatTapTest {
    private val prefetch = FakePrefetch()
    private val begun = mutableListOf<Long>()
    private val opened = mutableListOf<Long>()
    private var slides = true

    private fun TestScope.chatTap() =
        ChatTap(prefetch, backgroundScope, slides = { slides }, begin = { begun += it }, open = { opened += it })

    @Test
    fun `the trace begins at the tap, and the conversation opens once its messages are ready`() =
        runTest {
            val tap = chatTap()

            tap.tap(CHAT)
            runCurrent()
            val beforeReady = opened.toList()
            prefetch.ready(CHAT)
            runCurrent()

            assertEquals(listOf(CHAT), begun)
            assertEquals(emptyList<Long>(), beforeReady)
            assertEquals(listOf(CHAT), opened)
        }

    @Test
    fun `not ready in time, it opens at the prefetch's timeout anyway`() =
        runTest {
            chatTap().tap(CHAT)
            runCurrent()
            prefetch.timeOut(CHAT)
            runCurrent()

            assertEquals(listOf(CHAT), opened)
        }

    @Test
    fun `a second tap on the same chat while it waits does nothing`() =
        runTest {
            val tap = chatTap()

            tap.tap(CHAT)
            runCurrent()
            tap.tap(CHAT)
            runCurrent()
            prefetch.ready(CHAT)
            runCurrent()

            assertEquals(listOf(CHAT), begun)
            assertEquals(listOf(CHAT), opened)
            assertEquals(listOf(CHAT), prefetch.calls)
        }

    @Test
    fun `a tap on another chat takes the first one's place`() =
        runTest {
            val tap = chatTap()

            tap.tap(CHAT)
            runCurrent()
            tap.tap(OTHER_CHAT)
            runCurrent()
            prefetch.ready(OTHER_CHAT)
            runCurrent()

            assertEquals(listOf(OTHER_CHAT), opened)
            assertEquals(listOf(CHAT, OTHER_CHAT), prefetch.calls)
        }

    @Test
    fun `without a slide, beside the chat list, it opens at once and still reads ahead`() =
        runTest {
            slides = false

            chatTap().tap(CHAT)
            val atTap = opened.toList()
            runCurrent()

            assertEquals(listOf(CHAT), atTap)
            assertEquals(listOf(CHAT), prefetch.calls)
        }

    @Test
    fun `the chat list leaving opens nothing and stops the reading`() =
        runTest {
            val tap = chatTap()

            tap.tap(CHAT)
            runCurrent()
            tap.cancel()
            prefetch.timeOut(CHAT)
            runCurrent()

            assertEquals(emptyList<Long>(), opened)
            assertEquals(1, prefetch.cancels)
        }

    /** Waits for each chat until the test says it is ready or timed out; a new chat makes the last one's wait end. */
    private class FakePrefetch : PrefetchChatHistory {
        val calls = mutableListOf<Long>()
        var cancels = 0
        private val waits = mutableMapOf<Long, CompletableDeferred<Boolean>>()

        fun ready(chatId: Long) = waits.getValue(chatId).complete(true)

        fun timeOut(chatId: Long) = waits.getValue(chatId).complete(false)

        override suspend fun prefetch(
            chatId: Long,
            timeout: Duration,
        ): Boolean {
            calls += chatId
            waits.filterKeys { it != chatId }.values.forEach { it.complete(false) }
            return waits.getOrPut(chatId) { CompletableDeferred() }.await()
        }

        override fun cancel() {
            cancels++
        }
    }

    private companion object {
        const val CHAT = 100L
        const val OTHER_CHAT = 200L
    }
}
