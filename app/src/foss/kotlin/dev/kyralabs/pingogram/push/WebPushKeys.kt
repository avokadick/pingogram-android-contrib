package dev.kyralabs.pingogram.push

import dev.kyralabs.pingogram.core.domain.model.UnifiedPushRegistration
import java.math.BigInteger
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64
import java.util.UUID
import javax.inject.Inject

/**
 * An account's Web Push key (`docs/adr/0043-unifiedpush-for-foss.md`): a P-256 pair from Android's `KeyPairGenerator`,
 * whose public half Telegram gets as `p256dh` and whose private half can decrypt a push. The private half is stored
 * encrypted by [cipher], an AES key in the Android Keystore: Keystore P-256 keys agree on secrets only from Android 12.
 */
class WebPushKeys
    @Inject
    internal constructor(
        private val cipher: PrivateKeyCipher,
    ) {
        private val random = SecureRandom()

        /** A new pair: the public key uncompressed, the private key wrapped, both base64url without padding. */
        fun generate(): KeyPair {
            val pair =
                KeyPairGenerator
                    .getInstance(
                        ALGORITHM,
                    ).apply { initialize(ECGenParameterSpec(CURVE)) }
                    .generateKeyPair()
            return KeyPair(
                publicKey = base64Url(uncompressed(pair.public as ECPublicKey)),
                privateKey = base64Url(cipher.wrap(pair.private.encoded)),
            )
        }

        /** A new registration with [distributor]: a random connection token, a new key pair and auth secret. */
        fun newRegistration(distributor: String): UnifiedPushRegistration {
            val pair = generate()
            return UnifiedPushRegistration(
                distributor = distributor,
                token = UUID.randomUUID().toString(),
                publicKey = pair.publicKey,
                privateKey = pair.privateKey,
                authSecret = base64Url(ByteArray(AUTH_SECRET_BYTES).also(random::nextBytes)),
            )
        }

        /**
         * The private key [wrapped] by [generate], ready for ECDH; null when it cannot be read back: the Keystore key
         * that wraps it is gone (a restore onto another phone, a reset Keystore), or what was stored is not one.
         */
        fun privateKey(wrapped: String): PrivateKey? =
            try {
                KeyFactory
                    .getInstance(ALGORITHM)
                    .generatePrivate(PKCS8EncodedKeySpec(cipher.unwrap(decodeBase64Url(wrapped))))
            } catch (_: GeneralSecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }

        /** A key pair as a registration keeps it. */
        data class KeyPair(
            val publicKey: String,
            val privateKey: String,
        )

        internal companion object {
            private const val ALGORITHM = "EC"
            private const val AUTH_SECRET_BYTES = 16
            private const val CURVE = "secp256r1"
            private const val COORDINATE_BYTES = 32
            private const val UNCOMPRESSED: Byte = 0x04

            /** The SEC 1 uncompressed point: 0x04, then x and y, 32 bytes each (65 bytes). */
            fun uncompressed(key: ECPublicKey): ByteArray =
                byteArrayOf(UNCOMPRESSED) + coordinate(key.w.affineX) + coordinate(key.w.affineY)

            /** The coordinate as exactly 32 unsigned bytes: `toByteArray` adds a sign byte or drops leading zeros. */
            fun coordinate(value: BigInteger): ByteArray =
                value.toByteArray().takeLast(COORDINATE_BYTES).toByteArray().let {
                    ByteArray(COORDINATE_BYTES - it.size) + it
                }

            fun base64Url(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

            fun decodeBase64Url(text: String): ByteArray = Base64.getUrlDecoder().decode(text)
        }
    }
