package dev.kyralabs.pingogram.core.domain.model

import java.time.Instant

/**
 * What one test push through UnifiedPush showed (`docs/adr/0043-unifiedpush-for-foss.md`), on the network the phone
 * is on now: another network can answer otherwise.
 */
sealed interface PushTestResult {
    /** The push came back through the distributor and decrypted with the account's key, in time. */
    data object Works : PushTestResult

    /** The push server's daily limit is used up (ntfy's 429 with code 42908); it resets at [resetsAt], if it said. */
    data class DailyLimit(
        val resetsAt: Instant?,
    ) : PushTestResult

    /** The push server no longer knows the address (404 or 410), or there is none: push must be set up again. */
    data object RegistrationGone : PushTestResult

    /** Any other answer, no answer, or the push did not come back in time: the distributor isn't delivering. */
    data object NotDelivering : PushTestResult
}
