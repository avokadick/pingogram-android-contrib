package dev.kyralabs.pingogram.core.domain.usecase

import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Reads, at a tap on a chat in the chat list, the messages its conversation opens at into the active account's history
 * window (`MessageRepository.prefetchOpening`), so that the conversation slides in with its messages ready rather than
 * composing them in the middle of the slide (`docs/audit/smoothness-audit-2026-12.md`, F1). It only reads history: the
 * chat is not opened and nothing is marked as read. Main thread only.
 */
interface PrefetchChatHistory {
    /**
     * Starts reading chat [chatId]'s opening page, or goes on waiting for the one already reading it, and waits for it
     * at most [timeout]: true when it was ready in time. The reading goes on after the timeout, and the conversation
     * joins it rather than asking TDLib again. A prefetch of another chat cancels this one.
     */
    suspend fun prefetch(
        chatId: Long,
        timeout: Duration = CHAT_PREFETCH_TIMEOUT,
    ): Boolean

    /** Cancels the reading under way (the chat list left the screen), unless the conversation has joined it. */
    fun cancel()
}

/** The longest a tap on a chat waits for its messages before the conversation slides in anyway. */
val CHAT_PREFETCH_TIMEOUT: Duration = 150.milliseconds
