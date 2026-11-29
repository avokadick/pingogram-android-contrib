package dev.kyralabs.pingogram.core.domain.model

import kotlinx.collections.immutable.persistentListOf

/**
 * The private chat with this user as a list shows it before TDLib made it: TDLib gives a private chat its user's id,
 * names it after them and shows their photo, and it holds nothing yet. It is not on the device until it is opened
 * (`ChatRepository.privateChat`), so a list of many people asks TDLib for none of their chats.
 */
fun User.toPrivateChat(): Chat =
    Chat(
        id = id,
        type = ChatType.Private(userId = id),
        title = listOf(firstName, lastName).filter { it.isNotBlank() }.joinToString(" "),
        photo = profilePhoto,
        lastMessage = null,
        positions = persistentListOf(),
        unreadCount = 0,
        unreadMentionCount = 0,
        unreadReactionCount = 0,
        lastReadInboxMessageId = 0,
        lastReadOutboxMessageId = 0,
        isMarkedAsUnread = false,
        isMuted = false,
        draft = null,
        hasProtectedContent = false,
        messageAutoDeleteTime = 0,
        permissions = ChatPermissions.All,
    )
