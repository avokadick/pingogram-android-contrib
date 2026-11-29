package dev.kyralabs.pingogram.core.ui.theme

import android.content.ComponentName
import androidx.activity.ComponentActivity
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import dev.kyralabs.pingogram.core.domain.model.AppearanceSettings
import dev.kyralabs.pingogram.core.domain.model.ChatWallpaperSeeds
import dev.kyralabs.pingogram.core.domain.model.ColorSource
import dev.kyralabs.pingogram.core.domain.model.Contrast
import dev.kyralabs.pingogram.core.domain.model.ThemeMode
import dev.kyralabs.pingogram.core.domain.model.ThemePalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/**
 * The app's colors from the chat wallpaper (ADR 0045): which scheme the source gives, the basic colors without a seed,
 * the schemes made before the first frame and kept per seed, mode, contrast and AMOLED, and a seed that comes later.
 */
@RunWith(RobolectricTestRunner::class)
class ChatWallpaperThemeTest {
    // Declares the activity to Robolectric, as ui-test-manifest would.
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

    private lateinit var shown: ColorScheme

    private fun setContent(
        settings: AppearanceSettings,
        themeMode: ThemeMode = ThemeMode.Light,
    ) {
        composeRule.setContent {
            PingogramTheme(
                themeMode = themeMode,
                dynamicColor = settings.dynamicColor,
                palette = settings.palette,
                amoled = settings.amoled,
                chatWallpaperSeeds = settings.themeWallpaperSeeds,
            ) { shown = MaterialTheme.colorScheme }
        }
        composeRule.waitForIdle()
    }

    private fun chatWallpaper(
        seeds: ChatWallpaperSeeds,
        amoled: Boolean = false,
    ) = AppearanceSettings(
        colorSource = ColorSource.ChatWallpaper,
        palette = ThemePalette.Teal,
        amoled = amoled,
        chatWallpaperSeeds = seeds,
    )

    private fun scheme(
        seed: Int,
        dark: Boolean,
        amoledBlack: Boolean = false,
    ) = WallpaperSchemes.get(WallpaperSchemeKey(seed, dark, Contrast.Standard, amoledBlack))

    @Test
    fun `only chat wallpaper colors take the kept seeds`() {
        val seeds = ChatWallpaperSeeds(light = WARM, dark = COOL)

        assertEquals(seeds, chatWallpaper(seeds).themeWallpaperSeeds)
        assertNull(chatWallpaper(seeds).copy(colorSource = ColorSource.Basic).themeWallpaperSeeds)
        assertNull(chatWallpaper(seeds).copy(colorSource = ColorSource.PhoneWallpaper).themeWallpaperSeeds)
    }

    @Test
    fun `the colors come from the current mode's seed, AMOLED black in dark theme`() {
        val settings = chatWallpaper(ChatWallpaperSeeds(light = WARM, dark = COOL), amoled = true)
        prepareChatWallpaperSchemes(settings)

        setContent(settings, ThemeMode.Light)
        assertEquals(scheme(WARM, dark = false).primary, shown.primary)
    }

    @Test
    fun `dark theme takes the dark seed, true black with AMOLED on`() {
        val settings = chatWallpaper(ChatWallpaperSeeds(light = WARM, dark = COOL), amoled = true)
        prepareChatWallpaperSchemes(settings)

        setContent(settings, ThemeMode.Dark)
        assertEquals(scheme(COOL, dark = true, amoledBlack = true).primary, shown.primary)
        assertEquals(Color.Black, shown.background)
    }

    @Test
    fun `without a seed for the mode, the last basic color shows`() {
        setContent(chatWallpaper(ChatWallpaperSeeds(dark = COOL)), ThemeMode.Light)

        assertEquals(
            themeColorScheme(ThemePalette.Teal, dark = false, contrast = Contrast.Standard).primary,
            shown.primary,
        )
    }

    @Test
    fun `before the first frame, both modes' schemes are made for each contrast the system may ask`() {
        val seeds = ChatWallpaperSeeds(light = 0xFF336699.toInt(), dark = 0xFF996633.toInt())

        prepareChatWallpaperSchemes(chatWallpaper(seeds))

        // Robolectric runs Android 14+, where the system's contrast decides.
        for (contrast in Contrast.entries) {
            assertNotNull(WallpaperSchemes.cached(WallpaperSchemeKey(seeds.light!!, false, contrast, false)))
            assertNotNull(WallpaperSchemes.cached(WallpaperSchemeKey(seeds.dark!!, true, contrast, false)))
        }
        assertNull(WallpaperSchemes.cached(WallpaperSchemeKey(seeds.light!!, true, Contrast.Standard, false)))
    }

    @Test
    fun `a seed that comes later replaces the basic colors`() {
        var settings by mutableStateOf(chatWallpaper(ChatWallpaperSeeds()))
        composeRule.setContent {
            PingogramTheme(
                themeMode = ThemeMode.Light,
                dynamicColor = false,
                palette = settings.palette,
                chatWallpaperSeeds = settings.themeWallpaperSeeds,
            ) { shown = MaterialTheme.colorScheme }
        }
        composeRule.waitForIdle()
        val later = 0xFF2E7D32.toInt()

        composeRule.runOnUiThread {
            settings = chatWallpaper(ChatWallpaperSeeds(light = later))
            Snapshot.sendApplyNotifications()
        }
        val expected = scheme(later, dark = false).primary
        composeRule.waitUntil(timeoutMillis = 5_000) {
            composeRule.mainClock.advanceTimeByFrame()
            shown.primary == expected
        }
    }

    private companion object {
        val WARM = 0xFFB5651D.toInt()
        val COOL = 0xFF1D65B5.toInt()
    }
}
