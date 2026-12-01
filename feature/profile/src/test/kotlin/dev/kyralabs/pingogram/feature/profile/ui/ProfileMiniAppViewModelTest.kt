package dev.kyralabs.pingogram.feature.profile.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dev.kyralabs.pingogram.core.common.time.WallClock
import dev.kyralabs.pingogram.core.data.repository.OpenChats
import dev.kyralabs.pingogram.core.data.repository.TdlibBlockListRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibChatRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibMessageActionRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibSearchRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibSecretChatRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibSharedMediaRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibUserProfileRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibUserRepository
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.core.tdlib.TdResult
import dev.kyralabs.pingogram.core.testing.FakeIdVisibilityRepository
import dev.kyralabs.pingogram.core.testing.FakeMiniAppSettingsRepository
import dev.kyralabs.pingogram.core.testing.FakeTdlibClient
import dev.kyralabs.pingogram.core.testing.TdApiFixtures
import dev.kyralabs.pingogram.core.ui.time.TimePatterns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.drinkless.tdlib.TdApi
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale

/**
 * A bot's "Open app" on [ProfileViewModel] (`docs/adr/0044-mini-apps.md`; owner decision 2026-12-01), through the real
 * TDLib repositories on a [FakeTdlibClient]: offered for a bot with a main Mini App, opening it only while Mini Apps
 * are on, and Telegram's reason for a bot restricted for the user.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ProfileMiniAppViewModelTest {
    private val client = FakeTdlibClient()
    private val miniAppSettings = FakeMiniAppSettingsRepository()
    private val created = mutableListOf<ProfileViewModel>()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        created.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
    }

    /** Bot [BOT], "Finder", with a main Mini App unless [mainMiniApp]; [restriction] where it is restricted. */
    private fun bot(
        mainMiniApp: Boolean = true,
        restriction: String? = null,
    ) = TdApiFixtures
        .user(id = BOT, firstName = "Finder", type = TdApi.UserTypeBot().apply { hasMainWebApp = mainMiniApp })
        .apply { restrictionInfo = restriction?.let { TdApi.RestrictionInfo(it, false) } }

    /** Answers what opening [user]'s profile asks TDLib: the user, full info, private chat, photos, media. */
    private fun answerProfile(user: TdApi.User) {
        client.on(TdApi.GetUser::class, TdResult.Success(user))
        client.on(TdApi.GetUserFullInfo::class, TdResult.Success(TdApi.UserFullInfo()))
        val chat = TdApiFixtures.chat(id = user.id, type = TdApi.ChatTypePrivate(user.id))
        client.on(TdApi.CreatePrivateChat::class) {
            client.emit(TdApiFixtures.updateNewChat(chat))
            TdResult.Success(chat)
        }
        client.on(TdApi.GetUserProfilePhotos::class, TdResult.Success(TdApi.ChatPhotos(0, emptyArray())))
        client.on(TdApi.SearchChatMessages::class, TdResult.Success(TdApi.FoundChatMessages(0, emptyArray(), 0)))
    }

    private val clock =
        object : WallClock {
            override val minutes = MutableStateFlow(NOW)

            override fun now(): Instant = NOW

            override fun zone(): ZoneId = ZoneOffset.UTC
        }

    private val patterns =
        object : TimePatterns {
            override fun is24HourClock() = false

            override fun bestPattern(
                locale: Locale,
                skeleton: String,
            ) = "MMMM d"
        }

    private suspend fun TestScope.viewModel(): ProfileViewModel {
        val users = TdlibUserRepository(client, backgroundScope)
        val chats = TdlibChatRepository(client, backgroundScope, StandardTestDispatcher(testScheduler), OpenChats())
        runCurrent()
        client.emit(TdApiFixtures.myIdOption(ME))
        runCurrent()
        val viewModel =
            ProfileViewModel(
                userId = BOT,
                savedStateHandle = SavedStateHandle(),
                userRepository = users,
                profileRepository = TdlibUserProfileRepository(client, backgroundScope),
                secretChatRepository = TdlibSecretChatRepository(client, backgroundScope),
                chatRepository = chats,
                blockListRepository = TdlibBlockListRepository(client),
                messageActionRepository = TdlibMessageActionRepository(client),
                sharedMediaRepository = TdlibSharedMediaRepository(client),
                searchRepository = TdlibSearchRepository(client, chats, users),
                idVisibility = FakeIdVisibilityRepository(),
                miniAppSettings = miniAppSettings,
                clock = clock,
                timePatterns = patterns,
                dispatcher = StandardTestDispatcher(testScheduler),
                locale = { Locale.US },
            )
        created += viewModel
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        runCurrent()
        return viewModel
    }

    private fun TestScope.effectsOf(viewModel: ProfileViewModel): List<ProfileEffect> {
        val effects = mutableListOf<ProfileEffect>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.effects.toList(effects) }
        return effects
    }

    private fun TestScope.openApp(viewModel: ProfileViewModel) {
        viewModel.onEvent(ProfileEvent.OpenMiniApp)
        runCurrent()
    }

    private val ProfileViewModel.actions get() = (uiState.value as ProfileUiState.Content).actions

    @Test
    fun `a bot with a main Mini App offers Open app, which opens it only while Mini Apps are on`() =
        runTest {
            answerProfile(bot())
            val viewModel = viewModel()
            val effects = effectsOf(viewModel)
            assertEquals("Finder", viewModel.actions.miniAppBotName)

            openApp(viewModel)
            miniAppSettings.setEnabled(true)
            openApp(viewModel)

            assertEquals(ProfileEffect.MiniAppsOff, effects[0])
            val opened = (effects[1] as ProfileEffect.OpenMiniApp).route
            assertEquals(
                listOf(BOT, BOT, MiniAppRoute.SOURCE_MAIN, "Finder"),
                listOf(opened.botUserId, opened.chatId, opened.source, opened.botName),
            )
        }

    @Test
    fun `a restricted bot's Open app shows Telegram's reason, opening nothing`() =
        runTest {
            miniAppSettings.setEnabled(true)
            answerProfile(bot(restriction = "Not available in your country"))
            val viewModel = viewModel()
            val effects = effectsOf(viewModel)

            openApp(viewModel)

            assertEquals(listOf(ProfileEffect.MiniAppRestricted("Not available in your country")), effects)
        }

    @Test
    fun `a bot without a main Mini App offers no Open app`() =
        runTest {
            answerProfile(bot(mainMiniApp = false))

            assertNull(viewModel().actions.miniAppBotName)
        }

    private companion object {
        const val BOT = 300L
        const val ME = 7L
        val NOW: Instant = Instant.parse("2026-12-01T10:00:00Z")
    }
}
