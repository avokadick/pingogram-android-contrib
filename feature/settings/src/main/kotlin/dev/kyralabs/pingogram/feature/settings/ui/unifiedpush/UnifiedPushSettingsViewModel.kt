package dev.kyralabs.pingogram.feature.settings.ui.unifiedpush

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.kyralabs.pingogram.core.domain.model.UnifiedPushRegistration
import dev.kyralabs.pingogram.core.domain.repository.PushDistributors
import dev.kyralabs.pingogram.core.domain.repository.UnifiedPushRepository
import dev.kyralabs.pingogram.core.domain.repository.UnifiedPushTester
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.net.URI
import java.net.URISyntaxException
import java.util.Optional
import javax.inject.Inject
import kotlin.jvm.optionals.getOrNull

/**
 * The UnifiedPush switch of Settings → Notifications (`docs/adr/0043-unifiedpush-for-foss.md`, point 4): on, with one
 * distributor it is used, with several the user picks one (the one picked before, while installed, without asking),
 * and with none the switch stays off and says why. Turning it on or off only sets the switch; `UnifiedPushController`
 * registers and unregisters the accounts. Once registered, "Send test notification" sends one test push, only when
 * tapped ([UnifiedPushTester]).
 */
@HiltViewModel
class UnifiedPushSettingsViewModel
    @Inject
    constructor(
        private val repository: UnifiedPushRepository,
        distributors: Optional<PushDistributors>,
        tester: Optional<UnifiedPushTester>,
    ) : ViewModel() {
        private val distributors = distributors.getOrNull()
        private val tester = tester.getOrNull()

        private val mutableUiState =
            MutableStateFlow(
                UnifiedPushSettingsUiState(isOffered = this.distributors != null, canTest = this.tester != null),
            )
        val uiState: StateFlow<UnifiedPushSettingsUiState> = mutableUiState.asStateFlow()

        /** The distributor chosen last, by package name. */
        private var chosen: String? = null

        init {
            if (this.distributors != null) {
                viewModelScope.launch {
                    combine(
                        repository.enabled,
                        repository.distributor.catch { emit(null) },
                        repository.registrations.catch { emit(emptyMap()) },
                    ) { enabled, distributor, registrations -> Triple(enabled, distributor, registrations) }
                        .collect { (enabled, distributor, registrations) -> show(enabled, distributor, registrations) }
                }
            }
        }

        fun onEvent(event: UnifiedPushSettingsEvent) {
            when (event) {
                is UnifiedPushSettingsEvent.SetEnabled -> {
                    if (event.enabled) turnOn() else viewModelScope.launch { repository.setEnabled(false) }
                }

                is UnifiedPushSettingsEvent.Choose -> {
                    use(event.packageName)
                }

                UnifiedPushSettingsEvent.DismissChoices -> {
                    mutableUiState.update { it.copy(choices = persistentListOf()) }
                }

                UnifiedPushSettingsEvent.SendTest -> {
                    sendTest()
                }

                UnifiedPushSettingsEvent.DismissTestResult -> {
                    mutableUiState.update { it.copy(testResult = null) }
                }

                UnifiedPushSettingsEvent.SetUpAgain -> {
                    mutableUiState.update { it.copy(testResult = null) }
                    tester?.let { viewModelScope.launch { it.setUpAgain() } }
                }
            }
        }

        private fun sendTest() {
            val tester = tester ?: return
            if (uiState.value.isTesting) return
            mutableUiState.update { it.copy(isTesting = true, testResult = null) }
            viewModelScope.launch {
                val result = tester.sendTest()
                mutableUiState.update { it.copy(isTesting = false, testResult = result) }
            }
        }

        private fun turnOn() {
            val installed = distributors?.installed() ?: return
            when {
                installed.isEmpty() -> mutableUiState.update { it.copy(needsDistributor = true) }
                installed.any { it.packageName == chosen } -> use(requireNotNull(chosen))
                installed.size == 1 -> use(installed.single().packageName)
                else -> mutableUiState.update { it.copy(choices = installed.toImmutableList()) }
            }
        }

        private fun use(packageName: String) {
            mutableUiState.update { it.copy(choices = persistentListOf(), needsDistributor = false) }
            viewModelScope.launch {
                repository.setDistributor(packageName)
                repository.setEnabled(true)
            }
        }

        private fun show(
            enabled: Boolean,
            distributor: String?,
            registrations: Map<Int, UnifiedPushRegistration>,
        ) {
            chosen = distributor
            val label = distributors?.installed()?.firstOrNull { it.packageName == distributor }?.label
            val host = registrations.values.firstNotNullOfOrNull { it.endpoint }?.let(::hostOf)
            mutableUiState.update {
                it.copy(enabled = enabled, distributor = label, endpointHost = host)
            }
        }
    }

/** The host of [endpoint], lowercase; null when it is no address. */
private fun hostOf(endpoint: String): String? =
    try {
        URI(endpoint).host?.lowercase()
    } catch (_: URISyntaxException) {
        null
    }
