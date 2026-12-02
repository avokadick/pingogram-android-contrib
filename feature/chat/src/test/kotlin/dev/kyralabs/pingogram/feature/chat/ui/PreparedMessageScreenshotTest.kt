package dev.kyralabs.pingogram.feature.chat.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dev.kyralabs.pingogram.feature.chat.ui.bots.PreparedMessageBottomSheet
import dev.kyralabs.pingogram.feature.chat.ui.bots.PreparedMessageSheet
import dev.kyralabs.pingogram.feature.chat.ui.content.rememberSampleMinithumbnail
import dev.kyralabs.pingogram.feature.chat.ui.preview.PreparedMessagePreviewData
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Goldens of the sheet of a message a bot prepared for its Mini App (`docs/TESTING.md`, `docs/DESIGN_SYSTEM.md` §6
 * "Mini App"): the bot's result as an article row with a chat picked, a photo and a video cell, the message being read
 * and no chat to send it to, light and dark, and the article at 200% font. Brand colors.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = COMPACT)
class PreparedMessageScreenshotTest {
    @get:Rule(order = 0)
    val componentActivity = ComponentActivityRegistration()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun articleLight() = capture("article", ScreenshotVariant.Light) { PreparedMessagePreviewData.article }

    @Test
    fun articleDark() = capture("article", ScreenshotVariant.Dark) { PreparedMessagePreviewData.article }

    @Test
    @Config(fontScale = 2f)
    fun articleFontScale200() =
        capture("article.fontScale200", ScreenshotVariant.Light) { PreparedMessagePreviewData.article }

    @Test
    fun photoLight() =
        capture("photo", ScreenshotVariant.Light) {
            PreparedMessagePreviewData.photo(rememberSampleMinithumbnail())
        }

    @Test
    fun photoDark() =
        capture("photo", ScreenshotVariant.Dark) {
            PreparedMessagePreviewData.photo(rememberSampleMinithumbnail())
        }

    @Test
    fun videoLight() =
        capture("video", ScreenshotVariant.Light) {
            PreparedMessagePreviewData.video(rememberSampleMinithumbnail())
        }

    @Test
    fun videoDark() =
        capture("video", ScreenshotVariant.Dark) {
            PreparedMessagePreviewData.video(rememberSampleMinithumbnail())
        }

    @Test
    fun loadingLight() = capture("loading", ScreenshotVariant.Light) { PreparedMessagePreviewData.loading }

    @Test
    fun loadingDark() = capture("loading", ScreenshotVariant.Dark) { PreparedMessagePreviewData.loading }

    @Test
    fun emptyLight() = capture("empty", ScreenshotVariant.Light) { PreparedMessagePreviewData.empty }

    @Test
    fun emptyDark() = capture("empty", ScreenshotVariant.Dark) { PreparedMessagePreviewData.empty }

    /** On the paused test clock, a fixed time on, so the sheet has risen and the loading indicator draws one frame. */
    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(
        name: String,
        variant: ScreenshotVariant,
        sheet: @Composable () -> PreparedMessageSheet,
    ) {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent { ScreenshotTheme(variant) { PreparedMessageBottomSheet(sheet(), onEvent = {}) } }
        composeRule.mainClock.advanceTimeBy(SETTLE_MILLIS)
        captureScreenRoboImage(goldenPath(javaClass, "$name.${variant.goldenName}"))
    }

    private companion object {
        /** Long enough for the sheet's spring and the loading indicator's delay. */
        const val SETTLE_MILLIS = 2_000L
    }
}
