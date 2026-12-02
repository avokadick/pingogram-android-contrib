package dev.kyralabs.pingogram.feature.chat.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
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
import dev.kyralabs.pingogram.feature.chat.ui.pinned.PinnedBarSlot

/**
 * The messages, between the bars and the composer. A photo, video or GIF going to or from the media viewer stays
 * within them; files dragged from another app drop on all of them, where the chat takes attachments (board 35a). The
 * pinned messages bar floats over their top, as the composer over their bottom (`docs/DESIGN_SYSTEM.md` §6): the
 * messages run under it, and the list's top padding grows by its height while it shows.
 */
@Suppress("LongParameterList") // The state and the list's parts, and the overlay drawn above them.
@Composable
internal fun ColumnScope.MessagesArea(
    state: ChatUiState,
    onEvent: (ChatEvent) -> Unit,
    listState: LazyListState,
    bubbleResources: BubbleResources,
    contentPadding: PaddingValues,
    nextChannel: NextChannel?,
    overlay: @Composable () -> Unit,
) {
    val drop = rememberChatDropState()
    // The pinned bar's height with its inset, 0 while it is hidden: read in layout, by the list and the date pill.
    val pinnedBarHeight = remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val typingPadding = contentPadding.withTypingRoom(state.typing)
    val bodyPadding = remember(typingPadding, density) { FloatingTopPadding(typingPadding, pinnedBarHeight, density) }
    val takesFiles = (state.composer as? ComposerUiState.Available)?.attachOptions?.isNotEmpty() == true
    Box(
        Modifier
            .weight(1f)
            .sharedMediaViewport(contentPadding)
            .chatDropTarget(takesFiles, drop) { uris, isMedia ->
                onEvent(if (isMedia) ChatEvent.AttachMedia(uris) else ChatEvent.AttachFiles(uris))
            },
    ) {
        ChatBody(state, onEvent, listState, bubbleResources, bodyPadding, nextChannel, pinnedBarHeight)
        MessagesBottom(state.typing, contentPadding)
        PinnedBarSlot(
            bar = state.pinnedBar,
            onEvent = onEvent,
            padding = contentPadding,
            modifier =
                Modifier
                    .align(Alignment.TopCenter)
                    .onSizeChanged { pinnedBarHeight.intValue = it.height }
                    .testTag(PINNED_BAR_TEST_TAG),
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

/** The floating pinned messages bar's place, for tests. */
internal const val PINNED_BAR_TEST_TAG = "pinned_bar"
