package dev.kyralabs.pingogram.feature.miniapp

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import app.cash.turbine.test
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.BotInfo
import dev.kyralabs.pingogram.core.domain.model.ChatBots
import dev.kyralabs.pingogram.core.domain.model.LinkTarget
import dev.kyralabs.pingogram.core.domain.model.MiniAppTheme
import dev.kyralabs.pingogram.core.domain.model.MiniAppUrl
import dev.kyralabs.pingogram.core.domain.model.User
import dev.kyralabs.pingogram.core.domain.repository.BotInfoRepository
import dev.kyralabs.pingogram.core.domain.repository.LinkRepository
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.core.navigation.PreparedMessageResult
import dev.kyralabs.pingogram.core.navigation.PreparedMessageRoute
import dev.kyralabs.pingogram.core.navigation.SwitchInlineRoute
import dev.kyralabs.pingogram.core.testing.FakeDeviceLocationRepository
import dev.kyralabs.pingogram.core.testing.FakeMiniAppConsentRepository
import dev.kyralabs.pingogram.core.testing.FakeMiniAppRepository
import dev.kyralabs.pingogram.feature.miniapp.bridge.HapticFeedback
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppEvent
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.reflect.KClass
import kotlin.reflect.cast

/** A Mini App's launch: the address each source asks for, HTTPS only, and closing however the screen ends. */
@OptIn(ExperimentalCoroutinesApi::class)
class MiniAppViewModelTest {
    private val repository = FakeMiniAppRepository()
    private val links = FakeLinkRepository()

    /** Agreed to already, so the other tests open at once; the asking tests forget it. */
    private val consents = FakeMiniAppConsentRepository().apply { confirmed += BOT }
    private val bots = FakeBotInfoRepository()
    private val device = FakeDeviceLocationRepository()

    /** The bot as [MiniAppBots] reads it: one with inline mode. */
    private var bot: Outcome<User> = Outcome.Success(inlineBot())
    private val created = mutableListOf<MiniAppViewModel>()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        created.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(
        source: MiniAppSource = MiniAppSource.Button,
        appScope: CoroutineScope = backgroundScope,
        route: MiniAppRoute = MiniAppRoute(BOT, CHAT, source.name, url = BUTTON_URL),
    ) = MiniAppViewModel(route, repository, links, MiniAppAccess(consents, device), MiniAppBots(bots) { bot }, appScope)
        .also { created += it }

    private fun TestScope.started(source: MiniAppSource = MiniAppSource.Button) =
        viewModel(source).apply {
            onEvent(MiniAppScreenEvent.Start(THEME))
            runCurrent()
        }

    @Test
    fun `asks for the address once the screen gives its colors, and only once`() =
        runTest {
            val viewModel = viewModel()
            runCurrent()
            assertEquals(MiniAppPage.Loading, viewModel.uiState.value.page)
            assertTrue(repository.opened.isEmpty())

            repeat(2) { viewModel.onEvent(MiniAppScreenEvent.Start(THEME)) }
            runCurrent()

            assertEquals(1, repository.opened.size)
        }

    @Test
    fun `a button opens a launch with the app's colors and shows its page`() =
        runTest {
            val viewModel = started()

            assertEquals(listOf(BUTTON_URL), repository.opened)
            assertEquals(THEME, repository.lastOptions?.theme)
            assertEquals(MiniAppPage.Shown(MiniAppUrl(FakeMiniAppRepository.URL, true)), viewModel.uiState.value.page)
        }

    @Test
    fun `keyboard buttons, main Mini Apps and links ask for an address without a launch`() =
        runTest {
            for (source in listOf(MiniAppSource.Keyboard, MiniAppSource.Main, MiniAppSource.Link)) {
                val viewModel = started(source)

                assertTrue(viewModel.uiState.value.page is MiniAppPage.Shown, "$source")
                viewModel.onEvent(MiniAppScreenEvent.Close)
                runCurrent()
            }
            assertTrue(repository.opened.isEmpty())
            assertTrue(repository.closed.isEmpty())
        }

    @Test
    fun `an address that is not HTTPS is not loaded, and its launch ends`() =
        runTest {
            repository.url = Outcome.Success(MiniAppUrl("http://example.org/app", requireSameOrigin = false))

            val viewModel = started()

            assertEquals(MiniAppPage.Insecure, viewModel.uiState.value.page)
            assertEquals(listOf(FakeMiniAppRepository.LAUNCH_ID), repository.closed)
        }

