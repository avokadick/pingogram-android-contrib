package dev.kyralabs.pingogram.feature.chat.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dev.kyralabs.pingogram.core.domain.model.AccountWallpapers
import dev.kyralabs.pingogram.core.domain.model.ThemeMode
import dev.kyralabs.pingogram.core.domain.model.Wallpaper
import dev.kyralabs.pingogram.core.ui.theme.PingogramTheme
import dev.kyralabs.pingogram.feature.chat.ui.preview.PinnedPreviewData
import dev.kyralabs.pingogram.feature.chat.ui.wallpaper.ConversationWallpaper
import dev.kyralabs.pingogram.feature.chat.ui.wallpaper.LocalConversationWallpaper
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Goldens of the pinned messages bar on a compact phone, light and dark, and on an expanded window (`docs/TESTING.md`,
 * `REQUIREMENTS.md` FR-C9): one pinned message the user may unpin in a private chat, the second newest of five in a
 * group ("4 of 5", its segment second from the bottom), which the user may only hide, floating over the messages with
 * and without a wallpaper. Brand colors.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(qualifiers = COMPACT)
class PinnedMessagesScreenshotTest(
    private val stateName: String,
) {
    @get:Rule(order = 0)
    val componentActivity = ComponentActivityRegistration()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun light() = capture("light", ThemeMode.Light)

    @Test
    fun dark() = capture("dark", ThemeMode.Dark)

    @Test
    @Config(qualifiers = EXPANDED)
    fun expanded() = capture("expanded", ThemeMode.Light)

    /** At 200% font scale (`REQUIREMENTS.md` §6.3), the state with the most text: it grows and never clips. */
    @Test
    @Config(fontScale = FONT_SCALE_200)
    fun fontScale200() {
        assumeTrue(stateName == "many")
        capture("fontScale200", ThemeMode.Light)
    }

    /** Over a wallpaper, the state with the most text: only the bar's card is drawn, the wallpaper runs under it. */
    @Test
    fun wallpaperLight() {
        assumeTrue(stateName == "many")
        capture("wallpaperLight", ThemeMode.Light, WALLPAPER)
    }

    @Test
    fun wallpaperDark() {
        assumeTrue(stateName == "many")
        capture("wallpaperDark", ThemeMode.Dark, WALLPAPER)
    }

    @Test
    @Config(fontScale = FONT_SCALE_200)
    fun wallpaperFontScale200() {
        assumeTrue(stateName == "many")
        capture("wallpaperFontScale200", ThemeMode.Light, WALLPAPER)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(
        variant: String,
        themeMode: ThemeMode,
        wallpaper: ConversationWallpaper = ConversationWallpaper(),
    ) {
        val state = STATES.getValue(stateName)
        composeRule.setContent {
            PingogramTheme(themeMode = themeMode, dynamicColor = false) {
                CompositionLocalProvider(LocalConversationWallpaper provides wallpaper) {
                    ChatScreen(state = state, onEvent = {}, onBack = {})
                }
            }
        }
        composeRule.waitForIdle()
        captureScreenRoboImage(goldenPath(javaClass, "$stateName.$variant"))
    }

    companion object {
        private val FILL = Wallpaper.Fill(1, persistentListOf(0x4B74B4, 0xA0C9E8), rotationDegrees = 45)
        private val WALLPAPER = ConversationWallpaper(account = AccountWallpapers(light = FILL, dark = FILL))

        val STATES: Map<String, ChatUiState> =
            with(PinnedPreviewData) {
                mapOf("one" to privateWithPin, "many" to groupWithPins, "file" to groupWithFile)
            }

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun states(): List<Array<Any>> = STATES.keys.map { arrayOf(it) }
    }
}
