package dev.kyralabs.pingogram.feature.chat.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.DpRect
import dev.kyralabs.pingogram.core.domain.model.FormattedText
import dev.kyralabs.pingogram.core.domain.model.MessageContent
import dev.kyralabs.pingogram.core.ui.text.UiText
import dev.kyralabs.pingogram.core.ui.theme.PingogramTheme
import dev.kyralabs.pingogram.feature.chat.R
import dev.kyralabs.pingogram.feature.chat.ui.preview.ChatPreviewData
import dev.kyralabs.pingogram.feature.chat.ui.preview.PinnedPreviewData
import dev.kyralabs.pingogram.feature.chat.ui.preview.TranslationPreviewData
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The conversation's top bars float over the messages in one stack (`docs/DESIGN_SYSTEM.md` §6): the messages scroll
 * under it, the oldest clears it at the top of the list, and a bar showing or hiding leaves the list where it was.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = COMPACT)
class TopBarsFloatingTest {
    @get:Rule(order = 0)
    val componentActivity = ComponentActivityRegistration()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var state by mutableStateOf(longChat().copy(pinnedBar = PinnedPreviewData.many))

    @Test
    fun `messages scroll under the bar, and the oldest clears it at the top of the list`() {
        setScreen()
        val bar = bounds(TOP_BARS_TEST_TAG)

        val underBar = messageBounds().filter { it.overlaps(bar) }
        composeRule.onNodeWithTag(MESSAGE_LIST_TEST_TAG).performScrollToIndex(lastIndex())
        val oldest = composeRule.onNodeWithText(OLDEST, useUnmergedTree = true).getBoundsInRoot()

        assertTrue("Some messages pass under the bar", underBar.isNotEmpty())
        assertTrue("The oldest message ${oldest.top} clears the bar's bottom ${bar.bottom}", oldest.top >= bar.bottom)
    }

    @Test
    fun `the bar showing or hiding leaves the list where it was, and its room goes with it`() {
        setScreen()
        val bar = bounds(TOP_BARS_TEST_TAG)
        val newestWithBar = composeRule.onNodeWithText(NEWEST, useUnmergedTree = true).getBoundsInRoot()

        state = state.copy(pinnedBar = null)
        composeRule.waitForIdle()
        val newestWithoutBar = composeRule.onNodeWithText(NEWEST, useUnmergedTree = true).getBoundsInRoot()
        composeRule.onNodeWithTag(MESSAGE_LIST_TEST_TAG).performScrollToIndex(lastIndex())
        val oldestWithoutBar = composeRule.onNodeWithText(OLDEST, useUnmergedTree = true).getBoundsInRoot()
        state = state.copy(pinnedBar = PinnedPreviewData.many)
        composeRule.waitForIdle()
        val oldestWithBarAgain = composeRule.onNodeWithText(OLDEST, useUnmergedTree = true).getBoundsInRoot()

        assertEquals(newestWithBar, newestWithoutBar)
        assertTrue("Without the bar the oldest message rises into its room", oldestWithoutBar.top < bar.bottom)
        assertEquals(oldestWithoutBar, oldestWithBarAgain)
    }

    @Test
    fun `the bars stack, the list's room follows the whole stack, and a bar joining it moves no message`() {
        setScreen()
        val pinnedOnly = bounds(TOP_BARS_TEST_TAG)
        val newestBefore = composeRule.onNodeWithText(NEWEST, useUnmergedTree = true).getBoundsInRoot()

        state = state.copy(translateBar = TranslationPreviewData.barOff)
        composeRule.waitForIdle()
        val stack = bounds(TOP_BARS_TEST_TAG)
        val newestAfter = composeRule.onNodeWithText(NEWEST, useUnmergedTree = true).getBoundsInRoot()
        composeRule.onNodeWithTag(MESSAGE_LIST_TEST_TAG).performScrollToIndex(lastIndex())
        val oldest = composeRule.onNodeWithText(OLDEST, useUnmergedTree = true).getBoundsInRoot()

        assertTrue("The translate bar joins the stack", stack.bottom > pinnedOnly.bottom)
        assertEquals(newestBefore, newestAfter)
        assertTrue(
            "The oldest message ${oldest.top} clears the stack's bottom ${stack.bottom}",
            oldest.top >= stack.bottom,
        )
    }

    private fun setScreen() {
        composeRule.setContent {
            PingogramTheme(dynamicColor = false) { ChatScreen(state = state, onEvent = {}, onBack = {}) }
        }
        composeRule.waitForIdle()
    }

    private fun bounds(tag: String): DpRect = composeRule.onNodeWithTag(tag).getBoundsInRoot()

    private fun messageBounds(): List<DpRect> =
        composeRule
            .onAllNodesWithText(MESSAGE, substring = true, useUnmergedTree = true)
            .fetchSemanticsNodes()
            .map { it.boundsInRoot.toDpRect() }

    private fun lastIndex(): Int = (state.content as ChatContent.Content).items.lastIndex

    private fun DpRect.overlaps(other: DpRect): Boolean =
        left < other.right && other.left < right && top < other.bottom && other.top < bottom

    private fun Rect.toDpRect(): DpRect =
        with(composeRule.density) { DpRect(left.toDp(), top.toDp(), right.toDp(), bottom.toDp()) }

    /** [MESSAGES] incoming messages, "Message 1" the newest, after a date. */
    private fun longChat(): ChatUiState {
        val today = UiText.resource(R.string.chat_date_today)
        val items =
            (1..MESSAGES).map { index -> bubble((MESSAGES - index + 1).toLong(), "$MESSAGE$index") } +
                ChatItem.DateSeparator(epochDay = 1, date = today)
        return ChatUiState(
            header = ChatPreviewData.groupChat.header,
            content =
                ChatContent.Content(
                    items.toImmutableList(),
                    reachedStart = true,
                    isLoadingOlder = false,
                    olderError = null,
                    reachedEnd = true,
                ),
        )
    }

    private fun bubble(
        id: Long,
        text: String,
    ): ChatItem.Bubble {
        val formatted = FormattedText(text, persistentListOf())
        return ChatItem.Bubble(
            id = id,
            isOutgoing = false,
            position = GroupPosition.Single,
            sender = UiText.Plain("Ada"),
            senderId = 2,
            showsSenderName = false,
            avatar = null,
            hasAvatarColumn = false,
            time = "9:41 AM",
            isEdited = false,
            status = null,
            forwardedFrom = null,
            reply = null,
            content = MessageContent.Text(formatted, linkPreview = null),
            contentLabel = null,
            text = formatted,
            spoilersRevealed = false,
            linkPreview = null,
            reactions = persistentListOf(),
            date = UiText.resource(R.string.chat_date_today),
        )
    }

    private companion object {
        const val MESSAGES = 40
        const val MESSAGE = "Message "
        const val NEWEST = "Message 1"
        const val OLDEST = "Message 40"
    }
}
