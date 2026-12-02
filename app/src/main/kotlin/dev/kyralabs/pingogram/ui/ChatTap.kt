package dev.kyralabs.pingogram.ui

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.kyralabs.pingogram.core.domain.usecase.PrefetchChatHistory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * A tap on a chat in the chat list (`docs/audit/smoothness-audit-2026-12.md`, F1): the tap's feedback shows at once,
 * its open-chat trace begins ([begin]), and the chat's messages are read ahead ([prefetch]). Where a slide brings the
 * conversation in ([slides]), it opens ([open]) once they are ready, or at the prefetch's timeout, so it composes them
 * before the slide rather than in its middle; where none does (the list-detail layout) it opens at once, and the
 * conversation joins the reading. A second tap on the chat it waits for does nothing; a tap on another chat takes its
 * place, its reading cancelling the first. Main thread only.
 */
internal class ChatTap(
    private val prefetch: PrefetchChatHistory,
    private val scope: CoroutineScope,
    private val slides: () -> Boolean,
    private val begin: (chatId: Long) -> Unit,
    private val open: (chatId: Long) -> Unit,
) {
    /** The chat whose messages the tap waits for before it opens. */
    private var waitingFor: Long? = null

    fun tap(chatId: Long) {
        if (waitingFor == chatId) return
        begin(chatId)
        if (slides()) {
            waitingFor = chatId
            scope.launch {
                prefetch.prefetch(chatId)
                if (waitingFor == chatId) {
                    waitingFor = null
                    open(chatId)
                }
            }
        } else {
            waitingFor = null
            scope.launch { prefetch.prefetch(chatId) }
            open(chatId)
        }
    }

    /** The chat list left the screen: nothing opens, and the reading stops unless the conversation joined it. */
    fun cancel() {
        waitingFor = null
        prefetch.cancel()
    }
}

/** The prefetch a [ChatTap] uses, for the Chats tab's destination. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface ChatTapEntryPoint {
    fun prefetchChatHistory(): PrefetchChatHistory
}
