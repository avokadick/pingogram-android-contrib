package dev.kyralabs.pingogram.feature.chat.ui.bookmarks

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kyralabs.pingogram.core.ui.text.errorMessage
import dev.kyralabs.pingogram.core.ui.text.isDebuggable
import dev.kyralabs.pingogram.feature.chat.R
import dev.kyralabs.pingogram.feature.chat.ui.BookmarkEvent
import dev.kyralabs.pingogram.feature.chat.ui.OnDemand
import dev.kyralabs.pingogram.feature.chat.ui.viewModelOrNull
import kotlinx.coroutines.launch

/** The bookmark sheet of [viewModel] while it shows, and what it says in the conversation's snackbars. */
@Composable
internal fun BookmarkSheetHost(
    viewModel: BookmarkSheetViewModel,
    snackbarHostState: SnackbarHostState,
) {
    val sheet by viewModel.sheet.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val details = isDebuggable()
    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            // Snackbars queue up; later effects must not wait for them.
            launch {
                val text =
                    when (effect) {
                        BookmarkEffect.Saved -> resources.getString(R.string.bookmark_saved)
                        BookmarkEffect.Removed -> resources.getString(R.string.bookmark_removed)
                        is BookmarkEffect.ShowError -> errorMessage(resources, effect.error, details)
                    }
                snackbarHostState.showSnackbar(text)
            }
        }
    }
    sheet?.let { BookmarkSheet(it, viewModel::onEvent) }
}

/**
 * [BookmarkSheetHost] for chat [chatId], its view model made once a bookmark event first asks for it ([OnDemand]).
 */
@Composable
internal fun BookmarkSheetOnDemand(
    bookmarks: OnDemand<BookmarkEvent>,
    chatId: Long,
    snackbarHostState: SnackbarHostState,
) {
    val viewModel =
        bookmarks.viewModelOrNull(
            create = {
                hiltViewModel<BookmarkSheetViewModel, BookmarkSheetViewModel.Factory>(key = "bookmark-$chatId") {
                    it.create(chatId)
                }
            },
            deliver = BookmarkSheetViewModel::onEvent,
        ) ?: return
    BookmarkSheetHost(viewModel, snackbarHostState)
}
