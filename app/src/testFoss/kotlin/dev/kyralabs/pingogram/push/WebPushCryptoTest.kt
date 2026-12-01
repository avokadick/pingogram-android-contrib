package dev.kyralabs.pingogram.push

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPrivateKeySpec
import java.security.spec.ECPublicKeySpec
import java.util.Base64

/** [WebPushCrypto] against RFC 8291's own example (§5, Appendix A): its keys, salt, secret and message. */
class WebPushCryptoTest {
    private val receiverPrivate = privateKey("q1dXpw3UpT5VOmu_cf_v6ih07Aems3njxI-JWgLcM94")
    private val receiverPublic =
        decode("BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4")
    private val sender =
        KeyPair(
            publicKey("BP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27mlmlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A8"),
            privateKey("yfWPiYE-n46HLnH0KqZOF1fJJU3MYrct3AELtAQ-oRw"),
        )
    private val salt = decode("DGv6ra1nlYgDCS1FRnbzlw")
    private val authSecret = decode("BTBZMqHH6r4Tts7J_aSIgg")
    private val plaintext = "When I grow up, I want to be a watermelon".toByteArray()
    private val body =
        decode(
            "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27ml" +
                "mlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPT" +
                "pK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN",
        )

    @Test
    fun `encrypts the RFC's message to the RFC's bytes`() {
        val encrypted = WebPushCrypto.encrypt(plaintext, receiverPublic, authSecret, sender, salt)

        assertArrayEquals(body, encrypted)
    }

    @Test
    fun `decrypts the RFC's message`() {
        val decrypted = WebPushCrypto.decrypt(body, receiverPrivate, receiverPublic, authSecret)

        assertEquals(String(plaintext), decrypted?.let(::String))
    }

    @Test
    fun `a message to a new key and salt decrypts back`() {
        val receiver = newPair()
        val receiverKey = WebPushKeys.uncompressed(receiver.public as ECPublicKey)

        val encrypted = WebPushCrypto.encrypt(plaintext, receiverKey, authSecret)

        assertArrayEquals(plaintext, WebPushCrypto.decrypt(encrypted, receiver.private, receiverKey, authSecret))
    }

    @Test
    fun `a wrong secret, a cut body or another coding decrypts to nothing`() {
        val otherCoding = body.copyOf().also { it[20] = 0 }

        assertNull(WebPushCrypto.decrypt(body, receiverPrivate, receiverPublic, ByteArray(16)))
        assertNull(WebPushCrypto.decrypt(body.copyOf(40), receiverPrivate, receiverPublic, authSecret))
        assertNull(WebPushCrypto.decrypt(otherCoding, receiverPrivate, receiverPublic, authSecret))
    }

    private companion object {
        const val CURVE = "secp256r1"
        val p256 =
            (
                KeyPairGenerator
                    .getInstance("EC")
                    .apply { initialize(ECGenParameterSpec(CURVE)) }
                    .generateKeyPair()
                    .public as ECPublicKey
            ).params

        fun newPair(): KeyPair =
            KeyPairGenerator.getInstance("EC").run {
                initialize(ECGenParameterSpec(CURVE))
                generateKeyPair()
            }

        fun decode(text: String): ByteArray = Base64.getUrlDecoder().decode(text)

        fun privateKey(scalar: String): PrivateKey =
            KeyFactory.getInstance("EC").generatePrivate(ECPrivateKeySpec(BigInteger(1, decode(scalar)), p256))

        fun publicKey(point: String): ECPublicKey {
            val bytes = decode(point)
            val w = ECPoint(BigInteger(1, bytes.copyOfRange(1, 33)), BigInteger(1, bytes.copyOfRange(33, 65)))
            return KeyFactory.getInstance("EC").generatePublic(ECPublicKeySpec(w, p256)) as ECPublicKey
        }
    }
}
