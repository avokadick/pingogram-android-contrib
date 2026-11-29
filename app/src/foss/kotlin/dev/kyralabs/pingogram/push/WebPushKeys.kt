package dev.kyralabs.pingogram.push

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Each account slot's Web Push key (`docs/adr/0043-unifiedpush-for-foss.md`): a P-256 pair from Android's
 * `KeyPairGenerator` in the Android Keystore, whose public half Telegram gets as `p256dh`. The private half never
 * leaves the Keystore and is not used: Pingogram decrypts no push, each only wakes it.
 */
@Singleton
class WebPushKeys
    @Inject
    internal constructor() {
        private val keyStore: KeyStore by lazy { KeyStore.getInstance(KEYSTORE).apply { load(null) } }

        /** [slot]'s public key, uncompressed and base64url without padding, made on first use. */
        @Synchronized
        fun publicKey(slot: Int): String {
            val alias = aliasOf(slot)
            val key = keyStore.getCertificate(alias)?.publicKey ?: generate(alias)
            return base64Url(uncompressed(key as ECPublicKey))
        }

        /** Deletes [slot]'s key, when its registration ends; the next one gets a new key. */
        @Synchronized
        fun delete(slot: Int) {
            keyStore.deleteEntry(aliasOf(slot))
        }

        private fun generate(alias: String) =
            KeyPairGenerator
                .getInstance(KeyProperties.KEY_ALGORITHM_EC, KEYSTORE)
                .apply {
                    initialize(
                        KeyGenParameterSpec
                            .Builder(alias, KeyProperties.PURPOSE_SIGN)
                            .setAlgorithmParameterSpec(ECGenParameterSpec(CURVE))
                            .setDigests(KeyProperties.DIGEST_SHA256)
                            .build(),
                    )
                }.generateKeyPair()
                .public

        internal companion object {
            private const val KEYSTORE = "AndroidKeyStore"
            private const val CURVE = "secp256r1"
            private const val COORDINATE_BYTES = 32
            private const val UNCOMPRESSED: Byte = 0x04

            private fun aliasOf(slot: Int) = "unified_push_web_push_$slot"

            /** The SEC 1 uncompressed point: 0x04, then x and y, 32 bytes each (65 bytes). */
            fun uncompressed(key: ECPublicKey): ByteArray =
                byteArrayOf(UNCOMPRESSED) + coordinate(key.w.affineX) + coordinate(key.w.affineY)

            fun base64Url(bytes: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

            /** The coordinate as exactly 32 unsigned bytes: `toByteArray` adds a sign byte or drops leading zeros. */
            fun coordinate(value: BigInteger): ByteArray =
                value.toByteArray().takeLast(COORDINATE_BYTES).toByteArray().let {
                    ByteArray(COORDINATE_BYTES - it.size) + it
                }
        }
    }
