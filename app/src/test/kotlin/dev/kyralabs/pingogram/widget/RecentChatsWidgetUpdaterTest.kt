package dev.kyralabs.pingogram.widget

import android.app.Application
import dev.kyralabs.pingogram.core.data.repository.OpenChats
import dev.kyralabs.pingogram.core.data.repository.SecretChatLinkPreviews
import dev.kyralabs.pingogram.core.data.repository.TdlibAuthRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibChatRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibFileRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibGroupRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibMessageRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibTransferRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibUserRepository
import dev.kyralabs.pingogram.core.domain.keyword.MutedWords
import dev.kyralabs.pingogram.core.domain.model.AppearanceSettings
import dev.kyralabs.pingogram.core.domain.model.ColorSource
import dev.kyralabs.pingogram.core.domain.model.MutedWordSettings
import dev.kyralabs.pingogram.core.domain.model.User
import dev.kyralabs.pingogram.core.domain.repository.UserRepository
import dev.kyralabs.pingogram.core.notifications.AvatarIcons
import dev.kyralabs.pingogram.core.tdlib.AuthState
import dev.kyralabs.pingogram.core.tdlib.TdResult
import dev.kyralabs.pingogram.core.testing.FakeAppearanceRepository
import dev.kyralabs.pingogram.core.testing.FakeChatLockRepository
import dev.kyralabs.pingogram.core.testing.FakeLinkPreviewSettingsRepository
import dev.kyralabs.pingogram.core.testing.FakeLocalChatNamesRepository
import dev.kyralabs.pingogram.core.testing.FakePasscodeRepository
import dev.kyralabs.pingogram.core.testing.FakeTdlibClient
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.chat
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.chatPosition
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.message
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.messageText
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.updateNewChat
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.updateUser
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.user
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.drinkless.tdlib.TdApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.seconds

