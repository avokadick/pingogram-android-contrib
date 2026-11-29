package dev.kyralabs.pingogram.core.domain.repository

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.ChatWallpaperSeeds

/**
 * Keeps the seeds of the active account's chat wallpaper with the appearance settings
 * (`docs/adr/0045-theme-and-wallpaper-as-one-look.md`), which read them as `AppearanceSettings.chatWallpaperSeeds`, so
 * the first frame has the chat wallpaper's colors. Not a choice of the user's: what keeps them in step with the
 * account's wallpaper writes them.
 */
interface ChatWallpaperSeedsRepository {
    /** Keeps [seeds], a null one removed; fails with `DomainError.Unknown` if they cannot be written (a full disk). */
    suspend fun setSeeds(seeds: ChatWallpaperSeeds): Outcome<Unit>
}
