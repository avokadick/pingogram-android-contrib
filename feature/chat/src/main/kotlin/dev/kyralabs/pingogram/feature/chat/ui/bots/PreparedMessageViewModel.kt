package dev.kyralabs.pingogram.feature.chat.ui.bots

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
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
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.PreparedInlineMessage
import dev.kyralabs.pingogram.core.domain.repository.ChatRepository
import dev.kyralabs.pingogram.core.domain.repository.GroupRepository
import dev.kyralabs.pingogram.core.domain.repository.InlineBotRepository
import dev.kyralabs.pingogram.core.domain.repository.SearchRepository
import dev.kyralabs.pingogram.core.domain.repository.UserRepository
import dev.kyralabs.pingogram.core.navigation.PreparedMessageResult
import dev.kyralabs.pingogram.core.navigation.PreparedMessageRoute
import dev.kyralabs.pingogram.core.ui.text.UiText
import dev.kyralabs.pingogram.core.ui.text.fullName
import dev.kyralabs.pingogram.feature.chat.ui.forward.ChatTargets
import dev.kyralabs.pingogram.feature.chat.ui.forward.ForwardTarget
import dev.kyralabs.pingogram.feature.chat.ui.forward.TargetPreferences
import dev.kyralabs.pingogram.feature.chat.ui.inline.InlineResultEntry
import dev.kyralabs.pingogram.feature.chat.ui.share.ShareEvent
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The sheet of a message a bot prepared for its Mini App to share ([PreparedMessageRoute], `docs/adr/0044-mini-apps.md`
 * point 6): the message as Telegram gives it, the bot's inline result rather than the message it becomes, and the
 * chats it may go to ([ChatTargets]), only those of the kinds the bot allows where the user can write ([allows]). A
 * tap picks one chat, or unpicks it; only [ShareEvent.Send] sends the message there ([InlineBotRepository.send]), and
 * nothing is ever sent without it (Telegram's API terms).
 *
 * [closed] says how it ended, for the Mini App's answer to its page: sent, dismissed, a message it cannot show, or
 * a failure to read or send it. While it sends, the sheet takes no other event, dismissing included, so that the
 * answer says what came of it.
 */
@HiltViewModel
class PreparedMessageViewModel internal constructor(
    private val route: PreparedMessageRoute,
    private val inlineBots: InlineBotRepository,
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
        inlineBots: InlineBotRepository,
        chats: ChatRepository,
        search: SearchRepository,
        users: UserRepository,
        groups: GroupRepository,
        @Dispatcher(Default) dispatcher: CoroutineDispatcher = Dispatchers.Default,
        targetPreferences: TargetPreferences = TargetPreferences(),
    ) : this(
        savedStateHandle.toRoute<PreparedMessageRoute>(),
        inlineBots,
        chats,
        search,
        users,
        groups,
        dispatcher,
        targetPreferences,
    )

    private val chatTargets = ChatTargets(chats, search, users, groups, viewModelScope, preferences = targetPreferences)
    private val message = MutableStateFlow<PreparedInlineMessage?>(null)
    private val selected = MutableStateFlow<Long?>(null)
    private val sending = MutableStateFlow(false)
    private val closedState = MutableStateFlow<PreparedMessageClose?>(null)

    /** How the sheet ended; null while it shows. */
    val closed: StateFlow<PreparedMessageClose?> = closedState.asStateFlow()

    /** The sheet: the bot, its message once read, and the chats it may go to. */
    val sheet: StateFlow<PreparedMessageSheet> =
        flow {
            val prepared = message.filterNotNull().first()
            val entry = InlineResultEntry(prepared.queryId, prepared.result)
            val targets = chatTargets.targets(prepared.targets::allows)
            emitAll(
                combine(targets, selected, sending, users.user(route.botUserId)) { found, selected, sending, bot ->
                    PreparedMessageSheet(
                        botName = bot?.fullName(),
                        message = entry,
                        targets = found.targets,
                        selectedId = selected,
                        isSearching = found.isSearching,
                        isLoading = found.isLoading,
                        searchError = found.error,
                        isSending = sending,
                    )
                },
            )
        }.flowOn(dispatcher)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), PreparedMessageSheet())

    init {
        viewModelScope.launch {
            when (val found = inlineBots.preparedMessage(route.botUserId, route.preparedMessageId)) {
                is Outcome.Failure -> close(PreparedMessageClose.Failed(found.error))
                is Outcome.Success -> found.value?.let { message.value = it } ?: close(PreparedMessageClose.Unsupported)
            }
        }
    }

    /** Handles what the user does in the sheet. */
    fun onEvent(event: ShareEvent) {
        if (closedState.value != null || sending.value) return
        when (event) {
            is ShareEvent.QueryChanged -> chatTargets.setQuery(event.query)
            is ShareEvent.ToggleTarget -> selected.value = event.chatId.takeUnless { it == selected.value }
            ShareEvent.LoadMore -> chatTargets.loadMore()
            ShareEvent.Send -> send()
            ShareEvent.Dismiss -> close(PreparedMessageClose.Cancelled)
        }
    }

    /** Sends the message to the chat picked; nothing before it is read, or while no chat is picked. */
    private fun send() {
        val prepared = message.value ?: return
        val chatId = selected.value ?: return
        sending.value = true
        viewModelScope.launch {
            val sent = inlineBots.send(chatId, prepared.queryId, prepared.result.id)
            close(
                when (sent) {
                    is Outcome.Success -> PreparedMessageClose.Sent
                    is Outcome.Failure -> PreparedMessageClose.Failed(sent.error)
                },
            )
        }
    }

    private fun close(close: PreparedMessageClose) {
        closedState.value = close
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}

