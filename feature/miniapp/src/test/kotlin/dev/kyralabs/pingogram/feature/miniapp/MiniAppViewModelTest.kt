package dev.kyralabs.pingogram.feature.miniapp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.CreationExtras
import app.cash.turbine.test
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.MiniAppTheme
import dev.kyralabs.pingogram.core.domain.model.MiniAppUrl
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.core.testing.FakeMiniAppRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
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
    ) = MiniAppViewModel(MiniAppRoute(BOT, CHAT, source.name, url = BUTTON_URL), repository, appScope)
        .also { created += it }

    private fun TestScope.started(source: MiniAppSource = MiniAppSource.Button) =
        viewModel(source).apply {
            onEvent(MiniAppScreenEvent.Start(THEME))
            runCurrent()
        }

    @Test
    fun `waits for the screen's colors before asking for the address`() =
        runTest {
            val viewModel = viewModel()
            runCurrent()

            assertEquals(MiniAppPage.Loading, viewModel.uiState.value.page)
            assertTrue(repository.opened.isEmpty())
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
    fun `the screen starting again keeps the page`() =
        runTest {
            val viewModel = started()

            viewModel.onEvent(MiniAppScreenEvent.Start(THEME))
            runCurrent()

            assertEquals(1, repository.opened.size)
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
    fun `closing ends the launch once and leaves the screen`() =
        runTest {
            val viewModel = started()

            viewModel.effects.test {
                viewModel.onEvent(MiniAppScreenEvent.Close)
                runCurrent()
                clear(viewModel)
                runCurrent()

                assertEquals(MiniAppEffect.Close, awaitItem())
            }
            assertEquals(listOf(FakeMiniAppRepository.LAUNCH_ID), repository.closed)
        }

    @Test
    fun `leaving the screen ends the launch`() =
        runTest {
            val viewModel = started()

            clear(viewModel)
            runCurrent()

            assertEquals(listOf(FakeMiniAppRepository.LAUNCH_ID), repository.closed)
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
