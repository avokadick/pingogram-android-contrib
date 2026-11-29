package dev.kyralabs.pingogram.feature.chat.ui

import dev.kyralabs.pingogram.core.domain.model.Message
import dev.kyralabs.pingogram.core.domain.model.MessageContent
import dev.kyralabs.pingogram.core.domain.model.Photo
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.message
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.text
import kotlinx.collections.immutable.persistentListOf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

/**
 * [ChatItemMapper]'s keys: unique in every emission, as the list requires, though the history goes by message id and
 * its dates need not (imported history, a failed or offline-sent message), and an album can be cut in two.
 */
class ChatItemMapperTest {
    private val formatter = ChatTimeFormatter(ZoneOffset.UTC, Locale.US, is24HourClock = false, FakeTimePatterns())

    private fun items(vararg messages: Message): List<ChatItem> =
        ChatItemMapper().map(
            ItemSources(
                chat = ChatFixtures.chat(),
                messages = MessageState(ChatFixtures.history(*messages), emptyMap(), emptySet()),
                people = ChatPeople(users = emptyMap(), myUserId = null, chats = emptyMap()),
                unreadAfterId = NO_UNREAD_DIVIDER,
                today = TODAY,
                timeFormatter = formatter,
            ),
        )

    @Test
    fun `days out of the ids' order get a separator wherever the day changes, every key once`() {
        // By id, the second day, the first, the second, the first: imported history keeps its own dates.
        val items =
            items(
                message(1, date = DAY_2),
                message(2, date = DAY_1),
                message(3, date = DAY_2),
                message(4, date = DAY_1),
            )

        assertUniqueKeys(items)
        val first = LocalDate.ofInstant(DAY_1, ZoneOffset.UTC).toEpochDay()
        val second = first + 1
        // Newest first: the first time a day shows keeps its plain key, the repeat adds the item it heads.
        assertEquals(
            listOf<Any>(4L, "date:$first", 3L, "date:$second", 2L, "date:$first:2", 1L, "date:$second:1"),
            items.map { it.key },
        )
    }

    @Test
    fun `an album id in two runs with another message between is two bubbles, the first keyed by the album`() {
        val items = items(photo(1, album = 9), photo(2, album = 9), message(3), photo(4, album = 9))

        assertUniqueKeys(items)
        assertEquals(listOf<Any>("album:9", 3L, "album:9:2"), items.filterIsInstance<ChatItem.Bubble>().map { it.key })
    }

    @Test
    fun `the usual history keeps its keys, the message id, the album and the day`() {
        val items = items(photo(1, album = 9), photo(2, album = 9), message(3))

        assertUniqueKeys(items)
        val day = LocalDate.ofInstant(ChatFixtures.NOW, ZoneOffset.UTC).toEpochDay()
        assertEquals(listOf<Any>(3L, "album:9", "date:$day"), items.map { it.key })
    }

    private fun photo(
        id: Long,
        album: Long,
    ) = message(
        id,
        mediaAlbumId = album,
        content =
            MessageContent.Photo(
                photo = Photo(sizes = persistentListOf(), minithumbnail = null),
                caption = text(""),
                hasSpoiler = false,
                isSecret = false,
                showCaptionAboveMedia = false,
            ),
    )

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 10, 18)
        val DAY_1: Instant = Instant.parse("2026-10-15T12:00:00Z")
        val DAY_2: Instant = Instant.parse("2026-10-16T12:00:00Z")
    }
}

/** The list's keys are unique, as `LazyColumn` requires: it throws on a repeated one. */
internal fun assertUniqueKeys(items: List<ChatItem>) {
    val keys = items.map { it.key }
    assertEquals(keys.toSet().size, keys.size, "Repeated keys in $keys")
}
