package dev.kyralabs.pingogram.feature.chat.ui

import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

/** [messageListParts]: the message list's slice changes only with what the list reads, not with bars or counts. */
class MessageListPartsTest {
    private val state = ChatUiState()

    @Test
    fun `a bar, a count or a link arriving leaves the list's slice equal`() {
        val later = state.copy(unreadCount = 4, groupMemberCount = 12, showsUpdateLink = true)

        assertEquals(state.messageListParts(), later.messageListParts())
    }

    @Test
    fun `what the list shows changes its slice`() {
        val selecting = state.copy(selection = MessageSelection(persistentSetOf(1L), persistentListOf()))

        assertNotEquals(state.messageListParts(), selecting.messageListParts())
    }
}