    @Test
    fun `a failure shows, and trying again asks anew`() =
        runTest {
            repository.url = Outcome.Failure(DomainError.Network)
            val viewModel = started()
            assertEquals(MiniAppPage.Failed(DomainError.Network), viewModel.uiState.value.page)

            repository.url = Outcome.Success(MiniAppUrl(FakeMiniAppRepository.URL, true))
            viewModel.onEvent(MiniAppScreenEvent.Retry)
            runCurrent()

            assertTrue(viewModel.uiState.value.page is MiniAppPage.Shown)
            assertEquals(2, repository.opened.size)
        }

    @Test
    fun `closing ends the launch once and leaves the screen, and so does leaving it`() =
        runTest {
            val closing = started()
            closing.effects.test {
                closing.onEvent(MiniAppScreenEvent.Close)
                runCurrent()
                clear(closing)
                runCurrent()

                assertEquals(MiniAppEffect.Close, awaitItem())
            }
            assertEquals(listOf(FakeMiniAppRepository.LAUNCH_ID), repository.closed)

            clear(started())
            runCurrent()
            assertEquals(2, repository.closed.size)
        }

    @Test
    fun `the page sending its message closes it, another launch's does not`() =
        runTest {
            val viewModel = started()

            viewModel.effects.test {
                repository.sendMessage(FakeMiniAppRepository.LAUNCH_ID + 1)
                runCurrent()
                expectNoEvents()

                repository.sendMessage(FakeMiniAppRepository.LAUNCH_ID)
                runCurrent()
                assertEquals(MiniAppEffect.Close, awaitItem())
            }
            assertNotNull(repository.closed.singleOrNull())
        }

    @Test
    fun `an inline query switch ends the launch as the Mini App leaves, and without inline mode it stays`() =
        runTest {
            val viewModel = started()
            val switch = MiniAppScreenEvent.Page(MiniAppEvent.SwitchInlineQuery("cats", emptySet()))

            viewModel.effects.test {
                bot = Outcome.Success(inlineBot(isInline = false))
                viewModel.onEvent(switch)
                runCurrent()
                assertEquals(MiniAppEffect.NoInlineMode, awaitItem())
                assertTrue(repository.closed.isEmpty())
            }

            val other = started()
            other.effects.test {
                bot = Outcome.Success(inlineBot())
                other.onEvent(switch)
                runCurrent()
                assertEquals(MiniAppEffect.SwitchInline(SwitchInlineRoute("@gif cats"), CHAT), awaitItem())
            }
            assertEquals(listOf(FakeMiniAppRepository.LAUNCH_ID), repository.closed)
        }

    /** The answers themselves are `MiniAppPreparedMessagesTest`'s (they need Robolectric for `org.json`). */
    @Test
    fun `a prepared message opens its sheet, and a result left with no sheet open is taken and answers nothing`() =
        runTest {
            val savedState = SavedStateHandle()
            val viewModel =
                MiniAppViewModel(
                    MiniAppRoute(BOT, CHAT, MiniAppSource.Button.name, url = BUTTON_URL),
                    repository,
                    links,
                    MiniAppAccess(consents, device),
                    MiniAppBots(bots) { bot },
                    backgroundScope,
                    savedState,
                ).also { created += it }

            viewModel.effects.test {
                savedState[PreparedMessageResult.KEY] = PreparedMessageResult.Sent.toSaved()
                runCurrent()
                viewModel.onEvent(MiniAppScreenEvent.Page(MiniAppEvent.SendPreparedMessage("msg-1")))

                assertEquals(MiniAppEffect.OpenPreparedMessage(PreparedMessageRoute(BOT, "msg-1")), awaitItem())
            }
            assertTrue(PreparedMessageResult.KEY !in savedState.keys())
        }

    @Test
    fun `the page's events change the screen and reach it as effects`() =
        runTest {
            val viewModel = started()

            viewModel.effects.test {
                viewModel.onEvent(MiniAppScreenEvent.Page(MiniAppEvent.SetupBackButton(isVisible = true)))
                viewModel.onEvent(MiniAppScreenEvent.Page(MiniAppEvent.Haptic(HapticFeedback.SelectionChange)))

                assertEquals(MiniAppEffect.Haptic(HapticFeedback.SelectionChange), awaitItem())
            }
            assertTrue(viewModel.uiState.value.chrome.showsBackButton)
        }

    /** The answers themselves are `MiniAppRequestsTest`'s (they need Robolectric for `org.json`). */
    @Test
    fun `the page asking for write access shows the question`() =
        runTest {
            val viewModel = started()

            viewModel.onEvent(MiniAppScreenEvent.Page(MiniAppEvent.RequestWriteAccess))
            runCurrent()

            assertEquals(MiniAppQuestion.WriteAccess, viewModel.uiState.value.question)
            assertTrue(repository.calls.none { it.startsWith("allowWriteAccess") })
        }

