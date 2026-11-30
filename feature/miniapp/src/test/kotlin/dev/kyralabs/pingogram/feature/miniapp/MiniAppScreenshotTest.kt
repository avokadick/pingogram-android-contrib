package dev.kyralabs.pingogram.feature.miniapp

import androidx.compose.foundation.layout.Box
import com.github.takahirom.roborazzi.captureRoboImage
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.domain.model.ThemeMode
import dev.kyralabs.pingogram.core.ui.theme.PingogramTheme
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Goldens of the Mini App screen (`docs/TESTING.md`) around an empty page: its buttons and the page's colors in light
 * and dark, full screen, a failure, an insecure address, and the page with buttons at 200% font scale. Brand colors.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = COMPACT)
class MiniAppScreenshotTest {
    @Test
    fun contentLight() = capture(ThemeMode.Light, previewContent)

    @Test
    fun contentDark() = capture(ThemeMode.Dark, previewContent)

    @Test
    fun fullscreenDark() =
        capture(ThemeMode.Dark, previewContent.copy(chrome = previewContent.chrome.copy(isFullscreen = true)))

    @Test
    fun failedLight() = capture(ThemeMode.Light, MiniAppUiState(MiniAppPage.Failed(DomainError.Network)))

    @Test
    fun insecureDark() = capture(ThemeMode.Dark, MiniAppUiState(MiniAppPage.Insecure))

    /** At 200% font scale (`REQUIREMENTS.md` §6.3): the title ellipsizes, the buttons grow and never clip. */
    @Test
    @Config(fontScale = 2f)
    fun contentFontScale200() = capture(ThemeMode.Light, previewContent)

    private fun capture(
        themeMode: ThemeMode,
        state: MiniAppUiState,
    ) = captureRoboImage {
        PingogramTheme(themeMode = themeMode, dynamicColor = false) {
            MiniAppScreen(state, title = "Pizza Bot", onEvent = {}, onReload = {}, page = { Box(it) })
        }
    }
}

/** A compact phone in portrait (`docs/TESTING.md`). */
const val COMPACT = "w411dp-h891dp-xxhdpi"
