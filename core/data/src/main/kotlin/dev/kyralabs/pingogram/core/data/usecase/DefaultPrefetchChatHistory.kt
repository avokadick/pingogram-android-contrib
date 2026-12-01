package dev.kyralabs.pingogram.core.data.usecase

import dev.kyralabs.pingogram.core.common.ApplicationScope
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.repository.MessageRepository
import dev.kyralabs.pingogram.core.domain.usecase.PrefetchChatHistory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Provider
import javax.inject.Singleton
import kotlin.time.Duration

/**
 * [PrefetchChatHistory] on the active account's [MessageRepository.prefetchOpening], one chat at a time: the reading
 * runs in the application's [scope], so it goes on after the tap stops waiting, for the conversation to join. Each call
 * asks for the active account's repository, as an account switch replaces it.
 */
@Singleton
class DefaultPrefetchChatHistory internal constructor(
    /** Reads a chat's opening page into the active account's window. */
    private val read: suspend (chatId: Long) -> Outcome<Unit>,
    private val scope: CoroutineScope,
) : PrefetchChatHistory {
    @Inject
    internal constructor(
        messages: Provider<MessageRepository>,
        @ApplicationScope scope: CoroutineScope,
    ) : this(read = { chatId -> messages.get().prefetchOpening(chatId) }, scope = scope)

    /** The chat being read and its reading; main thread only. */
    private var running: Reading? = null

    override suspend fun prefetch(
        chatId: Long,
        timeout: Duration,
    ): Boolean {
        val reading =
            running?.takeIf { it.chatId == chatId && it.load.isActive }
                ?: startReading(chatId)
        // join, not await: a reading another tap or the chat list leaving stopped lets this tap go on, without it.
        withTimeoutOrNull(timeout) { reading.load.join() }
        return reading.load.isCompleted && !reading.load.isCancelled
    }

    override fun cancel() {
        running?.load?.cancel()
        running = null
    }

    private fun startReading(chatId: Long): Reading {
        cancel()
        return Reading(chatId, scope.async { read(chatId) }).also { running = it }
    }

    private class Reading(
        val chatId: Long,
        val load: Deferred<Outcome<Unit>>,
    )
}
