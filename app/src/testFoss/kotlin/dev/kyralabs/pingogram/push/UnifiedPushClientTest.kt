package dev.kyralabs.pingogram.push

import android.content.Intent
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.UnifiedPushRegistration
import dev.kyralabs.pingogram.core.testing.FakeUnifiedPushRepository
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_MESSAGE
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_MESSAGE_ACK
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_NEW_ENDPOINT
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_REGISTER
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_REGISTRATION_FAILED
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_UNREGISTER
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_UNREGISTERED
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_BYTES_MESSAGE
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_ENDPOINT
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_ID
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_MESSAGE
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_REASON
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_TOKEN
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_USE_DISTRIBUTOR
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** [UnifiedPushClient] against a recording [DistributorChannel], with broadcasts as the distributor sends them. */
@RunWith(RobolectricTestRunner::class)
class UnifiedPushClientTest {
    private val repository = FakeUnifiedPushRepository()
    private val channel = RecordingChannel()
    private val keys = WebPushKeys(PlainCipher)
    private val client = UnifiedPushClient(repository, channel, keys)

    private fun registered(
        slot: Int = 0,
        endpoint: String? = null,
    ): UnifiedPushRegistration {
        repository.distributor.value = NTFY
        val registration = UnifiedPushRegistration(NTFY, "token-$slot", "public", "private", "secret", endpoint)
        repository.registrations.value += slot to registration
        return registration
    }

    @Test
    fun `without a distributor, or with one no longer installed, nothing registers`() =
        runTest {
            assertEquals(Outcome.Failure(DomainError.NotFound), client.register(0))
            repository.distributor.value = "org.example.removed"
            assertEquals(Outcome.Failure(DomainError.NotFound), client.register(0))

            assertTrue(channel.sent.isEmpty())
            assertTrue(repository.registrations.value.isEmpty())
        }

    @Test
    fun `settings that cannot be read make no token`() =
        runTest {
            repository.distributor.value = NTFY
            repository.failure = DomainError.Unknown(code = 0, message = "unreadable")

            assertTrue(client.register(0) is Outcome.Failure)

            assertTrue(channel.sent.isEmpty())
            assertTrue(repository.registrations.value.isEmpty())
        }

    @Test
    fun `registering keeps the distributor, a token and a key, identifies Pingogram, and happens once per process`() =
        runTest {
            repository.distributor.value = NTFY

            assertEquals(Outcome.Success(Unit), client.register(1))
            client.register(1)
            client.register(1)

            val registration = repository.registrations.value.getValue(1)
            assertEquals(NTFY, registration.distributor)
            assertEquals(87, registration.publicKey.length)
            assertEquals(22, registration.authSecret.length)
            val extras = mapOf(EXTRA_TOKEN to registration.token, EXTRA_MESSAGE to "Pingogram, account 2")
            assertEquals(listOf(Sent(NTFY, ACTION_REGISTER, extras, identify = true)), channel.sent)
        }

    @Test
    fun `the next process registers again under the same token`() =
        runTest {
            val registration = registered(slot = 0, endpoint = ENDPOINT)

            UnifiedPushClient(repository, channel, keys).register(0)

            assertEquals(registration, repository.registrations.value.getValue(0))
            assertEquals(registration.token, channel.sent.single().extras[EXTRA_TOKEN])
        }

    @Test
    fun `another distributor first unregisters the token the old one has`() =
        runTest {
            val old = registered(slot = 0, endpoint = ENDPOINT)
            channel.distributors += SUNUP
            repository.distributor.value = SUNUP

            client.register(0)

            assertEquals(
                Sent(NTFY, ACTION_UNREGISTER, mapOf(EXTRA_TOKEN to old.token), identify = true),
                channel.sent[0],
            )
            val new = repository.registrations.value.getValue(0)
            assertEquals(SUNUP, new.distributor)
            assertNotEquals(old.token, new.token)
            assertEquals(
                Sent(
                    SUNUP,
                    ACTION_REGISTER,
                    mapOf(
                        EXTRA_TOKEN to new.token,
                        EXTRA_MESSAGE to "Pingogram, account 1",
                    ),
                    true,
                ),
                channel.sent[1],
            )
        }

    @Test
    fun `unregistering tells its distributor and forgets the registration`() =
        runTest {
            registered(slot = 3)

            client.unregister(3)

            assertEquals(
                Sent(NTFY, ACTION_UNREGISTER, mapOf(EXTRA_TOKEN to "token-3"), identify = true),
                channel.sent.single(),
            )
            assertNull(repository.registrations.value[3])
        }

    private data class Sent(
        val distributor: String,
        val action: String,
        val extras: Map<String, String>,
        val identify: Boolean,
    )

    private class RecordingChannel : DistributorChannel {
        val distributors = mutableListOf(NTFY)
        val sent = mutableListOf<Sent>()

        override fun installed(): List<String> = distributors

        override fun send(
            distributor: String,
            action: String,
            extras: Map<String, String>,
            identify: Boolean,
        ) {
            sent += Sent(distributor, action, extras, identify)
        }
    }

    /** No Keystore under Robolectric: the key is kept as it is. */
    private object PlainCipher : PrivateKeyCipher {
        override fun wrap(key: ByteArray): ByteArray = key

        override fun unwrap(wrapped: ByteArray): ByteArray = wrapped
    }

    private companion object {
        const val NTFY = "io.heckel.ntfy"
        const val SUNUP = "org.unifiedpush.distributor.sunup"
        const val ENDPOINT = "https://ntfy.example/upAbC123"
        val BYTES = byteArrayOf(1, 2, 3)
    }
}
