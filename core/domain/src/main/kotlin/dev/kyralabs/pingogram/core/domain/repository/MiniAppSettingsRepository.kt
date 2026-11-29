package dev.kyralabs.pingogram.core.domain.repository

import dev.kyralabs.pingogram.core.common.result.Outcome
import kotlinx.coroutines.flow.Flow

/**
 * Whether bots' Mini Apps open (Settings → Chats → "Mini Apps", `REQUIREMENTS.md` FR-X30,
 * `docs/adr/0044-mini-apps.md`). Kept on this device, off by default: a Mini App is the bot's own website.
 */
interface MiniAppSettingsRepository {
    /** Whether it is on, then every change. Never fails: unreadable settings read as off. */
    val enabled: Flow<Boolean>

    /** Saves it; fails with `DomainError.Unknown` if it cannot be written (a full disk). */
    suspend fun setEnabled(enabled: Boolean): Outcome<Unit>
}
