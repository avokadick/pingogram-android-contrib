package dev.kyralabs.pingogram.feature.chat.ui

import kotlinx.collections.immutable.persistentListOf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** [untilMessagesShow]: the content waits as loading until the messages may show, then shows as it is. */
class MessagesAfterEnterTest {
    private val loaded =
        ChatUiState(
            content =
                ChatContent.Content(
                    persistentListOf(),
                    reachedStart = true,
                    isLoadingOlder = false,
                    olderError = null,
                ),
        )

    @Test
    fun `before the messages may show the content still loads, then it shows as it is`() {
        assertEquals(ChatContent.Loading, loaded.untilMessagesShow(showsMessages = false).content)
        assertEquals(loaded, loaded.untilMessagesShow(showsMessages = true))
    }
}
