package dev.kyralabs.pingogram.push

import java.math.BigInteger
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Web Push encryption as RFC 8291 defines it, in RFC 8188's `aes128gcm` content coding, in one record: a header (salt,
 * record size, the sender's public key), then AES-128-GCM ciphertext whose key and nonce come from ECDH between the
 * sender's and the receiver's P-256 keys and the receiver's auth secret, through HKDF-SHA-256. Plain JCA, no library.
 * The test push encrypts with it to the account's own key, and decrypts what comes back.
 */
internal object WebPushCrypto {
    /** [plaintext] encrypted for the receiver's uncompressed public key [receiverKey] and its [authSecret]. */
    fun encrypt(
        plaintext: ByteArray,
        receiverKey: ByteArray,
        authSecret: ByteArray,
    ): ByteArray {
        val sender =
            KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec(CURVE)) }.generateKeyPair()
        val salt = ByteArray(SALT_BYTES).also(SecureRandom()::nextBytes)
        return encrypt(plaintext, receiverKey, authSecret, sender, salt)
    }

    /** [encrypt] with the [sender]'s key pair and the [salt] given, as RFC 8291's example has them. */
    fun encrypt(
        plaintext: ByteArray,
        receiverKey: ByteArray,
        authSecret: ByteArray,
        sender: KeyPair,
        salt: ByteArray,
    ): ByteArray {
        val senderKey = WebPushKeys.uncompressed(sender.public as ECPublicKey)
        val secrets =
            derive(
                shared = agree(sender.private, publicKeyOf(receiverKey, sender.private as ECPrivateKey)),
                salt = salt,
                authSecret = authSecret,
                keyInfo = receiverKey + senderKey,
            )
        val record = plaintext + LAST_RECORD
        val header =
            ByteBuffer
                .allocate(HEADER_BYTES)
                .put(salt)
                .putInt(RECORD_SIZE)
                .put(POINT_BYTES.toByte())
                .put(senderKey)
                .array()
        return header + cipher(Cipher.ENCRYPT_MODE, secrets).doFinal(record)
    }

    /** The plaintext of [body] for the receiver's key pair and [authSecret]; null when it isn't one for them. */
    fun decrypt(
        body: ByteArray,
        privateKey: PrivateKey,
        publicKey: ByteArray,
        authSecret: ByteArray,
    ): ByteArray? {
        val record = Record.of(body) ?: return null
        return try {
            val secrets =
                derive(
                    shared = agree(privateKey, publicKeyOf(record.senderKey, privateKey as ECPrivateKey)),
                    salt = record.salt,
                    authSecret = authSecret,
                    keyInfo = publicKey + record.senderKey,
                )
            unpad(cipher(Cipher.DECRYPT_MODE, secrets).doFinal(record.ciphertext))
        } catch (_: GeneralSecurityException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    /** The content key and nonce: RFC 8291 §3.4, then RFC 8188 §2.2 and §2.3 (one record, so no sequence number). */
    private fun derive(
        shared: ByteArray,
        salt: ByteArray,
        authSecret: ByteArray,
        keyInfo: ByteArray,
    ): Secrets {
        val ikm = hmac(hmac(authSecret, shared), "WebPush: info".toByteArray() + 0 + keyInfo + 1)
        val prk = hmac(salt, ikm)
        return Secrets(
            key = hmac(prk, "Content-Encoding: aes128gcm".toByteArray() + 0 + 1).copyOf(KEY_BYTES),
            nonce = hmac(prk, "Content-Encoding: nonce".toByteArray() + 0 + 1).copyOf(NONCE_BYTES),
        )
    }

    /** An `aes128gcm` body in one record, keyed by the sender's P-256 key; [of] is null for anything else. */
    private class Record(
        val salt: ByteArray,
        val senderKey: ByteArray,
        val ciphertext: ByteArray,
    ) {
        companion object {
            fun of(body: ByteArray): Record? {
                if (body.size <= HEADER_BYTES) return null
                val recordSize = ByteBuffer.wrap(body, SALT_BYTES, RECORD_SIZE_BYTES).int.toLong() and UNSIGNED_INT
                val record =
                    Record(
                        salt = body.copyOfRange(0, SALT_BYTES),
                        senderKey = body.copyOfRange(KEY_ID_START, HEADER_BYTES),
                        ciphertext = body.copyOfRange(HEADER_BYTES, body.size),
                    )
                val isOneRecord =
                    body[SALT_BYTES + RECORD_SIZE_BYTES].toInt() == POINT_BYTES &&
                        record.senderKey[0] == UNCOMPRESSED &&
                        record.ciphertext.size <= recordSize
                return record.takeIf { isOneRecord }
            }
        }
    }

    private class Secrets(
        val key: ByteArray,
        val nonce: ByteArray,
    )

    private fun cipher(
        mode: Int,
        secrets: Secrets,
    ): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply {
            init(mode, SecretKeySpec(secrets.key, "AES"), GCMParameterSpec(TAG_BITS, secrets.nonce))
        }

    private fun agree(
        privateKey: PrivateKey,
        publicKey: PublicKey,
    ): ByteArray =
        KeyAgreement
            .getInstance("ECDH")
            .apply {
                init(privateKey)
                doPhase(publicKey, true)
            }.generateSecret()

    /** The record without its padding: the last non-zero byte is the delimiter, 2 for the last record (RFC 8188 §2). */
    private fun unpad(record: ByteArray): ByteArray? {
        val delimiter = record.indexOfLast { it != 0.toByte() }
        return if (delimiter < 0 || record[delimiter] != LAST_RECORD) null else record.copyOf(delimiter)
    }

    /** The P-256 public key at the uncompressed [point], on [curveOf]'s curve. */
    private fun publicKeyOf(
        point: ByteArray,
        curveOf: ECPrivateKey,
    ): PublicKey {
        require(point.size == POINT_BYTES && point[0] == UNCOMPRESSED) { "Not an uncompressed P-256 point" }
        val x = BigInteger(1, point.copyOfRange(1, 1 + COORDINATE_BYTES))
        val y = BigInteger(1, point.copyOfRange(1 + COORDINATE_BYTES, POINT_BYTES))
        return KeyFactory.getInstance("EC").generatePublic(ECPublicKeySpec(ECPoint(x, y), curveOf.params))
    }

    private fun hmac(
        key: ByteArray,
        data: ByteArray,
    ): ByteArray = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }.doFinal(data)

    private operator fun ByteArray.plus(byte: Int): ByteArray = this + byte.toByte()

    private const val CURVE = "secp256r1"
    private const val SALT_BYTES = 16
    private const val RECORD_SIZE_BYTES = 4
    private const val RECORD_SIZE = 4096
    private const val KEY_ID_START = SALT_BYTES + RECORD_SIZE_BYTES + 1
    private const val POINT_BYTES = 65
    private const val COORDINATE_BYTES = 32
    private const val HEADER_BYTES = KEY_ID_START + POINT_BYTES
    private const val KEY_BYTES = 16
    private const val NONCE_BYTES = 12
    private const val TAG_BITS = 128
    private const val UNCOMPRESSED: Byte = 0x04
    private const val LAST_RECORD: Byte = 0x02
    private const val UNSIGNED_INT = 0xFFFFFFFFL
}
