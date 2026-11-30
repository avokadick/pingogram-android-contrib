package dev.kyralabs.pingogram.core.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * A 24-bit RGB color that is data rather than design, opaque: a wallpaper's fill, a Mini App page's own colors
 * (`docs/adr/0041-chat-colors-from-the-wallpaper.md`, `docs/adr/0044-mini-apps.md`). Feature code draws such colors
 * through this, never with a literal of its own.
 */
fun opaqueColor(rgb: Int): Color =
    Color(red = rgb shr RED_SHIFT and CHANNEL, green = rgb shr GREEN_SHIFT and CHANNEL, blue = rgb and CHANNEL)

private const val CHANNEL = 0xFF
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
