package dev.kyralabs.pingogram.feature.settings.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import dev.kyralabs.pingogram.core.domain.model.AppearanceSettings
import dev.kyralabs.pingogram.core.domain.model.ChatWallpaperSeeds
import dev.kyralabs.pingogram.core.domain.model.ColorSource
import dev.kyralabs.pingogram.core.domain.model.Contrast
import dev.kyralabs.pingogram.core.domain.model.ThemeMode
import dev.kyralabs.pingogram.core.domain.model.ThemePalette
import dev.kyralabs.pingogram.core.ui.theme.prepareChatWallpaperSchemes
import dev.kyralabs.pingogram.core.ui.theme.themeColorScheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The Theme page (`docs/adr/0016-color-themes.md`): a generated theme chosen, in its own colors as the app shows it
 * then, light and dark; the wallpaper's colors chosen (a stand-in wallpaper); before Android 12, without them; on an
 * expanded window; and AMOLED black, high contrast and right to left (`docs/DESIGN_SYSTEM.md` §12).
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = COMPACT)
class ColorThemeScreenScreenshotTest {
    @get:Rule(order = 0)
    val activityRegistration = ComponentActivityRegistration()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun loadingLight() =
        composeRule.captureScreen(javaClass, "loadingLight", ThemeMode.Light) {
            ColorThemeScreen(state = ColorThemeUiState.Loading, onSelect = {}, onBack = {})
        }

    @Test
    fun tealLight() = capture("tealLight", ThemeMode.Light, ThemePalette.Teal)

    @Test
    fun pinkDark() = capture("pinkDark", ThemeMode.Dark, ThemePalette.Pink)

    @Test
    fun monochromeLight() = capture("monochromeLight", ThemeMode.Light, ThemePalette.Monochrome)

    @Test
    fun withoutWallpaperColorsLight() =
        capture("withoutWallpaperColorsLight", ThemeMode.Light, ThemePalette.Pingogram, wallpaper = false)

    @Test
    fun wallpaperChosenDark() =
        composeRule.captureScreen(javaClass, "wallpaperChosenDark", ThemeMode.Dark) {
            ColorThemeScreen(
                state =
                    ColorThemeUiState.Content(
                        AppearanceSettings(themeMode = ThemeMode.Dark, colorSource = ColorSource.PhoneWallpaper),
                    ),
                onSelect = {},
                onBack = {},
                wallpaperSchemes = StandInWallpaper,
            )
        }

    // The chat wallpaper's colors chosen (ADR 0045): its chip in a warm photo's colors, or without a seed the basic
    // color with a line saying so.
    @Test
    fun chatWallpaperChosenLight() = captureChatWallpaper("chatWallpaperChosenLight", WARM)

    @Test
    fun chatWallpaperWithoutSeedLight() = captureChatWallpaper("chatWallpaperWithoutSeedLight", ChatWallpaperSeeds())

    @Test
    @Config(qualifiers = "w411dp-h1600dp-xxhdpi", fontScale = FONT_SCALE_200)
    fun fontScale200() = capture("fontScale200", ThemeMode.Light, ThemePalette.Teal)

    @Test
    @Config(qualifiers = EXPANDED)
    fun tealExpanded() = capture("tealExpanded", ThemeMode.Light, ThemePalette.Teal)

    @Test
    fun amoled() = captureAudit(ScreenshotVariant.Amoled, ThemePalette.Green)

    @Test
    fun highContrast() = captureAudit(ScreenshotVariant.HighContrast, ThemePalette.Orange)

    @Test
    fun rtl() = captureAudit(ScreenshotVariant.Rtl, ThemePalette.Purple)

    @Test
    @Config(qualifiers = MEDIUM)
    fun medium() = captureAudit(ScreenshotVariant.Medium, ThemePalette.Indigo)

    private fun capture(
        name: String,
        themeMode: ThemeMode,
        palette: ThemePalette,
        wallpaper: Boolean = true,
    ) = composeRule.captureScreen(javaClass, name, themeMode, palette = palette) {
        ColorThemeScreen(
            state = ColorThemeUiState.Content(settings(themeMode, palette)),
            onSelect = {},
            onBack = {},
            wallpaperSchemes = StandInWallpaper.takeIf { wallpaper },
        )
    }

    private fun captureChatWallpaper(
        name: String,
        seeds: ChatWallpaperSeeds,
    ) {
        val settings =
            AppearanceSettings(
                colorSource = ColorSource.ChatWallpaper,
                palette = ThemePalette.Teal,
                chatWallpaperSeeds = seeds,
            )
        // As the app does before its first frame, so the capture never waits for the chip's scheme.
        prepareChatWallpaperSchemes(settings)
        composeRule.captureScreen(javaClass, name, ThemeMode.Light, palette = ThemePalette.Teal) {
            ColorThemeScreen(
                state = ColorThemeUiState.Content(settings),
                onSelect = {},
                onBack = {},
                wallpaperSchemes = StandInWallpaper,
            )
        }
    }

    private fun captureAudit(
        variant: ScreenshotVariant,
        palette: ThemePalette,
    ) = composeRule.captureScreen(javaClass, variant.goldenName, variant, palette) {
        ColorThemeScreen(
            state = ColorThemeUiState.Content(settings(variant.themeMode, palette).copy(amoled = variant.amoled)),
            onSelect = {},
            onBack = {},
            wallpaperSchemes = StandInWallpaper,
        )
    }

    private fun settings(
        themeMode: ThemeMode,
        palette: ThemePalette,
    ) = AppearanceSettings(themeMode = themeMode, colorSource = ColorSource.Basic, palette = palette)

    private companion object {
        /** A warm photo's seed for both themes. */
        val WARM = ChatWallpaperSeeds(light = 0xFFB5651D.toInt(), dark = 0xFFB5651D.toInt())

        /** A wallpaper's colors, the same in every run: those of the Blue theme. */
        val StandInWallpaper =
            WallpaperSchemes(
                light = themeColorScheme(ThemePalette.Blue, dark = false, Contrast.Standard),
                dark = themeColorScheme(ThemePalette.Blue, dark = true, Contrast.Standard),
            )
    }
}
