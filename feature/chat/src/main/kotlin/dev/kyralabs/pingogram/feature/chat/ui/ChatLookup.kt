package dev.kyralabs.pingogram.feature.chat.ui

import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.domain.model.Chat

/** The chat, or why it is not there (yet). */
internal sealed interface ChatLookup {
    data object Pending : ChatLookup

    data class Found(
        val chat: Chat,
    ) : ChatLookup

    data class Failed(
        val error: DomainError,
    ) : ChatLookup
}
