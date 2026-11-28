package dev.kyralabs.pingogram.feature.chats.ui.unanswered

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.common.time.WallClock
import dev.kyralabs.pingogram.core.domain.model.Chat
import dev.kyralabs.pingogram.core.domain.model.ChatListType
import dev.kyralabs.pingogram.core.domain.repository.ChatLockRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatRepository
import dev.kyralabs.pingogram.core.domain.repository.UnansweredDismissalRepository
import dev.kyralabs.pingogram.core.domain.repository.UnansweredSettingsRepository
import dev.kyralabs.pingogram.core.domain.repository.UserRepository
import dev.kyralabs.pingogram.feature.chats.ui.userId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject

/**
 * The chats of the Unanswered page (`REQUIREMENTS.md` FR-X22), as [UnansweredRule] picks them from the main list
 * (archived chats are not in it), the longest waiting first; and [loaded], which loads the rest of the main list, as
 * TDLib knows only the chats loaded so far.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class UnansweredChats
    @Inject
    constructor(
        private val chatRepository: ChatRepository,
        private val userRepository: UserRepository,
        private val chatLock: ChatLockRepository,
        private val dismissals: UnansweredDismissalRepository,
        private val settings: UnansweredSettingsRepository,
        private val clock: WallClock,
    ) {
        /** The unanswered chats, the oldest last message first, then every change and every minute. */
        val chats: Flow<List<Chat>> = chatsAt(clock.minutes)

        /** [chats] as of each of [minutes], for a reader that already reads the minute. */
        private fun chatsAt(minutes: Flow<Instant>): Flow<List<Chat>> =
            combine(
                chatRepository.chatList(ChatListType.Main),
                combine(userRepository.profiles, userRepository.myUserId, ::Pair),
                combine(chatLock.lockedChatIds, dismissals.dismissed, ::Pair),
                settings.settings,
                minutes,
            ) { list, (users, me), (locked, dismissed), unanswered, now ->
                val rule = UnansweredRule(me, locked, dismissed, unanswered.afterDays, now)
                list
                    .filter { chat -> rule.matches(chat, chat.userId?.let(users::get)) }
                    .sortedBy { it.lastMessage?.date }
            }

        /**
         * Whether the Chats tab's header offers the page: its button is on (Settings → Chats) and a chat among those
         * loaded is unanswered as of each of [minutes], the minute the chat list already reads.
         */
        fun offeredAt(minutes: Flow<Instant>): Flow<Boolean> =
            settings.settings
                .map { it.showButton }
                .distinctUntilChanged()
                .flatMapLatest { shown -> if (shown) chatsAt(minutes).map { it.isNotEmpty() } else flowOf(false) }
                .distinctUntilChanged()

        /**
         * Once collected, false while more of the main list loads, page by page, until the list ends, a page fails, or
         * the chats loaded reach back past [UnansweredRule.MAX_AGE]: the list goes newest first, so none after them is
         * offered; then true.
         */
        val loaded: Flow<Boolean> =
            flow {
                emit(false)
                val cutoff = clock.now().epochSecond - UnansweredRule.MAX_AGE.inWholeSeconds
                // Each page reaches the list's flow by itself.
                while (!chatRepository.chatList(ChatListType.Main).first().reachesBefore(cutoff)) {
                    val more = (chatRepository.loadChats(ChatListType.Main) as? Outcome.Success)?.value == true
                    if (!more) break
                }
                emit(true)
            }
    }

/**
 * Whether the last chat of this list not pinned there was last active (its last message, or a newer draft, which also
 * places it) before [epochSecond]: every chat after it in the list was too.
 */
private fun List<Chat>.reachesBefore(epochSecond: Long): Boolean {
    val last = lastOrNull { chat -> chat.positions.none { it.list == ChatListType.Main && it.isPinned } }
    if (last == null) return false
    return maxOf(last.lastMessage?.date ?: 0, last.draft?.date ?: 0) < epochSecond
}
