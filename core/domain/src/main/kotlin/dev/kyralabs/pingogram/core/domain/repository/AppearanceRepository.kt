package dev.kyralabs.pingogram.core.domain.repository

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.AppearanceSettings
import dev.kyralabs.pingogram.core.domain.model.BubbleCorners
import dev.kyralabs.pingogram.core.domain.model.ChatWallpaper
import dev.kyralabs.pingogram.core.domain.model.ColorSource
import dev.kyralabs.pingogram.core.domain.model.Contrast
import dev.kyralabs.pingogram.core.domain.model.GroupBubbles
import dev.kyralabs.pingogram.core.domain.model.ThemeMode
import dev.kyralabs.pingogram.core.domain.model.ThemePalette
import kotlinx.coroutines.flow.Flow

/**
 * The Appearance settings (`REQUIREMENTS.md` FR-S2), kept on this device: the app's theme follows [appearance], and
 * the Appearance page changes it. Settings stay when the user logs out; they belong to the device, not the account.
 */
interface AppearanceRepository {
    /**
     * The settings, then every change. Never fails: settings that cannot be read count as the defaults
     * ([AppearanceSettings]'s), so the app always gets a theme.
     */
    val appearance: Flow<AppearanceSettings>

    /** Saves [themeMode]; fails with `DomainError.Unknown` if it cannot be written (a full disk). */
    suspend fun setThemeMode(themeMode: ThemeMode): Outcome<Unit>

    /** Saves where the colors come from ([ColorSource]); fails as [setThemeMode] does. */
    suspend fun setColorSource(source: ColorSource): Outcome<Unit>

    /**
     * Saves [palette] as the color theme and makes it the color source ([ColorSource.Basic]), in one write, so the
     * theme never shows the one without the other; fails as [setThemeMode] does.
     */
    suspend fun setPalette(palette: ThemePalette): Outcome<Unit>

    /** Saves [contrast]; fails as [setThemeMode] does. */
    suspend fun setContrast(contrast: Contrast): Outcome<Unit>

    /** Saves whether AMOLED black is on; fails as [setThemeMode] does. */
    suspend fun setAmoled(enabled: Boolean): Outcome<Unit>

    /** Saves message text's [scale] (`ChatAppearance.textScaleOf` puts it on a step); fails as [setThemeMode] does. */
    suspend fun setChatTextScale(scale: Float): Outcome<Unit>

    /** Saves the bubbles' [corners]; fails as [setThemeMode] does. */
    suspend fun setBubbleCorners(corners: BubbleCorners): Outcome<Unit>

    /** Saves the conversation's [wallpaper]; fails as [setThemeMode] does. */
    suspend fun setChatWallpaper(wallpaper: ChatWallpaper): Outcome<Unit>

    /**
     * Saves how much the account's wallpaper dims in dark theme, [percent] kept within 0–100; fails as [setThemeMode]
     * does.
     */
    suspend fun setWallpaperDimming(percent: Int): Outcome<Unit>

    /** Saves how the experimental look colors groups' bubbles ([bubbles]); fails as [setThemeMode] does. */
    suspend fun setGroupBubbles(bubbles: GroupBubbles): Outcome<Unit>
}
