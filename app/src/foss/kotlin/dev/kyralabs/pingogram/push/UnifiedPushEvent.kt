package dev.kyralabs.pingogram.push

/** What the distributor's broadcasts mean for an account slot ([UnifiedPushClient.events]). */
sealed interface UnifiedPushEvent {
    val slot: Int

    /** A push arrived for the account: it should connect and fetch what is new (ADR 0043). */
    data class Push(
        override val slot: Int,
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
