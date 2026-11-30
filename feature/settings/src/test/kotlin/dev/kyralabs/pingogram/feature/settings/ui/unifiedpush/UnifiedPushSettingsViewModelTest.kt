package dev.kyralabs.pingogram.feature.settings.ui.unifiedpush

import dev.kyralabs.pingogram.core.domain.model.UnifiedPushRegistration
import dev.kyralabs.pingogram.core.domain.repository.PushDistributor
import dev.kyralabs.pingogram.core.domain.repository.PushDistributors
import dev.kyralabs.pingogram.core.testing.FakeUnifiedPushRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.Optional

@OptIn(ExperimentalCoroutinesApi::class)
class UnifiedPushSettingsViewModelTest {
    private val repository = FakeUnifiedPushRepository()
    private val installed = mutableListOf<PushDistributor>()
    private val distributors =
        object : PushDistributors {
            override fun installed(): List<PushDistributor> = installed.toList()
        }

    private fun viewModel(offered: Boolean = true) =
        UnifiedPushSettingsViewModel(repository, if (offered) Optional.of(distributors) else Optional.empty())

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a build without distributors does not offer it`() =
        runTest {
            assertFalse(viewModel(offered = false).uiState.value.isOffered)
            assertTrue(viewModel().uiState.value.isOffered)
        }

    @Test
    fun `without a distributor app the switch stays off and says why`() =
        runTest {
            val viewModel = viewModel()

            viewModel.onEvent(UnifiedPushSettingsEvent.SetEnabled(true))

            assertTrue(viewModel.uiState.value.needsDistributor)
            assertFalse(repository.enabled.value)
        }

    @Test
    fun `with one distributor it is used, and turning off only sets the switch`() =
        runTest {
            installed += NTFY
            val viewModel = viewModel()

            viewModel.onEvent(UnifiedPushSettingsEvent.SetEnabled(true))
            assertEquals(NTFY.packageName, repository.distributor.value)
            assertTrue(repository.enabled.value)
            assertEquals("ntfy", viewModel.uiState.value.distributor)

            viewModel.onEvent(UnifiedPushSettingsEvent.SetEnabled(false))
            assertFalse(repository.enabled.value)
            assertEquals(NTFY.packageName, repository.distributor.value)
        }

    @Test
    fun `with several the user picks one, the one picked before is used again, and closing the picker leaves it off`() =
        runTest {
            installed += listOf(NTFY, SUNUP)
            val viewModel = viewModel()

            viewModel.onEvent(UnifiedPushSettingsEvent.SetEnabled(true))
            assertEquals(listOf(NTFY, SUNUP), viewModel.uiState.value.choices)
            viewModel.onEvent(UnifiedPushSettingsEvent.DismissChoices)
            assertTrue(
                viewModel.uiState.value.choices
                    .isEmpty(),
            )
            assertFalse(repository.enabled.value)

            viewModel.onEvent(UnifiedPushSettingsEvent.SetEnabled(true))
            viewModel.onEvent(UnifiedPushSettingsEvent.Choose(SUNUP.packageName))
            assertEquals(SUNUP.packageName, repository.distributor.value)
            assertTrue(repository.enabled.value)

            viewModel.onEvent(UnifiedPushSettingsEvent.SetEnabled(false))
            viewModel.onEvent(UnifiedPushSettingsEvent.SetEnabled(true))
            assertTrue(
                viewModel.uiState.value.choices
                    .isEmpty(),
            )
            assertTrue(repository.enabled.value)
        }

    @Test
    fun `an address on ntfy sh has the daily limit, another server has none`() =
        runTest {
            installed += NTFY
            repository.enabled.value = true
            val viewModel = viewModel()
            assertNull(viewModel.uiState.value.endpointHost)

            repository.registrations.value = mapOf(0 to registration("https://ntfy.sh/upAbC?up=1"))
            assertTrue(viewModel.uiState.value.hasDailyLimit)
            assertTrue(viewModel.uiState.value.isRegistered)

            repository.registrations.value = mapOf(0 to registration("https://push.example.org/upAbC"))
            assertFalse(viewModel.uiState.value.hasDailyLimit)
        }

    private fun registration(endpoint: String) =
        UnifiedPushRegistration(NTFY.packageName, "token", "public", "private", "secret", endpoint)

    private companion object {
        val NTFY = PushDistributor("io.heckel.ntfy", "ntfy")
        val SUNUP = PushDistributor("org.unifiedpush.distributor.sunup", "Sunup")
    }
}
