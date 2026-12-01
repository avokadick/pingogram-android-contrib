package dev.kyralabs.pingogram.feature.chat.ui

import androidx.compose.runtime.Immutable
import dev.kyralabs.pingogram.core.ui.text.UiText
import kotlinx.collections.immutable.ImmutableSet

/**
 * What the message list reads of the conversation's state besides its content: a slice, equal while those parts are,
 * so a bar or a sheet arriving in the state leaves the list as it is (`docs/audit/smoothness-audit-2026-12.md`, F9).
 */
@Immutable
internal data class MessageListParts(
    val transfers: ChatTransfers,
    val playback: MessagePlayback?,
    val selectedIds: ImmutableSet<Long>?,
    /** A secret chat's title, for its intro above the oldest message; null in any other chat. */
    val secretTitle: UiText?,
)

/** The message list's slice of this state ([MessageListParts]). */
internal fun ChatUiState.messageListParts(): MessageListParts =
    MessageListParts(
        transfers = transfers,
        playback = playback,
        selectedIds = selection?.messageIds,
        secretTitle = header?.takeIf { it.secret != null }?.title,
    )
