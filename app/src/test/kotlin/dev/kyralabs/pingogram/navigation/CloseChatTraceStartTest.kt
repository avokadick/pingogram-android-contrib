package dev.kyralabs.pingogram.navigation

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.kyralabs.pingogram.core.navigation.ArchiveRoute
import dev.kyralabs.pingogram.core.navigation.ChatRoute
import dev.kyralabs.pingogram.core.navigation.ChatsRoute
import dev.kyralabs.pingogram.ui.ActivityRegistration
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** [CloseChatTraceStart]: `closeChat` begins when Back leaves a conversation for the chat list, and only then. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class CloseChatTraceStartTest {
    @get:Rule(order = 0)
    val activityRegistration = ActivityRegistration(ComponentActivity::class.java)

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private lateinit var navController: NavHostController
    private var closes = 0

    private fun setContent() {
        composeRule.setContent {
            navController = rememberNavController()
            CloseChatTraceStart(navController, onClose = { closes++ })
            NavHost(navController, startDestination = ChatsRoute) {
                composable<ChatsRoute> {}
                composable<ArchiveRoute> {}
                composable<ChatRoute> {}
            }
        }
        composeRule.waitForIdle()
    }

    private fun go(action: NavHostController.() -> Unit) {
        composeRule.runOnIdle { navController.action() }
        composeRule.waitForIdle()
    }

    @Test
    fun `back from a conversation to the chat list begins the section, opening one does not`() {
        setContent()

        go { navigate(ChatRoute(CHAT)) }
        val afterOpening = closes
        go { popBackStack() }

        assertEquals(0, afterOpening)
        assertEquals(1, closes)
    }

    @Test
    fun `back from a chat opened from another chat begins it only when the list comes back`() {
        setContent()

        go { navigate(ChatRoute(CHAT)) }
        go { navigate(ChatRoute(OTHER_CHAT)) }
        go { popBackStack() }
        val backToFirstChat = closes
        go { popBackStack() }

        assertEquals(0, backToFirstChat)
        assertEquals(1, closes)
    }

    @Test
    fun `back from a conversation to anything but the chat list begins nothing`() {
        setContent()

        go { navigate(ArchiveRoute) }
        go { navigate(ChatRoute(CHAT)) }
        go { popBackStack() }

        assertEquals(0, closes)
    }

    private companion object {
        const val CHAT = 100L
        const val OTHER_CHAT = 200L
    }
}
