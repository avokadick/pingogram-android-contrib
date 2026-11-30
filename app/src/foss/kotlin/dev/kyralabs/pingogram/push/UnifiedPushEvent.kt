package dev.kyralabs.pingogram.push

import dev.kyralabs.pingogram.core.domain.model.UnifiedPushRegistration

/** What a distributor's broadcast means for an account slot ([UnifiedPushClient.handle]). */
sealed interface UnifiedPushEvent {
    val slot: Int

    /** The distributor gave the account its [registration]'s endpoint: Telegram should get it with the key. */
    data class Endpoint(
        override val slot: Int,
        val registration: UnifiedPushRegistration,
    ) : UnifiedPushEvent

    /** A push arrived for the account: its encrypted [body], as Telegram sent it (ADR 0043). */
    class Push(
        override val slot: Int,
        val body: ByteArray,
    ) : UnifiedPushEvent

    /**
     * The account's registration is gone and no other took its place: the distributor ended it, or refused it for
     * [reason] (the protocol's `NETWORK`, `ACTION_REQUIRED`, `VAPID_REQUIRED`…; null when it ended or gave none).
     */
    data class Lost(
        override val slot: Int,
        val reason: String?,
    ) : UnifiedPushEvent
}
