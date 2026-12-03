package dev.kyralabs.pingogram.feature.miniapp

import android.Manifest
import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import dev.kyralabs.pingogram.core.testing.FakeActivityResultRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/**
 * The screen's part in a page's location (`docs/adr/0044-mini-apps.md` point 6): the Mini App leaves the front when
 * the screen stops, but not for a configuration change, and Android's permissions are asked together, once.
 */
@RunWith(RobolectricTestRunner::class)
class MiniAppLocationEffectsTest {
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

    private val registry = FakeActivityResultRegistry()

    @Test
    fun `the screen stopping leaves the front, a configuration change does not`() {
        val owner = Owner()
        var changing = true
        var left = 0
        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) { MiniAppLeaveEffect({ changing }) { left++ } }
        }

        composeRule.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.CREATED }
        assertEquals(0, left)

        composeRule.runOnIdle {
            owner.lifecycle.currentState = Lifecycle.State.RESUMED
            changing = false
            owner.lifecycle.currentState = Lifecycle.State.CREATED
        }
        assertEquals(1, left)
    }

    @Test
    fun `both permissions are asked together, once through a configuration change, and the answer is heard`() {
        val restoration = StateRestorationTester(composeRule)
        var asks by mutableStateOf(true)
        var answered = 0
        restoration.setContent {
            CompositionLocalProvider(LocalActivityResultRegistryOwner provides registry.owner) {
                MiniAppLocationPermission(asks) { answered++ }
            }
        }
        composeRule.waitForIdle()
        val launch = registry.launchesOf<RequestMultiplePermissions>().single()
        assertEquals(LOCATION, (launch.input as Array<*>).toList())

        restoration.emulateSavedInstanceStateRestore()
        composeRule.waitForIdle()
        assertEquals(1, registry.launchesOf<RequestMultiplePermissions>().size)

        registry.answer(launch, mapOf(LOCATION.first() to false, LOCATION.last() to true))
        composeRule.runOnIdle { asks = false }
        composeRule.runOnIdle { asks = true }
        composeRule.waitForIdle()

        assertEquals(1, answered)
        assertEquals(2, registry.launchesOf<RequestMultiplePermissions>().size)
    }

    /** A screen's lifecycle the test moves itself. */
    private class Owner : LifecycleOwner {
        override val lifecycle = LifecycleRegistry(this).apply { currentState = Lifecycle.State.RESUMED }
    }

    private companion object {
        val LOCATION = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
    }
}
