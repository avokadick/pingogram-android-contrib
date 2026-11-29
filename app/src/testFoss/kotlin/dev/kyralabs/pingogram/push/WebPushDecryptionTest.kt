package dev.kyralabs.pingogram.push

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECPrivateKeySpec

/** [WebPushDecryption] against RFC 8291's own example (§5, Appendix A): its keys, secret and message. */
class WebPushDecryptionTest {
    private val userAgentPrivate: PrivateKey =
        KeyFactory.getInstance("EC").generatePrivate(
            ECPrivateKeySpec(BigInteger(1, decode("q1dXpw3UpT5VOmu_cf_v6ih07Aems3njxI-JWgLcM94")), p256),
        )
    private val userAgentPublic =
        decode("BCVxsr7N_eNgVRqvHtD0zTZsEc6-VV-JvLexhqUzORcxaOzi6-AYWXvTBHm4bjyPjs7Vd8pZGH6SRpkNtoIAiw4")
    private val authSecret = decode("BTBZMqHH6r4Tts7J_aSIgg")
    private val body =
        decode(
            "DGv6ra1nlYgDCS1FRnbzlwAAEABBBP4z9KsN6nGRTbVYI_c7VJSPQTBtkgcy27ml" +
                "mlMoZIIgDll6e3vCYLocInmYWAmS6TlzAC8wEqKK6PBru3jl7A_yl95bQpu6cVPT" +
                "pK4Mqgkf1CXztLVBSt2Ks3oZwbuwXPXLWyouBWLVWGNWQexSgSxsj_Qulcy4a-fN",
        )

    @Test
    fun `decrypts the RFC's message`() {
        val result = WebPushDecryption.decrypt(body, userAgentPrivate, userAgentPublic, authSecret)

        val plaintext = (result as WebPushDecryption.Result.Decrypted).plaintext
        assertEquals("When I grow up, I want to be a watermelon", String(plaintext, Charsets.UTF_8))
    }

    @Test
    fun `a wrong auth secret fails authentication instead of producing bytes`() {
        val result = WebPushDecryption.decrypt(body, userAgentPrivate, userAgentPublic, ByteArray(16))

        assertEquals(WebPushDecryption.Result.Failed("decryption failed (AEADBadTagException)"), result)
    }

    @Test
    fun `a body that is not aes128gcm says why`() {
        val noKeyId = body.copyOf().also { it[20] = 0 }

        val short = WebPushDecryption.decrypt(body.copyOf(40), userAgentPrivate, userAgentPublic, authSecret)
        val other = WebPushDecryption.decrypt(noKeyId, userAgentPrivate, userAgentPublic, authSecret)

        assertTrue((short as WebPushDecryption.Result.Failed).reason.contains("shorter than an aes128gcm header"))
        assertTrue((other as WebPushDecryption.Result.Failed).reason.startsWith("not aes128gcm"))
    }

    private companion object {
        val p256 =
            (
                KeyPairGenerator
                    .getInstance("EC")
                    .apply { initialize(ECGenParameterSpec("secp256r1")) }
                    .generateKeyPair()
                    .public as ECPublicKey
            ).params

        fun decode(text: String): ByteArray = WebPushKeys.decodeBase64Url(text)
    }
}
