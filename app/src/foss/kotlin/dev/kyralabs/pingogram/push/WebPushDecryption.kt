package dev.kyralabs.pingogram.push

import java.math.BigInteger
import java.nio.ByteBuffer
import java.security.GeneralSecurityException
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.interfaces.ECPrivateKey
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Decrypts a Web Push message as RFC 8291 encrypts it, in RFC 8188's `aes128gcm` content coding: a header (salt, record
 * size, the sender's public key), then one record of AES-128-GCM ciphertext, whose key and nonce come from ECDH with
 * the account's key and its auth secret through HKDF-SHA-256. Plain JCA, no library.
 */
internal object WebPushDecryption {
    /** The outcome: the plaintext, or why the body is not a message for this key. */
    sealed interface Result {
        class Decrypted(
            val plaintext: ByteArray,
        ) : Result

        data class Failed(
            val reason: String,
        ) : Result
    }

    fun decrypt(
        body: ByteArray,
        privateKey: PrivateKey,
        publicKey: ByteArray,
        authSecret: ByteArray,
    ): Result {
        if (body.size <= HEADER_BYTES) return Result.Failed("${body.size} bytes, shorter than an aes128gcm header")
        val salt = body.copyOfRange(0, SALT_BYTES)
        val recordSize = ByteBuffer.wrap(body, SALT_BYTES, RECORD_SIZE_BYTES).int.toLong() and UNSIGNED_INT
        val keyIdLength = body[SALT_BYTES + RECORD_SIZE_BYTES].toInt() and UNSIGNED_BYTE
        val senderKey = body.copyOfRange(KEY_ID_START, HEADER_BYTES)
        val ciphertext = body.copyOfRange(HEADER_BYTES, body.size)
        return when {
            keyIdLength != POINT_BYTES -> {
                Result.Failed(
                    "not aes128gcm: a key id of $keyIdLength bytes, not a P-256 key",
                )
            }

            senderKey[0] != UNCOMPRESSED -> {
                Result.Failed("not aes128gcm: the key id is not an uncompressed point")
            }

            ciphertext.size > recordSize -> {
                Result.Failed("more than one record (record size $recordSize)")
            }

            else -> {
                decryptRecord(ciphertext, salt, senderKey, Recipient(privateKey, publicKey, authSecret))
            }
        }
    }

    private fun decryptRecord(
        ciphertext: ByteArray,
        salt: ByteArray,
        senderKey: ByteArray,
        recipient: Recipient,
    ): Result =
        try {
            val shared =
                KeyAgreement
                    .getInstance("ECDH")
                    .apply {
                        init(recipient.privateKey)
                        doPhase(publicKeyOf(senderKey, recipient.privateKey as ECPrivateKey), true)
                    }.generateSecret()
            // RFC 8291 §3.4, then RFC 8188 §2.2 and §2.3 (one record, so the nonce is not combined with a sequence).
            val keyInfo = "WebPush: info".toByteArray() + 0 + recipient.publicKey + senderKey
            val ikm = hmac(hmac(recipient.authSecret, shared), keyInfo + 1)
            val prk = hmac(salt, ikm)
            val key = hmac(prk, "Content-Encoding: aes128gcm".toByteArray() + 0 + 1).copyOf(KEY_BYTES)
            val nonce = hmac(prk, "Content-Encoding: nonce".toByteArray() + 0 + 1).copyOf(NONCE_BYTES)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(TAG_BITS, nonce))
            unpad(cipher.doFinal(ciphertext))
        } catch (error: GeneralSecurityException) {
            Result.Failed("decryption failed (${error.javaClass.simpleName})")
        }

    /** Whom a message is for: the account's key pair, the public half as its uncompressed point, and its secret. */
    private class Recipient(
        val privateKey: PrivateKey,
        val publicKey: ByteArray,
        val authSecret: ByteArray,
    )

    /** The record without its padding: the last non-zero byte is the delimiter, 2 for the last record (RFC 8188 §2). */
    private fun unpad(record: ByteArray): Result {
        val delimiter = record.indexOfLast { it != 0.toByte() }
        return if (delimiter < 0 || record[delimiter] != LAST_RECORD) {
            Result.Failed("no last-record delimiter")
        } else {
            Result.Decrypted(record.copyOf(delimiter))
        }
    }

    private fun publicKeyOf(
        point: ByteArray,
        curveOf: ECPrivateKey,
    ): java.security.PublicKey {
        val x = BigInteger(1, point.copyOfRange(1, 1 + COORDINATE_BYTES))
        val y = BigInteger(1, point.copyOfRange(1 + COORDINATE_BYTES, POINT_BYTES))
        return KeyFactory.getInstance("EC").generatePublic(ECPublicKeySpec(ECPoint(x, y), curveOf.params))
    }

    private fun hmac(
        key: ByteArray,
        data: ByteArray,
    ): ByteArray = Mac.getInstance("HmacSHA256").apply { init(SecretKeySpec(key, "HmacSHA256")) }.doFinal(data)

    private operator fun ByteArray.plus(byte: Int): ByteArray = this + byte.toByte()

    private const val SALT_BYTES = 16
    private const val RECORD_SIZE_BYTES = 4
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
    private const val UNSIGNED_BYTE = 0xFF
}
