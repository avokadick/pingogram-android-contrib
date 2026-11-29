package dev.kyralabs.pingogram.core.domain.model

/**
 * The Appearance settings (`REQUIREMENTS.md` FR-S2) that `PingogramTheme` follows (`docs/DESIGN_SYSTEM.md` §1, §2.1).
 * The defaults are what the app looks like before the user changes anything.
 *
 * @property themeMode light, dark, or the system's choice.
 * @property colorSource where the colors come from: [palette], the phone's wallpaper (Material You, Android 12+) or
 *   the active account's chat wallpaper ([chatWallpaperSeeds]).
 * @property palette the color theme used without a wallpaper's colors: for [ColorSource.Basic], before Android 12, for
 *   a medium or high [contrast] where the phone wallpaper's colors have no contrast levels, and where the chat
 *   wallpaper has no seed.
 * @property chatWallpaperSeeds the seeds of the active account's chat wallpaper, kept for [ColorSource.ChatWallpaper].
 * @property contrast the contrast level where the system has no contrast setting (before Android 14).
 * @property amoled true-black surfaces in dark theme.
 * @property chat how conversations look: message text size, bubble corners, wallpaper.
 */
data class AppearanceSettings(
    val themeMode: ThemeMode = ThemeMode.System,
    val colorSource: ColorSource = ColorSource.PhoneWallpaper,
    val palette: ThemePalette = ThemePalette.Pingogram,
    val contrast: Contrast = Contrast.Standard,
    val amoled: Boolean = false,
    val chat: ChatAppearance = ChatAppearance(),
    val chatWallpaperSeeds: ChatWallpaperSeeds = ChatWallpaperSeeds(),
) {
    /** Whether the colors are Material You's, from the phone's wallpaper. */
    val dynamicColor: Boolean get() = colorSource == ColorSource.PhoneWallpaper
}
