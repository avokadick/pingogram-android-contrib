package dev.kyralabs.pingogram.feature.miniapp

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import dev.kyralabs.pingogram.core.ui.theme.opaqueColor
import dev.kyralabs.pingogram.feature.miniapp.bridge.PageColor

/**
 * The color a page set ([page]) for one of the screen's areas, or [default] where it set none. The page's colors are
 * its data, as a wallpaper's are (`docs/adr/0041-chat-colors-from-the-wallpaper.md`): drawn as given, the theme's
 * where it names one of them, as `themeParameters` gave them ([miniAppTheme]).
 */
internal fun ColorScheme.pageColor(
    page: PageColor?,
    default: Color,
): Color =
    when (page) {
        null -> default
        is PageColor.Rgb -> opaqueColor(page.rgb)
        PageColor.ThemeBackground -> surface
        PageColor.ThemeSecondaryBackground -> surfaceContainerHigh
    }

/** Text and icons on [background], a page's color: whichever of the theme's two text tones stands out more on it. */
internal fun ColorScheme.readableOn(background: Color): Color {
    val light = if (onSurface.luminance() > inverseOnSurface.luminance()) onSurface else inverseOnSurface
    val dark = if (light == onSurface) inverseOnSurface else onSurface
    return if (contrast(light, background) >= contrast(dark, background)) light else dark
}

/** WCAG's contrast ratio between [a] and [b]. */
private fun contrast(
    a: Color,
    b: Color,
): Float {
    val (lighter, darker) = listOf(a.luminance(), b.luminance()).sortedDescending()
    return (lighter + LUMINANCE_OFFSET) / (darker + LUMINANCE_OFFSET)
}

private const val LUMINANCE_OFFSET = 0.05f