/**
 * The home screen widget's content ([RecentChatsWidgetUpdater]): the real repositories on a [FakeTdlibClient] per
 * account, the placed widgets faked. It follows the chats only while a widget is placed, each widget's account apart,
 * and keeps them off the home screen when signed out or locked.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class RecentChatsWidgetUpdaterTest {
    /** The placed widgets, each the slot of the account it keeps. */
    private class FakeWidgets(
        vararg slots: Int,
    ) : RecentChatsWidgets {
        val placed = slots.toMutableList()
        var updates = 0

        override suspend fun slots() = placed.toSet()

        override suspend fun move(
            from: Int,
            to: Int,
        ) = placed.replaceAll { if (it == from) to else it }

        override suspend fun updateAll() {
            updates++
        }
    }

    private val client = FakeTdlibClient()
    private val other = FakeTdlibClient()
    private val accounts = MutableStateFlow<Map<Int, WidgetAccount>>(emptyMap())
    private val localNames = FakeLocalChatNamesRepository()
    private val activeSlot = MutableStateFlow(0)
    private val mutedWords = MutableStateFlow(MutedWords(MutedWordSettings()))
    private val privacyScreen = MutableStateFlow(false)

    private fun TestScope.account(
        client: FakeTdlibClient,
        authState: AuthState = AuthState.Ready,
        lockedChats: Set<Long> = emptySet(),
        users: (UserRepository) -> UserRepository = { it },
    ): WidgetAccount {
        val context = RuntimeEnvironment.getApplication()
        val dispatcher = StandardTestDispatcher(testScheduler)
        client.authState.value = authState
        client.on(TdApi.LoadChats::class, TdResult.Success(TdApi.Ok()))
        val files = TdlibFileRepository(client, TdlibTransferRepository(client, backgroundScope), backgroundScope)
        return WidgetAccount(
            auth = TdlibAuthRepository(client, backgroundScope, dispatcher),
            chats = TdlibChatRepository(client, backgroundScope, dispatcher, OpenChats()),
            users = users(TdlibUserRepository(client, backgroundScope)),
            groups = TdlibGroupRepository(client, backgroundScope),
            chatLock = FakeChatLockRepository(locked = lockedChats),
            avatars =
                AvatarIcons(
                    context,
                    files,
                    FakeAppearanceRepository(AppearanceSettings(colorSource = ColorSource.Basic)),
                    dispatcher,
                ),
            messages =
                TdlibMessageRepository(
                    client,
                    backgroundScope,
                    SecretChatLinkPreviews(client, FakeLinkPreviewSettingsRepository()),
                ),
            localNames = localNames,
            mutedWords = mutedWords,
            hidesText = privacyScreen,
        )
    }

    private fun TestScope.updater(
        widgets: FakeWidgets,
        authState: AuthState = AuthState.Ready,
        passcode: String? = null,
        lockedChats: Set<Long> = emptySet(),
        users: (UserRepository) -> UserRepository = { it },
    ): RecentChatsWidgetUpdater {
        accounts.value += 0 to account(client, authState, lockedChats, users)
        return RecentChatsWidgetUpdater(
            context = RuntimeEnvironment.getApplication(),
            passcodeRepository = FakePasscodeRepository(passcode = passcode),
            widgets = widgets,
            accounts = accounts,
            activeSlot = activeSlot,
            scope = backgroundScope,
        ).also {
            it.start()
            runCurrent()
        }
    }

    private suspend fun chats(client: FakeTdlibClient = this.client) {
        client.emit(TdApi.UpdateOption("my_id", TdApi.OptionValueInteger(ME)))
        client.emit(updateUser(user(id = ME, firstName = "Me")))
        client.emit(updateUser(user(id = ALICE, firstName = "Alice")))
        client.emit(
            updateNewChat(
                chat(
                    id = ALICE,
                    type = TdApi.ChatTypePrivate(ALICE),
                    title = "Alice",
                    positions = arrayOf(chatPosition(order = 3_000)),
                    lastMessage = message(chatId = ALICE, sender = TdApi.MessageSenderUser(ALICE), content = hi),
                ).apply { unreadCount = 3 },
            ),
        )
        client.emit(
            updateNewChat(
                chat(
                    id = GROUP,
                    type = TdApi.ChatTypeBasicGroup(1),
                    title = "Climbing",
                    positions = arrayOf(chatPosition(order = 2_000)),
                    lastMessage = message(chatId = GROUP, sender = TdApi.MessageSenderUser(ALICE), content = hi),
                ),
            ),
        )
        client.emit(
            updateNewChat(
                chat(
                    id = SAVED,
                    type = TdApi.ChatTypePrivate(ME),
                    title = "Me",
                    positions = arrayOf(chatPosition(order = 1_000)),
                ),
            ),
        )
        client.emit(
            updateNewChat(
                chat(
                    id = SECRET,
                    type = TdApi.ChatTypeSecret(1, ALICE),
                    title = "Alice",
                    positions = arrayOf(chatPosition(order = 500)),
                    lastMessage = message(chatId = SECRET, sender = TdApi.MessageSenderUser(ALICE), content = hi),
                ),
            ),
        )
    }

    private fun TestScope.settle() {
        advanceTimeBy(RecentChatsWidgetUpdater.START_UPDATE_DELAY + 1.seconds)
        runCurrent()
    }

    @Test
    fun `the first redraw of a process waits for the start to settle, the content is there at once`() =
        runTest {
            val widgets = FakeWidgets(0)
            val updater = updater(widgets)
            chats()
            advanceTimeBy(RecentChatsWidgetUpdater.UPDATE_DELAY + 1.seconds)
            runCurrent()
            val updatesBefore = widgets.updates

            settle()

            assertTrue(updater.currentContent(0) is RecentChatsContent.Chats)
            assertEquals(0 to 1, updatesBefore to widgets.updates)
        }

    @Test
    fun `shows the most recent chats with their avatars once a widget is placed`() =
        runTest {
            val widgets = FakeWidgets(0)
            val updater = updater(widgets)
            chats()
            runCurrent()
            settle()

            val content = updater.currentContent(0) as RecentChatsContent.Chats
            assertEquals(listOf("Alice", "Climbing", "Saved Messages", "Alice"), content.chats.map { it.title })
            // The sender's name is isolated: its direction never spills into the message (docs/DESIGN_SYSTEM.md §9).
            assertEquals(listOf("Hi", "\u2068Alice\u2069: Hi", "", "Secret chat"), content.chats.map { it.preview })
            assertEquals(3, content.chats.first().unreadCount)
            content.chats.forEach { assertNotNull(it.avatar) }
            assertTrue(widgets.updates > 0)
        }

    @Test
    fun `rows follow users' profiles, not their live status, which no row shows`() =
        runTest {
            val widgets = FakeWidgets(0)
            val noLiveUsers: (UserRepository) -> UserRepository = { real ->
                object : UserRepository by real {
                    override val users = flowOf(persistentMapOf<Long, User>())
                }
            }
            val updater = updater(widgets, users = noLiveUsers)
            chats()
            runCurrent()
            settle()

            val content = updater.currentContent(0) as RecentChatsContent.Chats
            assertEquals("\u2068Alice\u2069: Hi", content.chats[1].preview)
        }

    @Test
    fun `the unread counter gets TDLib's unread messages and the chats' mentions`() =
        runTest {
            val updater = updater(FakeWidgets(0))
            chats()
            client.emit(TdApi.UpdateChatUnreadMentionCount(GROUP, 2))
            client.emit(TdApi.UpdateUnreadMessageCount(TdApi.ChatListMain(), 50, 47))
            runCurrent()
            settle()

            val content = updater.currentContent(0) as RecentChatsContent.Chats
            assertEquals(47 to 2, content.unreadMessages to content.mentions)
        }

    @Test
    fun `loads the first chats itself when TDLib has fewer`() =
        runTest {
            updater(FakeWidgets(0))
            settle()

            val load = client.sentOf<TdApi.LoadChats>().single()
            assertEquals(RecentChatsWidgetUpdater.MAX_CHATS, load.limit)
        }

    @Test
    fun `without a widget it follows nothing and draws nothing`() =
        runTest {
            val widgets = FakeWidgets()
            val updater = updater(widgets)
            chats()
            runCurrent()
            settle()

            assertEquals(RecentChatsContent.Loading, updater.currentContent(0))
            assertEquals(0, widgets.updates)
            assertTrue(client.sentOf<TdApi.LoadChats>().isEmpty())
        }

    @Test
    fun `a widget placed later gets the chats, and goes back to nothing when the last one is removed`() =
        runTest {
            val widgets = FakeWidgets()
            val updater = updater(widgets)
            chats()
            runCurrent()

            updater.onWidgetShown(0)
            runCurrent()
            settle()
            assertTrue(updater.currentContent(0) is RecentChatsContent.Chats)

            updater.onWidgetsChanged(present = false)
            runCurrent()
            assertEquals(RecentChatsContent.Loading, updater.currentContent(0))
        }

    @Test
    fun `signed out, it invites to sign in`() =
        runTest {
            val updater = updater(FakeWidgets(0), authState = AuthState.WaitPhoneNumber)
            settle()

            assertEquals(RecentChatsContent.SignedOut, updater.currentContent(0))
        }

    @Test
    fun `a chat shows its name on this phone, a contact keeps their contact name`() =
        runTest {
            localNames.names.value = persistentMapOf(ALICE to "Ally", GROUP to "Book club")
            val updater = updater(FakeWidgets(0))
            chats()
            runCurrent()
            settle()

            val content = updater.currentContent(0) as RecentChatsContent.Chats
            assertEquals(listOf("Ally", "Book club", "Saved Messages", "Alice"), content.chats.map { it.title })

            client.emit(updateUser(user(id = ALICE, firstName = "Alice", isContact = true)))
            runCurrent()
            settle()

            val contact = updater.currentContent(0) as RecentChatsContent.Chats
            assertEquals(listOf("Alice", "Book club", "Saved Messages", "Alice"), contact.chats.map { it.title })
        }

    @Test
    fun `a group's last message with a muted word says so, a private chat's does not`() =
        runTest {
            mutedWords.value = MutedWords(MutedWordSettings(enabled = true, words = persistentListOf("hi")))
            val updater = updater(FakeWidgets(0))
            chats()
            runCurrent()
            settle()

            val content = updater.currentContent(0) as RecentChatsContent.Chats
            assertEquals(
                listOf("Hi", "\u2068Alice\u2069: Message with a muted word", "", "Secret chat"),
                content.chats.map { it.preview },
            )
        }

    @Test
    fun `behind the privacy screen chats show their names without their messages`() =
        runTest {
            privacyScreen.value = true
            val updater = updater(FakeWidgets(0))
            chats()
            runCurrent()
            settle()

            val content = updater.currentContent(0) as RecentChatsContent.Chats
            assertEquals(listOf("Alice", "Climbing", "Saved Messages", "Alice"), content.chats.map { it.title })
            assertEquals(listOf("", "", "", ""), content.chats.map { it.preview })
        }

    @Test
    fun `with a passcode, no chat reaches the home screen`() =
        runTest {
            val updater = updater(FakeWidgets(0), passcode = "1234")
            chats()
            runCurrent()
            settle()

            assertEquals(RecentChatsContent.Locked, updater.currentContent(0))
            assertTrue(client.sentOf<TdApi.LoadChats>().isEmpty())
        }

    @Test
    fun `a locked chat never reaches the home screen, the next chats taking its place`() =
        runTest {
            val updater = updater(FakeWidgets(0), lockedChats = setOf(GROUP))
            chats()
            runCurrent()
            settle()

            val content = updater.currentContent(0) as RecentChatsContent.Chats
            assertEquals(listOf("Alice", "Saved Messages", "Alice"), content.chats.map { it.title })
            assertTrue(content.chats.none { GROUP == it.id || "Climbing" in it.title })
        }

    @Test
    fun `each widget shows the chats of the account it keeps`() =
        runTest {
            val widgets = FakeWidgets(0, 1)
            accounts.value = mapOf(1 to account(other))
            val updater = updater(widgets)
            chats()
            other.emit(TdApi.UpdateOption("my_id", TdApi.OptionValueInteger(BOB)))
            other.emit(updateUser(user(id = BOB, firstName = "Bob")))
            other.emit(
                updateNewChat(
                    chat(id = BOB, type = TdApi.ChatTypePrivate(BOB), positions = arrayOf(chatPosition(order = 1))),
                ),
            )
            runCurrent()
            settle()

            val first = updater.currentContent(0) as RecentChatsContent.Chats
            val second = updater.currentContent(1) as RecentChatsContent.Chats
            assertEquals(listOf("Alice", "Climbing", "Saved Messages", "Alice"), first.chats.map { it.title })
            assertEquals(listOf("Saved Messages"), second.chats.map { it.title })
            assertEquals(setOf(0), first.chats.map { it.slot }.toSet())
            assertEquals(setOf(1), second.chats.map { it.slot }.toSet())
        }

    @Test
    fun `a widget whose account left the device keeps the shown account from then on`() =
        runTest {
            val widgets = FakeWidgets(1)
            accounts.value = mapOf(1 to account(other))
            val updater = updater(widgets)
            assertEquals(listOf(1), widgets.placed)

            accounts.value = accounts.value - 1
            runCurrent()
            chats()
            runCurrent()
            settle()

            assertEquals(listOf(0), widgets.placed)
            assertTrue(updater.currentContent(0) is RecentChatsContent.Chats)
        }

    private companion object {
        const val ME = 1L
        const val ALICE = 2L
        const val BOB = 3L
        const val GROUP = -10L
        const val SAVED = ME
        const val SECRET = -20L
        val hi = messageText("Hi")
    }
}
