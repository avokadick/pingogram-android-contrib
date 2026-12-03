package dev.kyralabs.pingogram.feature.miniapp

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.testing.assertAccessible
import dev.kyralabs.pingogram.core.ui.theme.PingogramTheme
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The Mini App screen's controls are named, with 48 dp touch targets ([assertAccessible]), on a compact phone. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = COMPACT)
class MiniAppAccessibilityChecksTest {
    @get:Rule(order = 0)
    val activityRegistration =
        object : ExternalResource() {
            override fun before() {
                val application = RuntimeEnvironment.getApplication()
                shadowOf(application.packageManager)
                    .addActivityIfNotPresent(ComponentName(application, ComponentActivity::class.java))
            }
        }

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun content() = check(previewContent)

    @Test
    fun popup() = check(withPopup)

    @Test
    fun asking() = check(previewAsking)

    @Test
    fun closeQuestion() = check(previewContent.copy(chrome = previewContent.chrome.copy(asksToClose = true)))

    @Test
    fun location() = check(previewContent.copy(question = MiniAppQuestion.Location, showsLocationItem = true))

    @Test
    fun failed() = check(MiniAppUiState(MiniAppPage.Failed(DomainError.Network)))

    private fun check(state: MiniAppUiState) {
        composeRule.setContent {
            PingogramTheme(dynamicColor = false) {
                MiniAppScreen(state, title = "Pizza Bot", onEvent = {}, onReload = {}, page = { Box(it) })
            }
        }
        composeRule.assertAccessible()
    }
}
