package dev.kyralabs.pingogram.feature.chats.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import dev.kyralabs.pingogram.core.ui.trace.CloseChatTrace

/**
 * Ends [CloseChatTrace] as the chat list comes back from a conversation: at the start of the frame after the one that
 * composed it, so that frame has been drawn, as `openChat` ends. Today the chat list is composed anew when Back leaves
 * a conversation; once it stays composed under one (`docs/adr/0049-chat-list-under-the-conversation.md`, step 4), the
 * end moves to where it is placed again.
 */
@Composable
internal fun CloseChatTraceEffect() {
    LaunchedEffect(Unit) {
        withFrameNanos { }
        CloseChatTrace.end()
    }
}
