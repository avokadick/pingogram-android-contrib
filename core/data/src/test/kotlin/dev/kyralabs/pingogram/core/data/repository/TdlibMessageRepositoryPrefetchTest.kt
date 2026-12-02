package dev.kyralabs.pingogram.core.data.repository

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.ChatHistory
import dev.kyralabs.pingogram.core.tdlib.TdResult
import dev.kyralabs.pingogram.core.testing.FakeLinkPreviewSettingsRepository
import dev.kyralabs.pingogram.core.testing.FakeTdlibClient
import dev.kyralabs.pingogram.core.testing.TdApiFixtures
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.message
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.messages
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.drinkless.tdlib.TdApi
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * [TdlibMessageRepository.prefetchOpening]: the messages a chat opens at, read ahead of its conversation into the same
 * window and through the same loads (`docs/audit/smoothness-audit-2026-12.md`, F1).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class TdlibMessageRepositoryPrefetchTest {
    private val client = FakeTdlibClient()

    private fun TestScope.repository() =
        TdlibMessageRepository(
            client,
            backgroundScope,
            SecretChatLinkPreviews(client, FakeLinkPreviewSettingsRepository()),
        )

    /**
     * A chat whose messages have ids 1 to [count], all on the device; the first local read of its newest messages
     * answers [firstRead] of them, as TDLib's often holds a single one. [unread] are unread after [lastRead].
     */
    private fun serveChat(
        count: Long = 60,
        firstRead: Int = 50,
        unread: Int = 0,
        lastRead: Long = 0,
        held: CompletableDeferred<Unit>? = null,
    ) {
        client.on(TdApi.GetChat::class) {
            TdResult.Success(
                TdApiFixtures.chat(
                    id = CHAT,
                    lastMessage = message(id = count, chatId = CHAT),
                    unreadCount = unread,
                    lastReadInboxMessageId = lastRead,
                ),
            )
        }
        client.on(TdApi.GetChatHistory::class) { request ->
            held?.await()
            val from = if (request.fromMessageId == 0L) Long.MAX_VALUE else request.fromMessageId - request.offset
            val page =
                (1..count)
                    .filter { it <= from }
                    .sortedDescending()
                    .take(if (request.onlyLocal && request.fromMessageId == 0L) firstRead else request.limit)
            TdResult.Success(messages(*page.map { message(id = it, chatId = CHAT) }.toTypedArray()))
        }
    }

    private fun historyRequests() = client.sentOf<TdApi.GetChatHistory>()

    private suspend fun TdlibMessageRepository.snapshot(): ChatHistory = history(CHAT).first()

    @Test
    fun `a prefetch fills the window, and opening at the newest messages then sends no request`() =
        runTest {
            serveChat()
            val repository = repository()

            repository.prefetchOpening(CHAT)
            val afterPrefetch = historyRequests().size
            repository.loadNewest(CHAT)

            assertEquals((60L downTo 11L).toList(), repository.snapshot().messages.map { it.id })
            assertEquals(afterPrefetch, historyRequests().size)
            assertTrue(historyRequests().all { it.onlyLocal })
        }

    @Test
    fun `the history counts as held once prefetched, so the conversation opens with it`() =
        runTest {
            serveChat()
            val repository = repository()
            val before = repository.holdsHistory(CHAT)

            repository.prefetchOpening(CHAT)

            assertEquals(false, before)
            assertEquals(true, repository.holdsHistory(CHAT))
        }

    @Test
    fun `a first local read of one message reads on locally until a screenful`() =
        runTest {
            serveChat(firstRead = 1)
            val repository = repository()

            repository.prefetchOpening(CHAT)

            assertEquals((60L downTo 11L).toList(), repository.snapshot().messages.map { it.id })
            assertEquals(listOf(0L, 60L), historyRequests().map { it.fromMessageId })
            assertTrue(historyRequests().all { it.onlyLocal })
        }

    @Test
    fun `a chat with unread messages is read around its last read message, as the conversation opens it`() =
        runTest {
            serveChat(unread = 5, lastRead = 55)
            val repository = repository()

            repository.prefetchOpening(CHAT)
            val afterPrefetch = historyRequests().size
            repository.loadAround(CHAT, 55)

            assertEquals(55L, historyRequests().first().fromMessageId)
            assertEquals(afterPrefetch, historyRequests().size)
        }

    @Test
    fun `opening while the prefetch reads joins it rather than asking TDLib again`() =
        runTest {
            val held = CompletableDeferred<Unit>()
            serveChat(held = held)
            val repository = repository()

            val prefetch = async { repository.prefetchOpening(CHAT) }
            runCurrent()
            val open = async { repository.loadNewest(CHAT) }
            runCurrent()
            held.complete(Unit)

            assertEquals(Outcome.Success(Unit), open.await())
            prefetch.await()
            assertEquals(listOf(true), historyRequests().map { it.onlyLocal })
        }

    @Test
    fun `cancelled mid-read, the window stays as it was and a later open loads it`() =
        runTest {
            val held = CompletableDeferred<Unit>()
            serveChat(held = held)
            val repository = repository()

            val prefetch = launch { repository.prefetchOpening(CHAT) }
            runCurrent()
            prefetch.cancel()
            runCurrent()
            val cancelled = repository.snapshot()
            held.complete(Unit)
            repository.loadNewest(CHAT)

            assertEquals(emptyList<Long>(), cancelled.messages.map { it.id })
            assertEquals(
                60L,
                repository
                    .snapshot()
                    .messages
                    .first()
                    .id,
            )
        }

    @Test
    fun `cancelling the prefetch once the conversation joined it leaves the load to the conversation`() =
        runTest {
            val held = CompletableDeferred<Unit>()
            serveChat(held = held)
            val repository = repository()

            val prefetch = launch { repository.prefetchOpening(CHAT) }
            runCurrent()
            val open = async { repository.loadNewest(CHAT) }
            runCurrent()
            prefetch.cancel()
            held.complete(Unit)

            assertEquals(Outcome.Success(Unit), open.await())
            assertEquals(
                60L,
                repository
                    .snapshot()
                    .messages
                    .first()
                    .id,
            )
            assertEquals(1, historyRequests().count { it.fromMessageId == 0L })
        }

    @Test
    fun `a prefetch reads history only, and changes no read state`() =
        runTest {
            serveChat(unread = 5, lastRead = 55)

            repository().prefetchOpening(CHAT)

            val kinds = client.sent.map { it.javaClass }.toSet()
            assertEquals(setOf(TdApi.GetChat::class.java, TdApi.GetChatHistory::class.java), kinds)
        }

    private companion object {
        const val CHAT = 100L
    }
}
