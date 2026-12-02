package dev.kyralabs.pingogram.feature.chat.ui

import dev.kyralabs.pingogram.core.domain.model.ChatType
import dev.kyralabs.pingogram.core.domain.model.UserType
import dev.kyralabs.pingogram.core.navigation.SwitchInlineRoute
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.ADA
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.BASIC_GROUP_ID
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.GROUP_CHAT
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.ME
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.basicGroup
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.chat
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.groupChat
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.user
import dev.kyralabs.pingogram.feature.chat.ui.bots.SwitchInlineViewModel
import dev.kyralabs.pingogram.feature.chat.ui.forward.TargetPreferences
import dev.kyralabs.pingogram.feature.chat.ui.share.ShareClose
import dev.kyralabs.pingogram.feature.chat.ui.share.ShareInbox
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * The chat picker of a Mini App's inline query switch (`SwitchInlineRoute`, `docs/adr/0044-mini-apps.md` point 6):
 * only the chats of the kinds the page allows, where the user can write; the chat picked gets the query in its
 * composer, nothing sent, and opens; dismissing it delivers nothing.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SwitchInlineViewModelTest : ChatViewModelHarness() {
    private val inbox = ShareInbox()

    private fun TestScope.picker(
        route: SwitchInlineRoute = SwitchInlineRoute(TEXT),
        hiddenChats: Set<Long> = emptySet(),
    ): SwitchInlineViewModel {
        users.setUsers(user(ME), user(ADA), user(OTHER_BOT, type = UserType.Bot))
        val channel = chat(id = CHANNEL, type = ChatType.Supergroup(9, isChannel = true), title = "News")
        chats.mainList.value = listOf(chat(ADA, title = "Ada"), groupChat, chat(id = OTHER_BOT, title = "Bot"), channel)
        groups.basicGroupMap.value = mapOf(BASIC_GROUP_ID to basicGroup(3))
        val viewModel =
            SwitchInlineViewModel(
                route = route,
                inbox = inbox,
                chats = chats,
                search = search,
                users = users,
                groups = groups,
                dispatcher = StandardTestDispatcher(testScheduler),
                targetPreferences = TargetPreferences(hidden = flowOf(hiddenChats)),
            )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.sheet.collect {} }
        runCurrent()
        return viewModel
    }

    private fun TestScope.send(
        viewModel: SwitchInlineViewModel,
        event: BotButtonEvent,
    ) {
        viewModel.onEvent(event)
        runCurrent()
    }

    @Test
    fun `offers only the chats of the kinds the page allows, where the user can write`() =
        runViewModelTest {
            val viewModel = picker(SwitchInlineRoute(TEXT, users = true, bots = false, groups = true, channels = false))

            assertEquals(
                listOf(ADA, GROUP_CHAT),
                viewModel.sheet.value.targets
                    .map { it.chatId },
            )
            assertEquals(TEXT, viewModel.sheet.value.query)
            assertNull(viewModel.closed.value)
        }

    @Test
    fun `offers bots where the page allows them, and leaves locked chats out`() =
        runViewModelTest {
            val viewModel = picker(hiddenChats = setOf(ADA))

            assertEquals(
                listOf(GROUP_CHAT, OTHER_BOT),
                viewModel.sheet.value.targets
                    .map { it.chatId },
            )
        }

    @Test
    fun `the chat picked gets the query in its composer, unsent, and opens`() =
        runViewModelTest {
            val viewModel = picker()

            send(viewModel, BotButtonEvent.PickChat(GROUP_CHAT))
            send(viewModel, BotButtonEvent.PickChat(ADA))

            assertEquals(ShareClose.OpenChat(GROUP_CHAT), viewModel.closed.value)
            assertEquals(
                TEXT,
                inbox
                    .deliveredTo(GROUP_CHAT)
                    .first()
                    ?.text
                    ?.text,
            )
            assertNull(inbox.deliveredTo(ADA).first())
        }

    @Test
    fun `dismissing it closes the sheet and delivers nothing`() =
        runViewModelTest {
            val viewModel = picker()

            send(viewModel, BotButtonEvent.DismissChats)
            send(viewModel, BotButtonEvent.PickChat(ADA))

            assertEquals(ShareClose.Done, viewModel.closed.value)
            assertNull(inbox.deliveredTo(ADA).first())
        }

    private companion object {
        const val TEXT = "@gif cats"
        const val OTHER_BOT = 40L
        const val CHANNEL = -1_000_000_000_009L
    }
}
