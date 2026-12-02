package dev.kyralabs.pingogram.feature.chat.ui.bots

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import dev.kyralabs.pingogram.core.domain.model.InlineResult
import dev.kyralabs.pingogram.core.ui.component.PingogramBottomSheet
import dev.kyralabs.pingogram.core.ui.preview.PingogramPreview
import dev.kyralabs.pingogram.core.ui.preview.PingogramPreviews
import dev.kyralabs.pingogram.core.ui.text.bidiIsolated
import dev.kyralabs.pingogram.core.ui.text.resolve
import dev.kyralabs.pingogram.core.ui.theme.sizes
import dev.kyralabs.pingogram.core.ui.theme.spacing
import dev.kyralabs.pingogram.feature.chat.R
import dev.kyralabs.pingogram.feature.chat.ui.content.rememberSampleMinithumbnail
import dev.kyralabs.pingogram.feature.chat.ui.forward.ChatSearchField
import dev.kyralabs.pingogram.feature.chat.ui.forward.NoTargets
import dev.kyralabs.pingogram.feature.chat.ui.forward.TargetList
import dev.kyralabs.pingogram.feature.chat.ui.inline.InlineResultCell
import dev.kyralabs.pingogram.feature.chat.ui.inline.InlineResultEntry
import dev.kyralabs.pingogram.feature.chat.ui.inline.InlineResultRow
import dev.kyralabs.pingogram.feature.chat.ui.preview.PreparedMessagePreviewData
import dev.kyralabs.pingogram.feature.chat.ui.share.ShareEvent
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.launch

