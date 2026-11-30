package dev.kyralabs.pingogram.feature.settings.ui.unifiedpush

import androidx.activity.ComponentActivity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.kyralabs.pingogram.core.domain.repository.PushDistributor
import dev.kyralabs.pingogram.core.testing.assertAccessible
import dev.kyralabs.pingogram.core.ui.theme.PingogramTheme
import dev.kyralabs.pingogram.feature.settings.R
import dev.kyralabs.pingogram.feature.settings.ui.COMPACT
import dev.kyralabs.pingogram.feature.settings.ui.ComponentActivityRegistration
import dev.kyralabs.pingogram.feature.settings.ui.NotificationSettingsScreen
import dev.kyralabs.pingogram.feature.settings.ui.NotificationSettingsUiState
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** "Push through UnifiedPush" in Notifications → Background (`docs/adr/0043-unifiedpush-for-foss.md`, point 4). */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = COMPACT)
class UnifiedPushItemsTest {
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

    private fun switchRow() =
        composeRule.onNode(
            hasText(string(R.string.settings_unified_push)) and
                SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Switch),
        )

    @Test
    fun `without a push app it stays off, says why and links to ntfy`() {
        setScreen(UnifiedPushSettingsUiState(isOffered = true, needsDistributor = true))

        switchRow().performScrollTo().assertIsOff()
        composeRule.onNodeWithText(string(R.string.settings_unified_push_needs_distributor)).assertExists()
        composeRule.onNodeWithText(string(R.string.settings_unified_push_get_ntfy)).performScrollTo().assertExists()
        composeRule.onNodeWithText(string(R.string.settings_unified_push_footer)).performScrollTo().assertExists()
        composeRule.assertAccessible()
        switchRow().performClick()

        assertEquals(listOf<UnifiedPushSettingsEvent>(UnifiedPushSettingsEvent.SetEnabled(true)), events)
    }

    @Test
    fun `on ntfy sh it names the push app and says the daily limit`() {
        setScreen(
            UnifiedPushSettingsUiState(
                isOffered = true,
                enabled = true,
                distributor = "ntfy",
                endpointHost = "ntfy.sh",
            ),
        )

        switchRow().performScrollTo().assertIsOn()
        composeRule.onNodeWithText("Through ntfy").assertExists()
        composeRule.onNodeWithText(string(R.string.settings_unified_push_daily_limit)).performScrollTo().assertExists()
        composeRule.onNodeWithText(string(R.string.settings_keep_connected_not_needed)).assertExists()
        composeRule.assertAccessible()
    }

    @Test
    fun `another server has no daily limit row`() {
        setScreen(
            UnifiedPushSettingsUiState(
                isOffered = true,
                enabled = true,
                distributor = "ntfy",
                endpointHost = "push.example.org",
            ),
        )

        composeRule.onNodeWithText(string(R.string.settings_unified_push_daily_limit)).assertDoesNotExist()
    }

    @Test
    fun `with several push apps the picked one is chosen and cancel dismisses`() {
        setScreen(
            UnifiedPushSettingsUiState(
                isOffered = true,
                choices =
                    persistentListOf(
                        PushDistributor("io.heckel.ntfy", "ntfy"),
                        PushDistributor("org.example.up", "Other"),
                    ),
            ),
        )

        composeRule.assertAccessible()
        composeRule.onNodeWithText("ntfy").performClick()
        composeRule.onNodeWithText(string(R.string.settings_unified_push_choose_cancel)).performClick()

        assertEquals(
            listOf(UnifiedPushSettingsEvent.Choose("io.heckel.ntfy"), UnifiedPushSettingsEvent.DismissChoices),
            events,
        )
    }

    @Test
    fun `not offered only Keep connected shows`() {
        setScreen(UnifiedPushSettingsUiState())

        composeRule.onNodeWithText(string(R.string.settings_unified_push)).assertDoesNotExist()
        composeRule.onNodeWithText(string(R.string.settings_unified_push_footer)).assertDoesNotExist()
    }
}
