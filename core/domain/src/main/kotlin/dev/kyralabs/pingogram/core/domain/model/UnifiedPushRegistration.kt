package dev.kyralabs.pingogram.core.domain.model

/**
 * An account's registration with a UnifiedPush distributor (`docs/adr/0043-unifiedpush-for-foss.md`): the
 * [distributor] app it was made with, the random connection [token] Pingogram sent it, the account's Web Push key
 * ([publicKey], uncompressed P-256, base64url; [privateKey], its PKCS #8 encrypted by an AES key in the Android
 * Keystore, base64url: Keystore P-256 keys agree on secrets only from Android 12) and
 * [authSecret] (16 random bytes, base64url), which Telegram encrypts each push with, and the [endpoint] the
 * distributor answered, where Telegram sends them; null until it has. A new token comes with new keys.
 */
data class UnifiedPushRegistration(
    val distributor: String,
    val token: String,
    val publicKey: String,
    val privateKey: String,
    val authSecret: String,
    val endpoint: String? = null,
)