    @Test
    fun `where the page asked, closing waits for the user's confirmation`() =
        runTest {
            val viewModel = started()
            viewModel.onEvent(MiniAppScreenEvent.Page(MiniAppEvent.SetupClosingBehavior(needsConfirmation = true)))

            viewModel.onEvent(MiniAppScreenEvent.Close)
            runCurrent()
            assertTrue(viewModel.uiState.value.chrome.asksToClose)
            assertTrue(repository.closed.isEmpty())

            viewModel.onEvent(MiniAppScreenEvent.ConfirmClose)
            runCurrent()
            assertEquals(listOf(FakeMiniAppRepository.LAUNCH_ID), repository.closed)
        }

    @Test
    fun `the screen is titled with the bot's name the route carries`() =
        runTest {
            val route = MiniAppRoute(BOT, CHAT, MiniAppSource.Main.name, botName = "Pizza Bot")

            val viewModel = viewModel(route = route)

            assertEquals("Pizza Bot", viewModel.title)
        }

    @Test
    fun `a Telegram link the page opens goes to its target above the Mini App`() =
        runTest {
            val viewModel = started()
            links.target = LinkTarget.Chat(chatId = 42)

            viewModel.effects.test {
                viewModel.onEvent(MiniAppScreenEvent.Page(MiniAppEvent.OpenTelegramLink("/pizza?start=1")))
                runCurrent()

                assertEquals(MiniAppEffect.OpenTarget(LinkTarget.Chat(chatId = 42)), awaitItem())
            }
            assertEquals(listOf("https://t.me/pizza?start=1"), links.resolved)
        }

    @Test
    fun `a Telegram link to nothing Pingogram opens, or one that fails, is a snackbar, never a browser`() =
        runTest {
            val viewModel = started()

            viewModel.effects.test {
                links.target = LinkTarget.Unsupported("https://t.me/invoice/abc")
                viewModel.onEvent(MiniAppScreenEvent.Page(MiniAppEvent.OpenTelegramLink("/invoice/abc")))
                runCurrent()
                assertEquals(MiniAppEffect.LinkUnavailable, awaitItem())

                links.failure = DomainError.Network
                viewModel.onEvent(MiniAppScreenEvent.Page(MiniAppEvent.OpenTelegramLink("/pizza")))
                runCurrent()
                assertEquals(MiniAppEffect.LinkUnavailable, awaitItem())

                viewModel.onEvent(MiniAppScreenEvent.Page(MiniAppEvent.OpenTelegramLink("evil.example/x")))
                runCurrent()
                expectNoEvents()
            }
        }

    @Test
    fun `the first open of a bot's Mini App asks first, and opens nothing until the user agrees`() =
        runTest {
            consents.confirmed.clear()
            bots.privacyPolicyUrl = "https://example.org/privacy"
            val viewModel = started()

            val asked = MiniAppConsent("example.org", "https://example.org/privacy", asksWriteAccess = false)
            assertEquals(MiniAppPage.Asking(asked), viewModel.uiState.value.page)
            assertTrue(repository.opened.isEmpty())

            viewModel.onEvent(MiniAppScreenEvent.Agree(allowWriteAccess = false))
            runCurrent()

            assertEquals(listOf(BUTTON_URL), repository.opened)
            assertTrue(BOT in consents.confirmed)
            assertTrue(viewModel.uiState.value.page is MiniAppPage.Shown)
        }

    @Test
    fun `a main Mini App or a link shows the host of the address Telegram gives, a link its write access`() =
        runTest {
            consents.confirmed.clear()
            val main = started(MiniAppSource.Main).uiState.value.page
            val linkRoute =
                MiniAppRoute(BOT, CHAT, MiniAppSource.Link.name, shortName = "game", requestsWriteAccess = true)
            consents.confirmed += BOT
            val link =
                viewModel(route = linkRoute)
                    .apply {
                        onEvent(MiniAppScreenEvent.Start(THEME))
                        runCurrent()
                    }.uiState.value.page

            assertEquals(MiniAppPage.Asking(MiniAppConsent("example.org", null, asksWriteAccess = false)), main)
            assertEquals(MiniAppPage.Asking(MiniAppConsent("example.org", null, asksWriteAccess = true)), link)
        }

