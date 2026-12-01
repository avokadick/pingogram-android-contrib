package dev.kyralabs.pingogram.core.domain.repository

import dev.kyralabs.pingogram.core.domain.model.PushTestResult

/**
 * Sends one test push to the active account's UnifiedPush address (`foss`, `docs/adr/0043-unifiedpush-for-foss.md`):
 * encrypted with the account's own key, as Telegram encrypts its pushes, and waited for until it comes back. Only
 * when the user asks, never on a timer: it is the one call Pingogram makes to a server that isn't Telegram's.
 */
interface UnifiedPushTester {
    suspend fun sendTest(): PushTestResult

    /**
     * Sets push up again for the account [sendTest] tests, after `RegistrationGone`: its registration ends at the push
     * app and at Telegram, and a new one is made. Only when the user asks for it, never by itself (ADR 0043, point 4).
     */
    suspend fun setUpAgain()
}
