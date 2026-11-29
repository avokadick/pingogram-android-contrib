package dev.kyralabs.pingogram.push

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.util.Base64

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

    private companion object {
        const val KEYS = 20
    }
}
