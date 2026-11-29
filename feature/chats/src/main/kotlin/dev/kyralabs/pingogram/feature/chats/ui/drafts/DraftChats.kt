package dev.kyralabs.pingogram.feature.chats.ui.drafts

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.Chat
import dev.kyralabs.pingogram.core.domain.model.ChatListType
import dev.kyralabs.pingogram.core.domain.repository.ChatLockRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatRepository
import dev.kyralabs.pingogram.feature.chats.ui.shownDraft
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/**
 * The chats of the Drafts page (`REQUIREMENTS.md` FR-X16): every main or archived chat whose draft the chat list
 * shows ([drafts]), never a locked one, as in the chat list (`docs/adr/0029-locked-chats.md`); and [loaded], which
 * loads more of both lists as the page needs them ([showMore]), not the whole of both, as TDLib knows only the chats
 * loaded so far.
 */
class DraftChats
    @Inject
    constructor(
        private val chatRepository: ChatRepository,
        chatLock: ChatLockRepository,
    ) {
        /** The lists loaded to their end, or whose last page failed: every chat of theirs is known. */
        private val ended = MutableStateFlow<Set<ChatListType>>(emptySet())

        /** How many drafts the page wants: a page more each time it shows its last ones ([showMore]). */
        private val wanted = MutableStateFlow(PAGE)

        /** The chats with a draft the chat list shows, from both lists, newest draft first, then every change. */
        val drafts: Flow<List<Chat>> =
            combine(combine(LISTS.map(chatRepository::chatList)) { it.toList() }, chatLock.lockedChatIds) {
                lists,
                locked,
                ->
                lists
                    .flatMap { it }
                    .distinctBy { it.id }
                    .filterNot { it.id in locked }
                    .mapNotNull { chat -> chat.shownDraft?.let { chat to it.date } }
                    .sortedByDescending { it.second }
                    .map { it.first }
            }

        /** The page shows its last drafts: [loaded] loads on until a page more of them shows, or both lists end. */
        fun showMore() {
            wanted.update { it + PAGE }
        }

        /**
         * Once collected, false while the lists load, a page at a time from the one that reaches least far back, until
         * as many drafts as the page wants are settled, and again after each [showMore]; true once both lists ended.
         */
        val loaded: Flow<Boolean> =
            flow {
                emit(false)
                while (ended.value.size < LISTS.size) {
                    val want = wanted.value
                    if (settledDrafts() >= want) {
                        wanted.first { it > want }
                        continue
                    }
                    val list =
                        LISTS
                            .filterNot { it in ended.value }
                            .maxBy { chatRepository.chatList(it).first().reach(it) }
                    // Each page reaches the list's flow by itself.
                    val more = (chatRepository.loadChats(list) as? Outcome.Success)?.value == true
                    if (!more) ended.update { it + list }
                }
                emit(true)
            }

        /**
         * How many drafts no chat still to load can come before: a list goes newest first (a chat's place is its last
         * message's date, or its draft's if newer), so each knows every draft newer than the oldest chat it loaded.
         */
        private suspend fun settledDrafts(): Int {
            val known =
                LISTS
                    .filterNot { it in ended.value }
                    .maxOfOrNull { list -> chatRepository.chatList(list).first().reach(list) } ?: Long.MIN_VALUE
            return drafts.first().count { chat -> (chat.shownDraft?.date ?: Long.MIN_VALUE) >= known }
        }

        private companion object {
            val LISTS = listOf(ChatListType.Main, ChatListType.Archive)

            /** Drafts asked for at a time: more than a screen holds. */
            const val PAGE = 20
        }
    }

/**
 * How far back [list], these chats of it, reaches: when its oldest chat not pinned there was last active (its last
 * message, or its draft if newer, the date that places it); none loaded yet reaches nowhere.
 */
private fun List<Chat>.reach(list: ChatListType): Long {
    val last = lastOrNull { chat -> chat.positions.none { it.list == list && it.isPinned } } ?: return Long.MAX_VALUE
    return maxOf(last.lastMessage?.date ?: 0, last.draft?.date ?: 0)
}
