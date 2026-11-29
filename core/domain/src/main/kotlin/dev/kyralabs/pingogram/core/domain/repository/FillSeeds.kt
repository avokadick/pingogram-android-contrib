package dev.kyralabs.pingogram.core.domain.repository

/**
 * The seed color of a fill wallpaper (`docs/adr/0041-chat-colors-from-the-wallpaper.md`), from its [colors] (24-bit
 * RGB, as `Wallpaper.Fill` has them): Material Color Utilities' pick, which `core:ui` ports, so the data layer, which
 * keeps the account wallpaper's seeds for the app's theme, needs no image analysis of its own.
 */
fun interface FillSeeds {
    fun seedOf(colors: List<Int>): Int
}
