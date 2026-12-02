package dev.kyralabs.pingogram.widget

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.kyralabs.pingogram.R
import dev.kyralabs.pingogram.core.navigation.ChatsRoute
import dev.kyralabs.pingogram.core.navigation.WidgetReplyRoute
import dev.kyralabs.pingogram.core.ui.component.LocalLockedChatGate
import dev.kyralabs.pingogram.ui.ActivityRegistration
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** The reply sheet of a Conversation widget's Reply stays behind the locked-chat gate, as the conversation does. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class WidgetReplyGateTest {
    @get:Rule(order = 0)
    val activityRegistration = ActivityRegistration(ComponentActivity::class.java)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `a widget's reply asks the gate for its chat, and shows nothing of it while the gate holds it`() {
        val asked = mutableListOf<Long>()
        lateinit var navController: NavHostController
        composeRule.setContent {
            // A gate holding every chat: it draws nothing in the sheet's place.
            CompositionLocalProvider(LocalLockedChatGate provides { chatId, _ -> SideEffect { asked += chatId } }) {
                navController = rememberNavController()
                NavHost(navController, startDestination = ChatsRoute) {
                    composable<ChatsRoute> {}
                    widgetReply(onClose = {})
                }
            }
        }

        composeRule.runOnIdle { navController.navigate(WidgetReplyRoute(TRIP)) }
        composeRule.waitForIdle()

        assertEquals(listOf(TRIP), asked.distinct())
        val replyTo = RuntimeEnvironment.getApplication().getString(R.string.widget_reply_to)
        composeRule.onNodeWithText(replyTo).assertDoesNotExist()
    }

    private companion object {
        const val TRIP = -100L
    }
}