/**
 * The sheet of a message a bot prepared for its Mini App to share (`docs/DESIGN_SYSTEM.md` §6 "Mini App"): a
 * [PingogramBottomSheet] with the share sheet's parts. "Send to" (`titleLargeEmphasized`), "via Pizza Bot"
 * (`labelLarge` `onSurfaceVariant`), then the message as the bot describes it: its inline result, in the inline
 * results' own tile ([InlineResultCell], [InlineResultRow]), only shown, since Telegram gives that rather than the
 * message, which the bot writes. Below, the search field and the chats of the kinds the bot allows, Saved Messages
 * first; a tap picks one, another moves or drops the pick. Once one is picked, the bottom grows in on the default
 * spatial spring: why the bot writes it (`bodyMedium` `onSurfaceVariant`) and a default "Send" button, which sends
 * after a `Confirm` haptic as the sheet hides. Dragging the sheet down, the scrim and the back gesture dismiss it
 * ([ShareEvent.Dismiss]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PreparedMessageBottomSheet(
    sheet: PreparedMessageSheet,
    onEvent: (ShareEvent) -> Unit,
) {
    val sheetState =
        rememberBottomSheetState(SheetValue.Hidden, enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded))
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val currentOnEvent by rememberUpdatedState(onEvent)
    val send: () -> Unit =
        remember(sheetState, scope, haptics) {
            {
                haptics.performHapticFeedback(HapticFeedbackType.Confirm)
                scope.launch { sheetState.hide() }.invokeOnCompletion { currentOnEvent(ShareEvent.Send) }
            }
        }
    val query = rememberTextFieldState()
    LaunchedEffect(query) {
        snapshotFlow { query.text.toString() }.collect { currentOnEvent(ShareEvent.QueryChanged(it)) }
    }
    PingogramBottomSheet(onDismissRequest = { currentOnEvent(ShareEvent.Dismiss) }, sheetState = sheetState) {
        PreparedMessageContent(sheet, query, onEvent, send)
    }
}

/** What the sheet shows: the title, the bot, its message, the search field, the chats, and Send once one is picked. */
@Composable
internal fun ColumnScope.PreparedMessageContent(
    sheet: PreparedMessageSheet,
    query: TextFieldState,
    onEvent: (ShareEvent) -> Unit,
    onSend: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
) {
    val spacing = MaterialTheme.spacing
    Column(Modifier.fillMaxWidth().padding(horizontal = spacing.large).padding(bottom = spacing.small)) {
        Text(
            text = stringResource(R.string.share_title),
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleLargeEmphasized,
        )
        sheet.botName?.let { name ->
            Text(
                text = stringResource(R.string.prepared_message_via, name.resolve().bidiIsolated()),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
    sheet.message?.let { PreparedMessageTile(it) }
    ChatSearchField(query)
    Box(Modifier.weight(1f).fillMaxWidth()) {
        if (sheet.targets.isEmpty()) {
            NoTargets(
                isLoading = sheet.isLoading || sheet.message == null,
                isSearching = sheet.isSearching,
                error = sheet.searchError,
                noChats = stringResource(R.string.share_no_chats),
            )
        } else {
            TargetList(
                targets = sheet.targets,
                selectedIds = sheet.selectedId?.let { persistentSetOf(it) } ?: persistentSetOf(),
                isSearching = sheet.isSearching,
                listState = listState,
                onToggle = { onEvent(ShareEvent.ToggleTarget(it)) },
                onLoadMore = { onEvent(ShareEvent.LoadMore) },
            )
        }
    }
    val motion = MaterialTheme.motionScheme
    AnimatedVisibility(
        visible = sheet.selectedId != null && sheet.message != null,
        enter = expandVertically(motion.defaultSpatialSpec()) + fadeIn(motion.defaultEffectsSpec()),
        exit = shrinkVertically(motion.defaultSpatialSpec()) + fadeOut(motion.fastEffectsSpec()),
    ) {
        SendPrepared(onSend)
    }
}

/**
 * The message as the bot describes it, as in the inline results: a photo, GIF, sticker or video as a cell of the
 * shared media's size (a sticker the sticker panel's), anything else as a row; only shown, never sent by a tap.
 */
@Composable
private fun PreparedMessageTile(entry: InlineResultEntry) {
    val spacing = MaterialTheme.spacing
    if (entry.isCell) {
        val sizes = MaterialTheme.sizes
        val cellSize = if (entry.result is InlineResult.Sticker) sizes.panelSticker else sizes.sharedMediaCell
        val cellPx = with(LocalDensity.current) { cellSize.roundToPx() }
        Box(Modifier.padding(horizontal = spacing.large, vertical = spacing.small)) {
            InlineResultCell(entry, cellSize, cellPx, highlighted = false, actions = null, Modifier.size(cellSize))
        }
    } else {
        InlineResultRow(entry, highlighted = false, actions = null, Modifier.padding(horizontal = spacing.small))
    }
}

/** A chat picked: that the bot writes the message, and the button that sends it. */
@Composable
private fun SendPrepared(onSend: () -> Unit) {
    val spacing = MaterialTheme.spacing
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = spacing.large, vertical = spacing.small),
        horizontalArrangement = Arrangement.spacedBy(spacing.medium),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.prepared_message_hint),
            modifier = Modifier.weight(1f),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )
        Button(onClick = onSend, shapes = ButtonDefaults.shapes()) {
            Text(text = stringResource(R.string.share_send), style = MaterialTheme.typography.labelLargeEmphasized)
        }
    }
}

@PingogramPreviews
@Composable
private fun PreparedArticlePreview() = PreparedPreview(PreparedMessagePreviewData.article)

@PingogramPreviews
@Composable
private fun PreparedPhotoPreview() = PreparedPreview(PreparedMessagePreviewData.photo(rememberSampleMinithumbnail()))

@PingogramPreviews
@Composable
private fun PreparedVideoPreview() = PreparedPreview(PreparedMessagePreviewData.video(rememberSampleMinithumbnail()))

@PingogramPreviews
@Composable
private fun PreparedLoadingPreview() = PreparedPreview(PreparedMessagePreviewData.loading)

@PingogramPreviews
@Composable
private fun PreparedEmptyPreview() = PreparedPreview(PreparedMessagePreviewData.empty)

@Composable
private fun PreparedPreview(sheet: PreparedMessageSheet) {
    PingogramPreview {
        Column { PreparedMessageContent(sheet, remember { TextFieldState() }, onEvent = {}, onSend = {}) }
    }
}
