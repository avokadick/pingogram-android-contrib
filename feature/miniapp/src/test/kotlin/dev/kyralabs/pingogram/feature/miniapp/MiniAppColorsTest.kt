package dev.kyralabs.pingogram.feature.miniapp

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import dev.kyralabs.pingogram.feature.miniapp.bridge.PageColor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** A page's colors drawn as given or as the theme's, and text that stands out on them in either theme. */
class MiniAppColorsTest {
    private val light = lightColorScheme()
    private val dark = darkColorScheme()

    @Test
    fun `a page's color is drawn opaque, a theme color it names is the theme's, none is the default`() {
        assertEquals(Color(PAGE_ARGB), light.pageColor(PageColor.Rgb(PAGE_RGB), light.surface))
        assertEquals(light.surface, light.pageColor(PageColor.ThemeBackground, light.primary))
        assertEquals(dark.surfaceContainerHigh, dark.pageColor(PageColor.ThemeSecondaryBackground, dark.primary))
        assertEquals(dark.surfaceContainer, dark.pageColor(null, dark.surfaceContainer))
    }

    @Test
    fun `text on a page's color is the theme's tone that stands out more`() {
        assertEquals(light.inverseOnSurface, light.readableOn(dark.surface))
        assertEquals(light.onSurface, light.readableOn(light.surface))
        assertEquals(dark.onSurface, dark.readableOn(dark.surface))
        assertEquals(dark.inverseOnSurface, dark.readableOn(light.surface))
    }

    private companion object {
        /** A page's `#1b5e20`, as the bridge passes it: RGB without alpha. */
        const val PAGE_RGB = 0x1B5E20

        /** The same, opaque. */
        const val PAGE_ARGB = 0xFF1B5E20
    }
}
