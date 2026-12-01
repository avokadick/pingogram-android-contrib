package dev.kyralabs.pingogram.feature.settings.ui.unifiedpush

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.kyralabs.pingogram.core.domain.model.PushTestResult
import dev.kyralabs.pingogram.core.testing.assertAccessible
import dev.kyralabs.pingogram.core.ui.theme.PingogramTheme
import dev.kyralabs.pingogram.feature.settings.R
import dev.kyralabs.pingogram.feature.settings.ui.COMPACT
import dev.kyralabs.pingogram.feature.settings.ui.ComponentActivityRegistration
import dev.kyralabs.pingogram.feature.settings.ui.NotificationSettingsScreen
import dev.kyralabs.pingogram.feature.settings.ui.NotificationSettingsUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** "Send test notification" and its result (`docs/adr/0043-unifiedpush-for-foss.md`): only on tap, said plainly. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = COMPACT)
class UnifiedPushTestResultTest {
    @get:Rule(order = 0)
    val activityRegistration = ComponentActivityRegistration()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val events = mutableListOf<UnifiedPushSettingsEvent>()

    private fun setScreen(unifiedPush: UnifiedPushSettingsUiState) {
        composeRule.setContent {
            PingogramTheme(dynamicColor = false) {
                NotificationSettingsScreen(
                    state = NotificationSettingsUiState(isKeepConnectedOffered = true),
                    onEvent = {},
                    onOpen = {},
                    onBack = {},
                    unifiedPush = unifiedPush,
                    onUnifiedPushEvent = { events += it },
                )
            }
        }
    }

    private fun string(id: Int) = RuntimeEnvironment.getApplication().getString(id)

    @Test
    fun `the test row says it contacts the push server, and a tap sends the test`() {
        setScreen(REGISTERED)

        composeRule.onNodeWithText(string(R.string.settings_unified_push_test_summary)).performScrollTo()
        composeRule.assertAccessible()
        composeRule.onNodeWithText(string(R.string.settings_unified_push_test)).performClick()

        assertEquals(listOf<UnifiedPushSettingsEvent>(UnifiedPushSettingsEvent.SendTest), events)
    }

    @Test
    fun `while a test is out, the row says so and takes no second tap`() {
        setScreen(REGISTERED.copy(isTesting = true))

        composeRule.onNodeWithText(string(R.string.settings_unified_push_test_sending)).performScrollTo()
        composeRule.onNodeWithText(string(R.string.settings_unified_push_test)).assertIsNotEnabled()
    }

    @Test
    fun `each result says it holds for the network the phone is on now`() {
        val results =
            listOf(
                PushTestResult.Works to R.string.settings_unified_push_test_works_text,
                PushTestResult.DailyLimit(null) to R.string.settings_unified_push_test_limit_text_unknown,
                PushTestResult.NotDelivering to R.string.settings_unified_push_test_failed_text,
            )
        var shown by mutableStateOf<PushTestResult>(results.first().first)
        composeRule.setContent {
            PingogramTheme(dynamicColor = false) {
                UnifiedPushTestResult(REGISTERED.copy(testResult = shown), onEvent = { events += it })
            }
        }

        results.forEach { (result, text) ->
            shown = result
            composeRule.onNodeWithText(string(text)).assertExists()
            composeRule.onNodeWithText(string(R.string.settings_unified_push_test_network)).assertExists()
        }
        composeRule.assertAccessible()
        composeRule.onNodeWithText(string(R.string.settings_unified_push_test_done)).performClick()

        assertEquals(listOf<UnifiedPushSettingsEvent>(UnifiedPushSettingsEvent.DismissTestResult), events)
    }

    @Test
    fun `a gone registration offers to set push up again, or to cancel`() {
        setScreen(REGISTERED.copy(testResult = PushTestResult.RegistrationGone))

        composeRule.onNodeWithText(string(R.string.settings_unified_push_test_gone_text)).assertExists()
        composeRule.assertAccessible()
        composeRule.onNodeWithText(string(R.string.settings_unified_push_choose_cancel)).performClick()
        composeRule.onNodeWithText(string(R.string.settings_unified_push_test_set_up_again)).performClick()

        assertEquals(
            listOf(UnifiedPushSettingsEvent.DismissTestResult, UnifiedPushSettingsEvent.SetUpAgain),
            events,
        )
    }

    private companion object {
        val REGISTERED =
            UnifiedPushSettingsUiState(
                isOffered = true,
                enabled = true,
                distributor = "ntfy",
                endpointHost = "ntfy.sh",
                canTest = true,
            )
    }
}
