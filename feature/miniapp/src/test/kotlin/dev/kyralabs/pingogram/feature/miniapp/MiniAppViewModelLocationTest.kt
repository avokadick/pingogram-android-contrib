package dev.kyralabs.pingogram.feature.miniapp

import androidx.lifecycle.viewModelScope
import app.cash.turbine.test
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.ChatBots
import dev.kyralabs.pingogram.core.domain.model.LinkTarget
import dev.kyralabs.pingogram.core.domain.model.LocationAccess
import dev.kyralabs.pingogram.core.domain.model.MiniAppTheme
import dev.kyralabs.pingogram.core.domain.repository.BotInfoRepository
import dev.kyralabs.pingogram.core.domain.repository.LinkRepository
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.core.testing.FakeDeviceLocationRepository
import dev.kyralabs.pingogram.core.testing.FakeMiniAppConsentRepository
import dev.kyralabs.pingogram.core.testing.FakeMiniAppRepository
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppEvent
import dev.kyralabs.pingogram.feature.miniapp.bridge.RequestAnswers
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
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A Mini App's location through its screen (`docs/adr/0044-mini-apps.md` point 6): the question among the screen's,
 * Android's permission, the snackbars, and leaving the front (Robolectric for `org.json`, which the answers use).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class MiniAppViewModelLocationTest {
    /** Agreed to already, so the Mini App opens at once. */
    private val consents = FakeMiniAppConsentRepository().apply { confirmed += BOT }
    private val device = FakeDeviceLocationRepository()
    private val created = mutableListOf<MiniAppViewModel>()

    @Before
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @After
    fun tearDown() {
        created.forEach { it.viewModelScope.cancel() }
        Dispatchers.resetMain()
    }

    private fun TestScope.started() =
        MiniAppViewModel(
            MiniAppRoute(BOT, CHAT, MiniAppSource.Button.name, url = "https://example.org/app"),
            FakeMiniAppRepository(),
            NoLinks,
            MiniAppAccess(consents, device),
            MiniAppBots(NoBotInfo) { Outcome.Success(inlineBot()) },
            backgroundScope,
        ).also { created += it }
            .apply {
                onEvent(MiniAppScreenEvent.Start(THEME))
                runCurrent()
            }

    @Test
    fun `a location request asks the user in the screen's question, and the answer is kept for the bot`() =
        runTest {
            val viewModel = started()

            viewModel.effects.test {
                viewModel.onEvent(MiniAppScreenEvent.Page(MiniAppEvent.Location(request = true)))
                runCurrent()
                assertEquals(MiniAppQuestion.Location, viewModel.uiState.value.question)
                assertTrue(viewModel.uiState.value.showsLocationItem)

                viewModel.onEvent(MiniAppScreenEvent.Answer(yes = false))
                runCurrent()

                assertEquals(MiniAppEffect.Answer(RequestAnswers.locationRequested(null)), awaitItem())
            }
            assertEquals(null, viewModel.uiState.value.question)
            assertEquals(false, consents.locationAnswers[BOT])
        }

    @Test
    fun `Android's permission is asked through the screen, and its answer ends the request`() =
        runTest {
            consents.locationAnswers[BOT] = true
            device.access = LocationAccess.None
            val viewModel = started()

            viewModel.onEvent(MiniAppScreenEvent.Page(MiniAppEvent.Location(request = true)))
            runCurrent()
            assertTrue(viewModel.uiState.value.asksLocationPermission)

            viewModel.effects.test {
                viewModel.onEvent(MiniAppScreenEvent.LocationPermissionAnswered)
                runCurrent()

                assertEquals(MiniAppEffect.Answer(RequestAnswers.locationRequested(null)), awaitItem())
            }
            assertFalse(viewModel.uiState.value.asksLocationPermission)
        }

    @Test
    fun `leaving the front stops the lookup, and the page hears there is no location`() =
        runTest {
            consents.locationAnswers[BOT] = true
            val viewModel = started()
            viewModel.onEvent(MiniAppScreenEvent.Page(MiniAppEvent.Location(request = true)))
            runCurrent()
            assertEquals(1, device.searching)

            viewModel.effects.test {
                viewModel.onEvent(MiniAppScreenEvent.Background)
                runCurrent()

                assertEquals(MiniAppEffect.Answer(RequestAnswers.locationRequested(null)), awaitItem())
            }
            assertEquals(0, device.searching)
        }

    @Test
    fun `the location turned off is a snackbar`() =
        runTest {
            consents.locationAnswers[BOT] = true
            device.enabled = false
            val viewModel = started()

            viewModel.effects.test {
                viewModel.onEvent(MiniAppScreenEvent.Page(MiniAppEvent.Location(request = true)))
                runCurrent()

                assertEquals(MiniAppEffect.LocationOff, awaitItem())
                assertEquals(MiniAppEffect.Answer(RequestAnswers.locationRequested(null)), awaitItem())
            }
        }

    @Test
    fun `within 10 seconds of a tap, the page may open the location question`() =
        runTest {
            consents.locationAnswers[BOT] = false
            val viewModel = started()

            viewModel.onEvent(MiniAppScreenEvent.Tapped)
            viewModel.onEvent(MiniAppScreenEvent.Page(MiniAppEvent.OpenLocationSettings))
            runCurrent()

            assertEquals(MiniAppQuestion.Location, viewModel.uiState.value.question)
        }

    @Test
    fun `without a tap, the page opening the location question is ignored`() =
        runTest {
            consents.locationAnswers[BOT] = false
            val viewModel = started()

            viewModel.onEvent(MiniAppScreenEvent.Page(MiniAppEvent.OpenLocationSettings))
            runCurrent()

            assertEquals(null, viewModel.uiState.value.question)
        }

    @Test
    fun `the menu's Location asks again, and the new answer replaces the old one`() =
        runTest {
            consents.locationAnswers[BOT] = false
            val viewModel = started()
            assertTrue(viewModel.uiState.value.showsLocationItem)

            viewModel.onEvent(MiniAppScreenEvent.LocationSettings)
            runCurrent()
            assertEquals(MiniAppQuestion.Location, viewModel.uiState.value.question)

            viewModel.onEvent(MiniAppScreenEvent.Answer(yes = true))
            runCurrent()

            assertEquals(null, viewModel.uiState.value.question)
            assertEquals(true, consents.locationAnswers[BOT])
        }

    private object NoLinks : LinkRepository {
        override suspend fun resolve(link: String): Outcome<LinkTarget> = Outcome.Failure(DomainError.Network)

        override suspend fun prefillDraft(
            chatId: Long,
            text: String,
        ): Outcome<Unit> = Outcome.Failure(DomainError.Network)
    }

    private object NoBotInfo : BotInfoRepository {
        override fun chatBots(chatId: Long): Flow<Outcome<ChatBots>> = flowOf(Outcome.Failure(DomainError.Network))

        override suspend fun sendStartMessage(
            botUserId: Long,
            chatId: Long,
            parameter: String,
        ): Outcome<Unit> = Outcome.Failure(DomainError.Network)
    }

    private companion object {
        const val BOT = 20L
        const val CHAT = 10L
        val THEME = MiniAppTheme(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15)
    }
}
