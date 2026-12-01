package dev.kyralabs.pingogram.feature.profile.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dev.kyralabs.pingogram.feature.profile.ui.preview.ProfilePreviewData
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Goldens of a bot's profile with its four pills (Message, then "Open app" for its main Mini App, Mute and Share; owner
 * decision 2026-12-01): in one row on a 411 dp phone, light and dark; stacked at 200% font, and on a 360 dp phone,
 * where "Message" would not fit a quarter of the row.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = COMPACT)
class ProfileOpenAppScreenshotTest {
    @get:Rule(order = 0)
    val componentActivity = ComponentActivityRegistration()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun light() = capture(ScreenshotVariant.Light)

    @Test
    fun dark() = capture(ScreenshotVariant.Dark)

    @Test
    @Config(fontScale = 2f)
    fun fontScale200() = capture(ScreenshotVariant.Light, "fontScale200")

    @Test
    @Config(qualifiers = NARROW)
    fun narrow360() = capture(ScreenshotVariant.Light, "narrow360")

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(
        variant: ScreenshotVariant,
        name: String = variant.goldenName,
    ) {
        val bot = ProfilePreviewData.bot
        val state = bot.copy(actions = bot.actions.copy(miniAppBotName = "Sticker Finder"))
        composeRule.setContent {
            ScreenshotTheme(variant) {
                ProfileScreen(
                    gridState = rememberLazyGridState(),
                    state = state,
                    media = ProfilePreviewData.media,
                    onEvent = {},
                    onMediaEvent = {},
                    onBack = {},
                    mediaActions = SharedMediaActions({ _, _ -> }, { _, _ -> }, {}),
                )
            }
        }
        composeRule.waitForIdle()
        captureScreenRoboImage(
            "src/test/snapshots/dev.kyralabs.pingogram.feature.profile.ui.ProfileOpenAppScreenshotTest.$name.png",
        )
    }
}
