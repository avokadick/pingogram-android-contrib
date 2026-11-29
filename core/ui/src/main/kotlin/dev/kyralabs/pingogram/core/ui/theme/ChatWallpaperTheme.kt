package dev.kyralabs.pingogram.core.ui.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import dev.kyralabs.pingogram.core.domain.model.AppearanceSettings
import dev.kyralabs.pingogram.core.domain.model.ChatWallpaperSeeds
import dev.kyralabs.pingogram.core.domain.model.ColorSource
import dev.kyralabs.pingogram.core.domain.model.Contrast
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// The app's colors from the active account's chat wallpaper (docs/adr/0045-theme-and-wallpaper-as-one-look.md): ADR
// 0041's scheme of its seed, which a conversation with that wallpaper makes too, from the same cache.

/** The seeds the theme takes its colors from: the kept ones while the colors come from the chat wallpaper. */
val AppearanceSettings.themeWallpaperSeeds: ChatWallpaperSeeds?
    get() = chatWallpaperSeeds.takeIf { colorSource == ColorSource.ChatWallpaper }

/**
 * The scheme of [seeds]' seed for [dark] theme at [contrast], AMOLED black on top where [amoled], as
 * [WallpaperColorsTheme] makes a chat's: from [WallpaperSchemes] at once where it is made already (as
 * [prepareChatWallpaperSchemes] does before the first frame), else made on [dispatcher], the one before showing
 * meanwhile, so a new seed or account fades over it. Null without seeds or without a seed for that theme: the basic
 * colors then.
 */
@Composable
internal fun rememberChatWallpaperScheme(
    seeds: ChatWallpaperSeeds?,
    dark: Boolean,
    contrast: Contrast,
    amoled: Boolean,
    dispatcher: CoroutineDispatcher = Dispatchers.Default,
): ColorScheme? {
    val key = seeds?.keyFor(dark, contrast, amoled)
    val scheme by produceState(WallpaperSchemes.cached(key), key) {
        value = key?.let { WallpaperSchemes.cached(it) ?: withContext(dispatcher) { WallpaperSchemes.get(it) } }
    }
    return scheme
}

/**
 * Makes the schemes the first frame may need while the colors come from the chat wallpaper, so it has them at once:
 * light and dark theme, at the app's contrast, or at every level from Android 14, where the system's decides. A few
 * milliseconds each: call it off the main thread, while the splash screen holds.
 */
fun prepareChatWallpaperSchemes(settings: AppearanceSettings) {
    val seeds = settings.themeWallpaperSeeds ?: return
    val contrasts =
        if (Build.VERSION.SDK_INT >=
            Build.VERSION_CODES.UPSIDE_DOWN_CAKE
        ) {
            Contrast.entries
        } else {
            listOf(settings.contrast)
        }
    for (dark in listOf(false, true)) {
        for (contrast in contrasts) seeds.keyFor(dark, contrast, settings.amoled)?.let(WallpaperSchemes::get)
    }
}

private fun ChatWallpaperSeeds.keyFor(
    dark: Boolean,
    contrast: Contrast,
    amoled: Boolean,
): WallpaperSchemeKey? =
    (if (dark) this.dark else light)?.let {
        WallpaperSchemeKey(it, dark, contrast, dark && amoled)
    }
