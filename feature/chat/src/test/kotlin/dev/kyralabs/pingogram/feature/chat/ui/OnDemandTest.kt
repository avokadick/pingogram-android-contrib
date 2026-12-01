package dev.kyralabs.pingogram.feature.chat.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** [OnDemand]: a sheet's view model is made only once asked for, and gets every event, the ones sent before it too. */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = COMPACT)
class OnDemandTest {
    @get:Rule(order = 0)
    val componentActivity = ComponentActivityRegistration()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `events sent before the target exists wait for it, in order, and later ones go straight to it`() {
        val onDemand = OnDemand<String>(mutableStateOf(false))
        val received = mutableListOf<String>()

        onDemand.send("open")
        onDemand.send("pick")
        val requested = onDemand.isRequested
        onDemand.attach { received += it }
        onDemand.send("close")

        assertTrue(requested)
        assertEquals(listOf("open", "pick", "close"), received)
    }

    @Test
    fun `nothing is made until the first event asks for it, then it is made once and gets them all`() {
        var made = 0
        val received = mutableListOf<String>()
        lateinit var onDemand: OnDemand<String>
        composeRule.setContent {
            onDemand = rememberOnDemand()
            onDemand.viewModelOrNull(
                create = {
                    viewModel {
                        made++
                        Recorder(received)
                    }
                },
                deliver = Recorder::record,
            )
        }

        composeRule.waitForIdle()
        val beforeAsked = made
        composeRule.runOnIdle {
            onDemand.send("open")
            onDemand.send("pick")
        }
        composeRule.runOnIdle { onDemand.send("close") }
        composeRule.waitForIdle()

        assertEquals(0, beforeAsked)
        assertEquals(1, made)
        assertEquals(listOf("open", "pick", "close"), received)
    }

    private class Recorder(
        private val received: MutableList<String>,
    ) : ViewModel() {
        fun record(event: String) {
            received += event
        }
    }
}
