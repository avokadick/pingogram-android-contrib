package dev.kyralabs.pingogram.feature.chat.ui

import dev.kyralabs.pingogram.core.domain.model.SenderAction
import dev.kyralabs.pingogram.feature.chat.ui.thread.ThreadState
import kotlinx.coroutines.flow.first

internal class ChatSources(
    val chat: ChatLookup,
    val group: ChatGroup,
    val actions: List<SenderAction>,
    /** Null until the chat was first shown. */
    val unreadAfterId: Long?,
    val thread: ThreadState,
)
