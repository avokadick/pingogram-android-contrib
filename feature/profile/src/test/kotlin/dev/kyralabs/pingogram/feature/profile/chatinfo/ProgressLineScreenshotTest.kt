package dev.kyralabs.pingogram.feature.profile.chatinfo

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dev.kyralabs.pingogram.feature.profile.chatinfo.actions.RecentActionsPreviewData
import dev.kyralabs.pingogram.feature.profile.chatinfo.actions.RecentActionsScreen
import dev.kyralabs.pingogram.feature.profile.chatinfo.settings.ChatSettingsPreviewData
import dev.kyralabs.pingogram.feature.profile.chatinfo.settings.ChatSettingsScreen
import dev.kyralabs.pingogram.feature.profile.ui.COMPACT
import dev.kyralabs.pingogram.feature.profile.ui.ScreenshotTheme
import dev.kyralabs.pingogram.feature.profile.ui.ScreenshotVariant
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.TestName
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Goldens of the pages that show their indeterminate progress line: a group's settings while a change is saving, and
 * recent actions while a filter loads. On the paused test clock, so the line shows the same frame in every run; a
 * capture without a test clock draws whatever frame it has reached.
 */
@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalRoborazziApi::class)
class ProgressLineScreenshotTest {
    @get:Rule(order = 0)
    val activityRegistration =
        object : ExternalResource() {
            override fun before() {
                val application = RuntimeEnvironment.getApplication()
                val packageManager = shadowOf(application.packageManager)
                val activity =
                    packageManager.addActivityIfNotPresent(ComponentName(application, ComponentActivity::class.java))
                // No action bar, as the app's activities have none.
                activity.theme = android.R.style.Theme_Material_Light_NoActionBar
                packageManager.addOrUpdateActivity(activity)
            }
        }

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @get:Rule(order = 2)
    val testName = TestName()

    @Test
    @Config(qualifiers = "w411dp-h1400dp-xxhdpi")
    fun chatSettingsSaving() = capture { ChatSettingsScreen(ChatSettingsPreviewData.saving, {}, {}) }

    @Test
    @Config(qualifiers = COMPACT)
    fun recentActionsFiltering() = capture { RecentActionsScreen(RecentActionsPreviewData.filtering, {}, {}) }

    private fun capture(content: @Composable () -> Unit) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent { ScreenshotTheme(ScreenshotVariant.Light, content) }
        composeRule.mainClock.advanceTimeBy(FRAME_MILLIS)
        captureScreenRoboImage("src/test/snapshots/${javaClass.name}.${testName.methodName}.png")
    }

    private companion object {
        /** One frame at 60 Hz. */
        const val FRAME_MILLIS = 16L
    }
}
