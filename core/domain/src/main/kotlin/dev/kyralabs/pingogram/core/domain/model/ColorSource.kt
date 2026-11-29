package dev.kyralabs.pingogram.core.domain.model

/**
 * Where the app's colors come from (`docs/adr/0045-theme-and-wallpaper-as-one-look.md`): a basic color theme
 * ([Basic], `AppearanceSettings.palette`), the phone's wallpaper ([PhoneWallpaper], Material You, Android 12+), or the
 * active account's chat wallpaper ([ChatWallpaper]), whose seed makes ADR 0041's scheme for the whole app.
 */
enum class ColorSource {
    Basic,
    PhoneWallpaper,
    ChatWallpaper,
}

/**
 * The seed colors (ARGB) of the active account's chat wallpaper for [light] and for [dark] theme, kept so the first
 * frame has them; null where that wallpaper has none (a pattern, no wallpaper, a photo whose seed is not known yet).
 */
data class ChatWallpaperSeeds(
    val light: Int? = null,
    val dark: Int? = null,
)