    /** A link to a bot Telegram adds to the attachment menu, asking for write access, started. */
    private fun TestScope.menuLink() =
        viewModel(
            route =
                MiniAppRoute(
                    BOT,
                    CHAT,
                    MiniAppSource.Link.name,
                    shortName = "game",
                    requestsWriteAccess = true,
                    addsToAttachmentMenu = true,
                ),
        ).apply {
            onEvent(MiniAppScreenEvent.Start(THEME))
            runCurrent()
        }

    @Test
    fun `a link to a bot for the attachment menu always asks, and adds it only after Open, before opening`() =
        runTest {
            val viewModel = menuLink()

            val asked = MiniAppConsent("example.org", null, asksWriteAccess = true, addsToAttachmentMenu = true)
            assertEquals(MiniAppPage.Asking(asked), viewModel.uiState.value.page)
            assertEquals(listOf("linkUrl(allowWriteAccess=false)"), repository.calls)

            viewModel.onEvent(MiniAppScreenEvent.Agree(allowWriteAccess = true))
            runCurrent()

            assertEquals(
                listOf(
                    "linkUrl(allowWriteAccess=false)",
                    "addToAttachmentMenu(allowWriteAccess=true)",
                    "linkUrl(allowWriteAccess=true)",
                ),
                repository.calls,
            )
            assertTrue(viewModel.uiState.value.page is MiniAppPage.Shown)
        }

    @Test
    fun `Cancel on a link to a bot for the attachment menu adds nothing and agrees to nothing`() =
        runTest {
            consents.confirmed.clear()
            val viewModel = menuLink()

            viewModel.effects.test {
                viewModel.onEvent(MiniAppScreenEvent.Close)
                runCurrent()

                assertEquals(MiniAppEffect.Close, awaitItem())
            }
            assertEquals(listOf("linkUrl(allowWriteAccess=false)"), repository.calls)
            assertTrue(BOT !in consents.confirmed)
        }

    @Test
    fun `a bot that could not be added shows the failure and opens nothing, and trying again adds it, not asking`() =
        runTest {
            repository.addResult = Outcome.Failure(DomainError.Network)
            val viewModel = menuLink()

            viewModel.onEvent(MiniAppScreenEvent.Agree(allowWriteAccess = false))
            runCurrent()
            assertEquals(MiniAppPage.Failed(DomainError.Network), viewModel.uiState.value.page)

            repository.addResult = Outcome.Success(Unit)
            viewModel.onEvent(MiniAppScreenEvent.Retry)
            runCurrent()

            assertEquals(
                listOf(
                    "linkUrl(allowWriteAccess=false)",
                    "addToAttachmentMenu(allowWriteAccess=false)",
                    "addToAttachmentMenu(allowWriteAccess=false)",
                    "linkUrl(allowWriteAccess=false)",
                ),
                repository.calls,
            )
            assertTrue(viewModel.uiState.value.page is MiniAppPage.Shown)
        }

    /** A bot's chat whose privacy policy is [privacyPolicyUrl]. */
    private class FakeBotInfoRepository : BotInfoRepository {
        var privacyPolicyUrl: String? = null

        override fun chatBots(chatId: Long): Flow<Outcome<ChatBots>> {
            val bot = BotInfo(chatId, "", null, null, null, privacyPolicyUrl)
            return flowOf(Outcome.Success(ChatBots(persistentListOf(), bot)))
        }

        override suspend fun sendStartMessage(
            botUserId: Long,
            chatId: Long,
            parameter: String,
        ): Outcome<Unit> = error("Not used by Mini Apps")
    }

    /** Telegram links resolve to [target], or fail with [failure]; [resolved] holds what was asked. */
    private class FakeLinkRepository : LinkRepository {
        var target: LinkTarget = LinkTarget.Search
        var failure: DomainError? = null
        val resolved = mutableListOf<String>()

        override suspend fun resolve(link: String): Outcome<LinkTarget> {
            resolved += link
            return failure?.let { Outcome.Failure(it) } ?: Outcome.Success(target)
        }

        override suspend fun prefillDraft(
            chatId: Long,
            text: String,
        ): Outcome<Unit> = error("Not used by Mini Apps")
    }

    /** Clears [viewModel] as leaving the destination does. */
    private fun clear(viewModel: MiniAppViewModel) {
        val store = ViewModelStore()
        val factory =
            object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(
                    modelClass: KClass<T>,
                    extras: CreationExtras,
                ): T = modelClass.cast(viewModel)
            }
        ViewModelProvider.create(store, factory)[MiniAppViewModel::class]
        store.clear()
    }

    private companion object {
        const val BOT = 20L
        const val CHAT = 10L
        const val BUTTON_URL = "https://example.org/app"
        val THEME = MiniAppTheme(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15)
    }
}
