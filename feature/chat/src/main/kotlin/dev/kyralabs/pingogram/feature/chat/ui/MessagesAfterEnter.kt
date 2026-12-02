package dev.kyralabs.pingogram.feature.chat.ui

import androidx.compose.runtime.Composable
import dev.kyralabs.pingogram.core.ui.transition.rememberEnterSettled

/**
 * Whether the conversation's messages may show now: messages composed in the middle of the slide drop its frames
 * (`docs/audit/smoothness-audit-2026-12.md`, F1), so unless they were in memory as it opened ([opensWithMessages], at
 * the start of the enter), they wait for the enter to settle.
 */
@Composable
internal fun rememberShowsMessages(opensWithMessages: Boolean): Boolean {
    val enterSettled = rememberEnterSettled()
    return opensWithMessages || enterSettled
}

/** This state, its content still loading until the messages may show ([rememberShowsMessages]). */
internal fun ChatUiState.untilMessagesShow(showsMessages: Boolean): ChatUiState =
    if (showsMessages) this else copy(content = ChatContent.Loading)
