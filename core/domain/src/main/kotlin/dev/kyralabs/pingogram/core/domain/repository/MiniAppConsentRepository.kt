package dev.kyralabs.pingogram.core.domain.repository

import dev.kyralabs.pingogram.core.common.result.Outcome

/**
 * The bots whose Mini Apps the user agreed to open (`docs/adr/0044-mini-apps.md` point 3): the first open of each bot's
 * Mini App asks first, once per bot and account. With them, what the user answered when a bot's Mini App asked for the
 * location (point 6). Kept on this phone for the account, never in backups; logging out forgets them, and what cannot
 * be read counts as none agreed to and nothing answered, so the user is only asked again.
 */
interface MiniAppConsentRepository {
    /** Whether bot [botUserId]'s Mini Apps open without asking. */
    suspend fun isConfirmed(botUserId: Long): Boolean

    /** Remembers that the user agreed to open bot [botUserId]'s Mini Apps; fails with `DomainError.Unknown` unsaved. */
    suspend fun confirm(botUserId: Long): Outcome<Unit>

    /**
     * What the user answered when bot [botUserId]'s Mini App asked for the location: true for "Allow", false for "Don't
     * allow", null where the user was never asked.
     */
    suspend fun locationAccess(botUserId: Long): Boolean?

    /** Remembers the user's answer about bot [botUserId]'s location; fails with `DomainError.Unknown` unsaved. */
    suspend fun setLocationAccess(
        botUserId: Long,
        allowed: Boolean,
    ): Outcome<Unit>
}
