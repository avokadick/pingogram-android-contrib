package dev.kyralabs.pingogram.feature.miniapp

import android.content.ComponentName
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import dev.kyralabs.pingogram.core.ui.theme.PingogramTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** The consent dialog's links: the bot's privacy policy opens in the browser, and without one a snackbar says so. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = COMPACT)
class MiniAppConsentLinksTest {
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

    // The platform's handler, as the dialog's own window provides it: Robolectric records what it starts, and with
    // checkActivities it fails as a device without a browser does.
    private fun show() {
        composeRule.setContent {
            PingogramTheme(dynamicColor = false) {
                MiniAppScreen(previewAsking, title = "Pizza Bot", onEvent = {}, onReload = {}, page = { Box(it) })
            }
        }
    }

    private fun tapPrivacyPolicy() {
        val policy = composeRule.onNodeWithText(string(R.string.miniapp_consent_policy))
        policy.performSemanticsAction(SemanticsActions.OnClick)
    }

    private fun string(id: Int) = composeRule.activity.getString(id)

    @Test
    fun `the privacy policy opens the bot's address`() {
        show()

        tapPrivacyPolicy()

        val started = shadowOf(RuntimeEnvironment.getApplication()).nextStartedActivity
        assertEquals(Uri.parse("https://example.org/privacy"), started?.data)
    }

    @Test
    fun `without an app to open it, a snackbar says the link can't be opened`() {
        shadowOf(RuntimeEnvironment.getApplication()).checkActivities(true)
        show()

        tapPrivacyPolicy()

        composeRule.onNodeWithText(string(R.string.miniapp_link_unavailable)).assertExists()
    }
}
