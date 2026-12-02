package dev.kyralabs.pingogram.feature.chat.ui

import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.ChatType
import dev.kyralabs.pingogram.core.domain.model.InlineResult
import dev.kyralabs.pingogram.core.domain.model.PreparedInlineMessage
import dev.kyralabs.pingogram.core.domain.model.SwitchInlineTarget
import dev.kyralabs.pingogram.core.domain.model.UserType
import dev.kyralabs.pingogram.core.navigation.PreparedMessageRoute
import dev.kyralabs.pingogram.core.ui.text.UiText
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.ADA
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.BASIC_GROUP_ID
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.GROUP_CHAT
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.ME
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.basicGroup
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.chat
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.groupChat
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.user
import dev.kyralabs.pingogram.feature.chat.ui.bots.PreparedMessageClose
import dev.kyralabs.pingogram.feature.chat.ui.bots.PreparedMessageViewModel
import dev.kyralabs.pingogram.feature.chat.ui.inline.InlineResultEntry
import dev.kyralabs.pingogram.feature.chat.ui.share.ShareEvent
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The sheet of a message a bot prepared for its Mini App (`PreparedMessageRoute`, `docs/adr/0044-mini-apps.md` point
 * 6): the bot's result previewed, only the chats of the kinds it allows, one picked, sent only by Send; how it ended
 * for the page's answer.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class PreparedMessageViewModelTest : ChatViewModelHarness() {
    private fun TestScope.sheet(targets: SwitchInlineTarget.ChosenChat = ANY_CHAT): PreparedMessageViewModel {
        users.setUsers(user(ME), user(ADA), user(BOT, type = UserType.Bot))
        val channel = chat(id = CHANNEL, type = ChatType.Supergroup(9, isChannel = true), title = "News")
        chats.mainList.value = listOf(chat(ADA, title = "Ada"), groupChat, chat(id = BOT, title = "Pizza"), channel)
        groups.basicGroupMap.value = mapOf(BASIC_GROUP_ID to basicGroup(3))
        inlineBots.onPrepared = { _, _ -> Outcome.Success(PreparedInlineMessage(QUERY_ID, ARTICLE, targets)) }
        val viewModel =
            PreparedMessageViewModel(
                route = PreparedMessageRoute(BOT, PREPARED_ID),
                inlineBots = inlineBots,
                chats = chats,
                search = search,
                users = users,
                groups = groups,
                dispatcher = StandardTestDispatcher(testScheduler),
            )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.sheet.collect {} }
        runCurrent()
        return viewModel
    }

    private fun TestScope.send(
        viewModel: PreparedMessageViewModel,
        vararg events: ShareEvent,
    ) {
        events.forEach(viewModel::onEvent)
        runCurrent()
    }

    @Test
    fun `previews the bot's result and offers only the chats of the kinds it allows`() =
        runViewModelTest {
            val viewModel =
                sheet(SwitchInlineTarget.ChosenChat(users = false, bots = true, groups = true, channels = true))

            val sheet = viewModel.sheet.value
            assertEquals(InlineResultEntry(QUERY_ID, ARTICLE), sheet.message)
            assertEquals(UiText.Plain("User $BOT"), sheet.botName)
            assertEquals(listOf(GROUP_CHAT, BOT), sheet.targets.map { it.chatId })
            assertNull(viewModel.closed.value)
        }

    @Test
    fun `a tap picks one chat, another tap moves or drops the pick, and nothing is sent without Send`() =
        runViewModelTest {
            val viewModel = sheet()

            send(viewModel, ShareEvent.ToggleTarget(ADA), ShareEvent.ToggleTarget(GROUP_CHAT))
            assertEquals(GROUP_CHAT, viewModel.sheet.value.selectedId)
            send(viewModel, ShareEvent.ToggleTarget(GROUP_CHAT))
            assertNull(viewModel.sheet.value.selectedId)
            send(viewModel, ShareEvent.Send)

            assertTrue(inlineBots.sent.isEmpty())
            assertNull(viewModel.closed.value)
        }

    @Test
    fun `Send sends the bot's result to the chat picked, and the sheet ends sent`() =
        runViewModelTest {
            val viewModel = sheet()

            send(viewModel, ShareEvent.ToggleTarget(ADA), ShareEvent.Send)

            assertEquals(
                listOf(ADA to (QUERY_ID to ARTICLE.id)),
                inlineBots.sent.map {
                    it.chatId to
                        (it.queryId to it.resultId)
                },
            )
            assertEquals(PreparedMessageClose.Sent, viewModel.closed.value)
        }

    @Test
    fun `a failed send ends the sheet with its error, and while it sends the sheet cannot be dismissed`() =
        runViewModelTest {
            val viewModel = sheet()
            val answer = CompletableDeferred<Outcome<Unit>>()
            inlineBots.onSend = { answer.await() }

            send(viewModel, ShareEvent.ToggleTarget(ADA), ShareEvent.Send)
            assertTrue(viewModel.sheet.value.isSending)
            send(viewModel, ShareEvent.Dismiss, ShareEvent.Send)
            assertNull(viewModel.closed.value)
            answer.complete(Outcome.Failure(DomainError.SendingNotAllowed))
            runCurrent()

            assertEquals(PreparedMessageClose.Failed(DomainError.SendingNotAllowed), viewModel.closed.value)
            assertEquals(1, inlineBots.sent.size)
        }

    @Test
    fun `dismissing it ends the sheet cancelled, and nothing is sent`() =
        runViewModelTest {
            val viewModel = sheet()

            send(viewModel, ShareEvent.ToggleTarget(ADA), ShareEvent.Dismiss, ShareEvent.Send)

            assertEquals(PreparedMessageClose.Cancelled, viewModel.closed.value)
            assertTrue(inlineBots.sent.isEmpty())
        }

    @Test
    fun `a message that cannot be read, or not shown, ends the sheet at once`() =
        runViewModelTest {
            inlineBots.onPrepared = { _, _ -> Outcome.Failure(DomainError.Network) }
            val unread = sheetWithoutMessage()
            inlineBots.onPrepared = { _, _ -> Outcome.Success(null) }
            val unshown = sheetWithoutMessage()

            assertEquals(PreparedMessageClose.Failed(DomainError.Network), unread.closed.value)
            assertEquals(PreparedMessageClose.Unsupported, unshown.closed.value)
            assertNull(unread.sheet.value.message)
        }

    private fun TestScope.sheetWithoutMessage(): PreparedMessageViewModel {
        val viewModel =
            PreparedMessageViewModel(
                PreparedMessageRoute(BOT, PREPARED_ID),
                inlineBots,
                chats,
                search,
                users,
                groups,
                StandardTestDispatcher(testScheduler),
            )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.sheet.collect {} }
        runCurrent()
        return viewModel
    }

    private companion object {
        const val BOT = 40L
        const val QUERY_ID = 77L
        const val PREPARED_ID = "msg-1"
        const val CHANNEL = -1_000_000_000_009L
        val ARTICLE = InlineResult.Article("ar", "", "Pizza", "Order shared", null)
        val ANY_CHAT = SwitchInlineTarget.ChosenChat(users = true, bots = true, groups = true, channels = true)
    }
}
