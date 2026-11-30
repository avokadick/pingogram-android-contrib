package dev.kyralabs.pingogram.push

import org.junit.Assert.assertNull
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.KeyAgreement

/** How [WebPushKeys] encodes a P-256 public key for Telegram's `p256dh` (the Keystore itself needs a device). */
class WebPushKeysTest {
    private fun newKey(): ECPublicKey =
        KeyPairGenerator
            .getInstance("EC")
            .apply { initialize(ECGenParameterSpec("secp256r1")) }
            .generateKeyPair()
            .public as ECPublicKey

    @Test
    fun `a key is 65 bytes, 0x04 then x and y, in 87 base64url characters`() {
        repeat(KEYS) {
            val key = newKey()

            val point = WebPushKeys.uncompressed(key)
            val encoded = WebPushKeys.base64Url(point)

            assertEquals(65, point.size)
            assertEquals(0x04.toByte(), point[0])
            assertEquals(key.w.affineX, BigInteger(1, point.copyOfRange(1, 33)))
            assertEquals(key.w.affineY, BigInteger(1, point.copyOfRange(33, 65)))
            assertEquals(87, encoded.length)
            assertArrayEquals(point, Base64.getUrlDecoder().decode(encoded))
        }
    }

    @Test
    fun `a coordinate is always 32 bytes, without a sign byte and with its leading zeros`() {
        val small = WebPushKeys.coordinate(BigInteger.ONE)
        val highBit = WebPushKeys.coordinate(BigInteger.ONE.shiftLeft(255))

        assertEquals(32, small.size)
        assertEquals(BigInteger.ONE, BigInteger(1, small))
        assertEquals(32, highBit.size)
        assertEquals(BigInteger.ONE.shiftLeft(255), BigInteger(1, highBit))
    }

    @Test
    fun `a generated pair's private key comes back unwrapped and belongs to its public key`() {
        val keys = WebPushKeys(XorCipher)
        val pair = keys.generate()
        val other =
            KeyPairGenerator
                .getInstance(
                    "EC",
                ).apply { initialize(ECGenParameterSpec("secp256r1")) }
                .generateKeyPair()

        val privateKey = keys.privateKey(pair.privateKey)
        val point = WebPushKeys.decodeBase64Url(pair.publicKey)
        val publicKey =
            KeyFactory.getInstance("EC").generatePublic(
                ECPublicKeySpec(
                    ECPoint(BigInteger(1, point.copyOfRange(1, 33)), BigInteger(1, point.copyOfRange(33, 65))),
                    (requireNotNull(privateKey) as ECPrivateKey).params,
                ),
            )

        // ECDH agrees from both sides only if the unwrapped private key is the published public key's.
        assertArrayEquals(agree(requireNotNull(privateKey), other.public), agree(other.private, publicKey))
    }

    @Test
    fun `a private key that cannot be read back is none, not a failure`() {
        val lost =
            object : PrivateKeyCipher {
                override fun wrap(key: ByteArray): ByteArray = key

                override fun unwrap(wrapped: ByteArray): ByteArray = throw AEADBadTagException("Keystore key replaced")
            }
        val keys = WebPushKeys(lost)

        assertNull(keys.privateKey(keys.generate().privateKey))
        assertNull(WebPushKeys(XorCipher).privateKey("not base64url!"))
        assertNull(WebPushKeys(XorCipher).privateKey(WebPushKeys.base64Url(byteArrayOf(1, 2, 3))))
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

    /** A stand-in for the Keystore: reversible, and not the identity, so an unwrapped key is really unwrapped. */
    private object XorCipher : PrivateKeyCipher {
        override fun wrap(key: ByteArray): ByteArray = key.map { (it.toInt() xor 0x5A).toByte() }.toByteArray()

        override fun unwrap(wrapped: ByteArray): ByteArray = wrap(wrapped)
    }

    private companion object {
        const val KEYS = 20
    }
}
