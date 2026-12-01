package dev.kyralabs.pingogram.feature.chats.ui

/**
 * What a tap on a chat in the list, or on a topic its row names, opens: the chat, at the keyword match its row shows
 * ([keywordMessages]) if any, or the topic; nothing while selecting, where the tap selects the chat or not
 * ([selection]). The screen asks it in the tap's own frame and opens the answer at once, rather than through the view
 * model's effects a dispatch later (`docs/audit/smoothness-audit-2026-12.md`, F12).
 */
class ChatTaps internal constructor(
    private val selection: SelectedChats,
    private val shownChatIds: () -> Set<Long>,
    private val keywordMessages: () -> Map<Long, Long>,
) {
    /** What [event]'s tap opens; null while selecting. */
    fun open(event: ChatListEvent.ChatClicked): ChatListEffect.OpenChat? {
        var open: ChatListEffect.OpenChat? = null
        selection.tap(event.chatId, shownChatIds()) {
            val messageId = keywordMessages()[event.chatId].takeIf { event.topicId == null }
            open = ChatListEffect.OpenChat(event.chatId, messageId, event.topicId)
        }
        return open
    }
}
