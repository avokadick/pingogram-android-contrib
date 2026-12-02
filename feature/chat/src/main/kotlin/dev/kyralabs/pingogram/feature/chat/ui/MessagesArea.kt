package dev.kyralabs.pingogram.feature.chat.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import dev.kyralabs.pingogram.core.ui.text.resolve
import dev.kyralabs.pingogram.core.ui.transition.sharedMediaViewport
import dev.kyralabs.pingogram.feature.chat.ui.composer.ComposerUiState
import dev.kyralabs.pingogram.feature.chat.ui.drop.ChatDropZone
import dev.kyralabs.pingogram.feature.chat.ui.drop.chatDropTarget
import dev.kyralabs.pingogram.feature.chat.ui.drop.rememberChatDropState

/**
 * The messages, between the bars and the composer. A photo, video or GIF going to or from the media viewer stays
 * within them; files dragged from another app drop on all of them, where the chat takes attachments (board 35a). The
 * conversation's [topBars] (its action bar, the voice chat, pinned messages, translate, scheduled messages and welcome
 * pack bars) float over their top in one stack, as the composer's bars over their bottom (`docs/DESIGN_SYSTEM.md` §6):
 * the messages run under them, and the list's top padding grows by the stack's height.
 */
@Suppress("LongParameterList") // The state and the list's parts, the overlay drawn above them and the top bars.
@Composable
internal fun ColumnScope.MessagesArea(
    state: ChatUiState,
    onEvent: (ChatEvent) -> Unit,
    listState: LazyListState,
    bubbleResources: BubbleResources,
    contentPadding: PaddingValues,
    nextChannel: NextChannel?,
    overlay: @Composable () -> Unit,
    topBars: @Composable ColumnScope.() -> Unit,
) {
    val drop = rememberChatDropState()
    // The top bars' height with their insets, 0 while none shows: read in layout, by the list and the date pill.
    val topBarsHeight = remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val typingPadding = contentPadding.withTypingRoom(state.typing)
    val bodyPadding = remember(typingPadding, density) { FloatingTopPadding(typingPadding, topBarsHeight, density) }
    val takesFiles = (state.composer as? ComposerUiState.Available)?.attachOptions?.isNotEmpty() == true
    Box(
        Modifier
            .weight(1f)
            .sharedMediaViewport(contentPadding)
            .chatDropTarget(takesFiles, drop) { uris, isMedia ->
                onEvent(if (isMedia) ChatEvent.AttachMedia(uris) else ChatEvent.AttachFiles(uris))
            },
    ) {
        ChatBody(state, onEvent, listState, bubbleResources, bodyPadding, nextChannel, topBarsHeight)
        MessagesBottom(state.typing, contentPadding)
        Column(
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .onSizeChanged { topBarsHeight.intValue = it.height }
                    .testTag(TOP_BARS_TEST_TAG),
            content = topBars,
        )
        overlay()
        ChatDropZone(
            drop,
            state.header
                ?.title
                ?.resolve()
                .orEmpty(),
        )
    }
}

/** The floating stack of the conversation's top bars, for tests. */
internal const val TOP_BARS_TEST_TAG = "top_bars"
