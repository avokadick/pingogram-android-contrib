package dev.kyralabs.pingogram.core.ui.theme

import android.app.UiModeManager
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.github.takahirom.roborazzi.captureRoboImage
import dev.kyralabs.pingogram.core.domain.model.AppearanceSettings
import dev.kyralabs.pingogram.core.domain.model.ChatWallpaperSeeds
import dev.kyralabs.pingogram.core.domain.model.ColorSource
import dev.kyralabs.pingogram.core.domain.model.ThemeMode
import dev.kyralabs.pingogram.core.domain.model.ThemePalette
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * Goldens of the theme tokens with the brand schemes, and the color roles of a few generated color themes. AMOLED and
 * high contrast only change colors, so only the color sheet is captured for them.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "w411dp-h891dp-xxhdpi")
class ThemeShowcaseScreenshotTest {
    @After
    fun resetSystemContrast() = setSystemContrast(0f)

    @Test
    fun colorRolesLight() = capture(ThemeMode.Light) { ColorRolesShowcase() }

    @Test
    fun colorRolesDark() = capture(ThemeMode.Dark) { ColorRolesShowcase() }

    @Test
    fun colorRolesAmoled() = capture(ThemeMode.Dark, amoled = true) { ColorRolesShowcase() }

    // Robolectric runs Android 14+, where the theme follows the system contrast setting.
    @Test
    fun colorRolesHighContrast() {
        setSystemContrast(1f)
        capture(ThemeMode.Light) { ColorRolesShowcase() }
    }

    // A few of the generated color themes (docs/adr/0016-color-themes.md).
    @Test
    fun colorRolesTealLight() = capture(ThemeMode.Light, palette = ThemePalette.Teal) { ColorRolesShowcase() }

    @Test
    fun colorRolesPinkDark() = capture(ThemeMode.Dark, palette = ThemePalette.Pink) { ColorRolesShowcase() }

    @Test
    fun colorRolesMonochromeLight() =
        capture(ThemeMode.Light, palette = ThemePalette.Monochrome) { ColorRolesShowcase() }

    // The app in its chat wallpaper's colors (docs/adr/0045-theme-and-wallpaper-as-one-look.md): a warm photo's seed.
    @Test
    fun colorRolesChatWallpaperLight() = capture(ThemeMode.Light, seeds = WARM) { ColorRolesShowcase() }

    @Test
    fun colorRolesChatWallpaperDark() = capture(ThemeMode.Dark, seeds = WARM) { ColorRolesShowcase() }

    @Test
    fun colorRolesChatWallpaperAmoled() = capture(ThemeMode.Dark, amoled = true, seeds = WARM) { ColorRolesShowcase() }

    @Test
    fun colorRolesChatWallpaperHighContrast() {
        setSystemContrast(1f)
        capture(ThemeMode.Light, seeds = WARM) { ColorRolesShowcase() }
    }

    @Test
    fun typeScaleLight() = capture(ThemeMode.Light) { TypeScaleShowcase() }

    @Test
    fun typeScaleDark() = capture(ThemeMode.Dark) { TypeScaleShowcase() }

    @Test
    fun shapesLight() = capture(ThemeMode.Light) { ShapesShowcase() }

    @Test
    fun shapesDark() = capture(ThemeMode.Dark) { ShapesShowcase() }

    private fun setSystemContrast(level: Float) {
        val uiModeManager = RuntimeEnvironment.getApplication().getSystemService(UiModeManager::class.java)
        shadowOf(uiModeManager).setContrast(level)
    }

    private fun capture(
        themeMode: ThemeMode,
        amoled: Boolean = false,
        palette: ThemePalette = ThemePalette.Pingogram,
        seeds: ChatWallpaperSeeds? = null,
        content: @Composable () -> Unit,
    ) {
        // As the app does before its first frame, so the capture never waits for the chat wallpaper's scheme.
        seeds?.let {
            prepareChatWallpaperSchemes(
                AppearanceSettings(colorSource = ColorSource.ChatWallpaper, amoled = amoled, chatWallpaperSeeds = it),
            )
        }
        captureRoboImage {
            PingogramTheme(
                themeMode = themeMode,
                dynamicColor = false,
                palette = palette,
                amoled = amoled,
                chatWallpaperSeeds = seeds,
            ) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, content = content)
            }
        }
    }

    private companion object {
        /** A warm photo's seed for both themes. */
        val WARM = ChatWallpaperSeeds(light = 0xFFB5651D.toInt(), dark = 0xFFB5651D.toInt())
    }
}
