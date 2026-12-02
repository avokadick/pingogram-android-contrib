package dev.kyralabs.pingogram.feature.chat.ui.bots

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.kyralabs.pingogram.core.common.Dispatcher
import dev.kyralabs.pingogram.core.common.PingogramDispatchers.Default
import dev.kyralabs.pingogram.core.domain.model.Chat
import dev.kyralabs.pingogram.core.domain.model.ChatType
import dev.kyralabs.pingogram.core.domain.model.FormattedText
import dev.kyralabs.pingogram.core.domain.model.SharedContent
import dev.kyralabs.pingogram.core.domain.model.SwitchInlineTarget
import dev.kyralabs.pingogram.core.domain.model.User
import dev.kyralabs.pingogram.core.domain.model.UserType
import dev.kyralabs.pingogram.core.domain.model.WriteAccess
import dev.kyralabs.pingogram.core.domain.repository.ChatRepository
import dev.kyralabs.pingogram.core.domain.repository.GroupRepository
import dev.kyralabs.pingogram.core.domain.repository.SearchRepository
import dev.kyralabs.pingogram.core.domain.repository.UserRepository
import dev.kyralabs.pingogram.core.navigation.SwitchInlineRoute
import dev.kyralabs.pingogram.feature.chat.ui.BotButtonEvent
import dev.kyralabs.pingogram.feature.chat.ui.forward.ChatTargets
import dev.kyralabs.pingogram.feature.chat.ui.forward.TargetPreferences
import dev.kyralabs.pingogram.feature.chat.ui.share.ShareClose
import dev.kyralabs.pingogram.feature.chat.ui.share.ShareInbox
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * The chat picker of a Mini App's inline query switch ([SwitchInlineRoute], `docs/adr/0044-mini-apps.md` point 6): the
 * switch-inline button's sheet ([SwitchInlineChatsSheet]) with the chats where the user can write, of the kinds the
 * route allows ([allows]), locked chats not opened with the passcode left out ([TargetPreferences]). The chat picked
 * gets the route's "@bot query" from [ShareInbox], which its conversation puts into the composer, nothing sent, and
 * opens ([ShareClose.OpenChat]); dismissing it closes the sheet ([ShareClose.Done]).
 */
@HiltViewModel
class SwitchInlineViewModel internal constructor(
    route: SwitchInlineRoute,
    private val inbox: ShareInbox,
    chats: ChatRepository,
    search: SearchRepository,
    users: UserRepository,
    groups: GroupRepository,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
    targetPreferences: TargetPreferences = TargetPreferences(),
) : ViewModel() {
    @Inject
    internal constructor(
        savedStateHandle: SavedStateHandle,
        inbox: ShareInbox,
        chats: ChatRepository,
        search: SearchRepository,
        users: UserRepository,
        groups: GroupRepository,
        @Dispatcher(Default) dispatcher: CoroutineDispatcher = Dispatchers.Default,
        targetPreferences: TargetPreferences = TargetPreferences(),
    ) : this(
        savedStateHandle.toRoute<SwitchInlineRoute>(),
        inbox,
        chats,
        search,
        users,
        groups,
        dispatcher,
        targetPreferences,
    )

    private val text = route.text
    private val target = SwitchInlineTarget.ChosenChat(route.users, route.bots, route.groups, route.channels)
    private val chatTargets = ChatTargets(chats, search, users, groups, viewModelScope, preferences = targetPreferences)

    private val closedState = MutableStateFlow<ShareClose?>(null)

    /** How the sheet closed; null while it shows. */
    val closed: StateFlow<ShareClose?> = closedState.asStateFlow()

    /** The sheet: the query and the chats it may go to. */
    val sheet: StateFlow<SwitchInlineSheet> =
        chatTargets
            .targets(target::allows)
            .map { found ->
                SwitchInlineSheet(text, found.targets, found.isSearching, found.isLoading, found.error)
            }.flowOn(dispatcher)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SwitchInlineSheet(text))

    /** Handles what the user does in the sheet: the picker's events of [BotButtonEvent]. */
    fun onEvent(event: BotButtonEvent) {
        if (closedState.value != null) return
        when (event) {
            is BotButtonEvent.SearchChats -> chatTargets.setQuery(event.query)
            BotButtonEvent.LoadMoreChats -> chatTargets.loadMore()
            is BotButtonEvent.PickChat -> pick(event.chatId)
            BotButtonEvent.DismissChats -> closedState.value = ShareClose.Done
            else -> Unit
        }
    }

    private fun pick(chatId: Long) {
        inbox.deliver(chatId, SharedContent(text = FormattedText(text, persistentListOf())))
        closedState.value = ShareClose.OpenChat(chatId)
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

/**
 * The [SwitchInlineRoute] destination: the picker ([SwitchInlineChatsSheet]) for its [SwitchInlineViewModel], over the
 * screen it was opened from. Once the sheet closed, [onClose] leaves the destination, or [onOpenChat] opens the chat
 * picked, where the query waits in the composer.
 */
@Composable
internal fun SwitchInlineSheetRoute(
    onClose: () -> Unit,
    onOpenChat: (chatId: Long) -> Unit,
    viewModel: SwitchInlineViewModel = hiltViewModel(),
) {
    val sheet by viewModel.sheet.collectAsStateWithLifecycle()
    val closed by viewModel.closed.collectAsStateWithLifecycle()
    if (closed == null) SwitchInlineChatsSheet(sheet, viewModel::onEvent)
    val currentOnClose by rememberUpdatedState(onClose)
    val currentOnOpenChat by rememberUpdatedState(onOpenChat)
    LaunchedEffect(closed) {
        when (val close = closed) {
            null -> Unit
            ShareClose.Done -> currentOnClose()
            is ShareClose.OpenChat -> currentOnOpenChat(close.chatId)
        }
    }
}

/** Whether [chat] may get the query: one where the user can write, of the kinds this allows; never a secret chat. */
internal fun SwitchInlineTarget.ChosenChat.allows(
    chat: Chat,
    access: WriteAccess,
    user: User?,
): Boolean =
    access == WriteAccess.Allowed &&
        when (val type = chat.type) {
            is ChatType.Private -> if (user?.type == UserType.Bot) bots else users
            is ChatType.BasicGroup -> groups
            is ChatType.Supergroup -> if (type.isChannel) channels else groups
            is ChatType.Secret -> false
        }