/**
 * The prepared message's sheet ([PreparedMessageViewModel]).
 *
 * @property botName the name of the bot that prepared the message, which composes the message it becomes; null until
 *   read.
 * @property message the message as the bot describes it, an inline result; null while it is read.
 * @property targets the chats it may go to: without a query Saved Messages first, then the main chat list; with one,
 *   the chats search found. Only chats of the kinds the bot allows, where the user can write.
 * @property selectedId the chat picked, which [ShareEvent.Send] sends it to; it stays picked while a search hides it.
 * @property isSearching the list shows what a query found rather than the chat list.
 * @property isLoading the list's first chats, or a query's results, are on their way.
 * @property searchError the search failed; shown in place of the results.
 * @property isSending the message is on its way to the chat picked; the sheet closes once it went or failed.
 */
@Immutable
data class PreparedMessageSheet(
    val botName: UiText? = null,
    val message: InlineResultEntry? = null,
    val targets: ImmutableList<ForwardTarget> = persistentListOf(),
    val selectedId: Long? = null,
    val isSearching: Boolean = false,
    val isLoading: Boolean = false,
    val searchError: DomainError? = null,
    val isSending: Boolean = false,
)

/** How the prepared message's sheet ended, which the Mini App answers its page with. */
sealed interface PreparedMessageClose {
    /** The message went to the chat picked. */
    data object Sent : PreparedMessageClose

    /** The user dismissed the sheet: nothing was sent. */
    data object Cancelled : PreparedMessageClose

    /** The message is of a kind Pingogram cannot show, so it was not offered: nothing was sent. */
    data object Unsupported : PreparedMessageClose

    /** The message could not be read, or not sent ([error]): nothing was sent. */
    data class Failed(
        val error: DomainError,
    ) : PreparedMessageClose
}

/**
 * The [PreparedMessageRoute] destination: the sheet for its [PreparedMessageViewModel], above the Mini App. Once it
 * ended, [onClose] gets how, for the Mini App's answer.
 */
@Composable
internal fun PreparedMessageSheetRoute(
    onClose: (PreparedMessageClose) -> Unit,
    viewModel: PreparedMessageViewModel = hiltViewModel(),
) {
    val sheet by viewModel.sheet.collectAsStateWithLifecycle()
    val closed by viewModel.closed.collectAsStateWithLifecycle()
    if (closed == null) PreparedMessageBottomSheet(sheet, viewModel::onEvent)
    val currentOnClose by rememberUpdatedState(onClose)
    LaunchedEffect(closed) { closed?.let { currentOnClose(it) } }
}

/**
 * How the sheet ended, for the Mini App beneath it ([PreparedMessageResult]); [notice] puts a failure's reason into
 * words. Telegram's own text of the failure goes with it where it gave one ([DomainError.Unknown]).
 */
internal fun PreparedMessageClose.toResult(notice: (DomainError) -> String): PreparedMessageResult =
    when (this) {
        PreparedMessageClose.Sent -> {
            PreparedMessageResult.Sent
        }

        PreparedMessageClose.Cancelled -> {
            PreparedMessageResult.Cancelled
        }

        PreparedMessageClose.Unsupported -> {
            PreparedMessageResult.Unsupported
        }

        is PreparedMessageClose.Failed -> {
            PreparedMessageResult.Failed(
                notice(error),
                (error as? DomainError.Unknown)?.message,
            )
        }
    }
