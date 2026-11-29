package dev.kyralabs.pingogram.core.domain.model

/**
 * An account's registration with the UnifiedPush distributor (`docs/adr/0043-unifiedpush-for-foss.md`): the random
 * connection [token] Pingogram sent it, the Web Push [authSecret] (16 random bytes, base64url) Telegram gets with the
 * account's public key, and the [endpoint] the distributor answered, where Telegram sends the account's pushes; null
 * until the distributor has answered. A new token comes with a new secret.
 */
data class UnifiedPushRegistration(
    val token: String,
    val authSecret: String,
    val endpoint: String? = null,
)
