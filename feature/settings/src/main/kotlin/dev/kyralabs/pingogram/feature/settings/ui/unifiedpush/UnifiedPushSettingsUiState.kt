package dev.kyralabs.pingogram.feature.settings.ui.unifiedpush

import androidx.compose.runtime.Immutable
import dev.kyralabs.pingogram.core.domain.model.PushTestResult
import dev.kyralabs.pingogram.core.domain.repository.PushDistributor
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * The "Push through UnifiedPush" group of Settings → Notifications (`foss` only,
 * `docs/adr/0043-unifiedpush-for-foss.md`, point 4).
 *
 * @property isOffered the build offers it (`foss`, which lists the distributors).
 * @property enabled the switch is on.
 * @property needsDistributor the user tried to turn it on without a distributor app: the switch stays off and says why.
 * @property choices the distributors to choose from while the picker shows (several installed); empty otherwise.
 * @property distributor the name of the distributor app in use, while one is chosen and installed.
 * @property endpointHost the host of the push address the distributor gave, once it has; ntfy.sh's free tier limits
 *   how many notifications a day it passes on ([hasDailyLimit]).
 * @property canTest the build can send a test push (`foss`); offered once push is registered ([showsTest]).
 * @property isTesting a test push is out, waiting to come back.
 * @property testResult what the last test push showed, until the user closes it.
 */
@Immutable
data class UnifiedPushSettingsUiState(
    val isOffered: Boolean = false,
    val enabled: Boolean = false,
    val needsDistributor: Boolean = false,
    val choices: ImmutableList<PushDistributor> = persistentListOf(),
    val distributor: String? = null,
    val endpointHost: String? = null,
    val canTest: Boolean = false,
    val isTesting: Boolean = false,
    val testResult: PushTestResult? = null,
) {
    /** The push address is on ntfy.sh, whose free tier passes on about 250 notifications a day. */
    val hasDailyLimit: Boolean get() = endpointHost == NTFY_SH

    /** Push is set up: the distributor gave an address. */
    val isRegistered: Boolean get() = enabled && endpointHost != null

    /** "Send test notification" shows: the build can test, and there is an address to test. */
    val showsTest: Boolean get() = canTest && isRegistered

    private companion object {
        const val NTFY_SH = "ntfy.sh"
    }
}

/** What the user does in the UnifiedPush group. */
sealed interface UnifiedPushSettingsEvent {
    /** Turns the switch on or off; on with several distributors asks which first. */
    data class SetEnabled(
        val enabled: Boolean,
    ) : UnifiedPushSettingsEvent

    /** Chose [packageName] in the picker: push turns on through it. */
    data class Choose(
        val packageName: String,
    ) : UnifiedPushSettingsEvent

    /** Closed the picker without choosing: the switch stays off. */
    data object DismissChoices : UnifiedPushSettingsEvent

    /** Tapped "Send test notification": one test push, never more than one at a time. */
    data object SendTest : UnifiedPushSettingsEvent

    /** Closed the test's result. */
    data object DismissTestResult : UnifiedPushSettingsEvent

    /** Chose to set push up again after the test found the registration gone. */
    data object SetUpAgain : UnifiedPushSettingsEvent
}
