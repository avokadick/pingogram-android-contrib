package dev.kyralabs.pingogram.push

import android.app.Application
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
import org.robolectric.annotation.Config

/** [UnifiedPushClient] against a recording [DistributorChannel], with broadcasts as the distributor sends them. */
@RunWith(RobolectricTestRunner::class)
// A plain Application, as for every test but PingogramApplicationTest: Pingogram's own would start the app's work
// for each test, which outlived it and failed a later one.
@Config(application = Application::class)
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

    private fun broadcast(
        action: String,
        token: String,
        vararg extras: Pair<String, String>,
    ) = Intent(action).putExtra(EXTRA_TOKEN, token).apply { extras.forEach { (key, value) -> putExtra(key, value) } }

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
    fun `a new endpoint is kept, acknowledged and given back to send to Telegram`() =
        runTest {
            registered(slot = 2)

            val event =
                client.handle(
                    broadcast(
                        ACTION_NEW_ENDPOINT,
                        "token-2",
                        EXTRA_ENDPOINT to ENDPOINT,
                        EXTRA_ID to "id-1",
                    ),
                )

            val updated = repository.registrations.value.getValue(2)
            assertEquals(ENDPOINT, updated.endpoint)
            assertEquals(UnifiedPushEvent.Endpoint(2, updated), event)
            assertEquals(
                Sent(NTFY, ACTION_MESSAGE_ACK, mapOf(EXTRA_TOKEN to "token-2", EXTRA_ID to "id-1"), false),
                channel.sent.single(),
            )
        }

    @Test
    fun `a broadcast with a token Pingogram did not issue, or breaking the protocol, means nothing`() =
        runTest {
            val registration = registered()

            val forged = client.handle(broadcast(ACTION_NEW_ENDPOINT, "forged", EXTRA_ENDPOINT to ENDPOINT))
            val empty = client.handle(broadcast(ACTION_MESSAGE, "token-0"))
            val oversized = client.handle(broadcast(ACTION_NEW_ENDPOINT, "token-0", EXTRA_ENDPOINT to "x".repeat(1001)))

            assertNull(forged)
            assertNull(empty)
            assertNull(oversized)
            assertEquals(registration, repository.registrations.value.getValue(0))
            assertTrue(channel.sent.isEmpty())
        }

    @Test
    fun `a push gives its account and its encrypted body, and is acknowledged`() =
        runTest {
            registered(slot = 1)

            val event =
                client.handle(
                    broadcast(ACTION_MESSAGE, "token-1", EXTRA_ID to "id-7").putExtra(EXTRA_BYTES_MESSAGE, BYTES),
                )

            val push = event as UnifiedPushEvent.Push
            assertEquals(1, push.slot)
            assertArrayEquals(BYTES, push.body)
            assertEquals(mapOf(EXTRA_TOKEN to "token-1", EXTRA_ID to "id-7"), channel.sent.single().extras)
        }

    @Test
    fun `an ended registration turns the switch off and never registers again by itself`() =
        runTest {
            repository.enabled.value = true
            registered(slot = 0)
            channel.distributors += SUNUP

            val lost = client.handle(broadcast(ACTION_UNREGISTERED, "token-0", EXTRA_USE_DISTRIBUTOR to SUNUP))

            assertEquals(UnifiedPushEvent.Lost(0, reason = null), lost)
            assertFalse(repository.enabled.value)
            assertEquals(NTFY, repository.distributor.value)
            assertTrue(repository.registrations.value.isEmpty())
            // Nothing was sent: no REGISTER to the distributor it named, nor to any other.
            assertTrue(channel.sent.isEmpty())
        }

    @Test
    fun `while off after an ended registration, a later start registers nothing until the user turns it on`() =
        runTest {
            repository.enabled.value = true
            registered(slot = 0)
            client.handle(broadcast(ACTION_UNREGISTERED, "token-0"))

            // The next process: the switch is off, so the caller does not register (it registers only while on).
            val next = UnifiedPushClient(repository, channel, keys)
            assertFalse(repository.enabled.value)
            assertTrue(channel.sent.none { it.action == ACTION_REGISTER })

            // The user turns it on again: one REGISTER, under a new token.
            repository.enabled.value = true
            next.register(0)
            val register = channel.sent.single { it.action == ACTION_REGISTER }
            assertNotEquals("token-0", register.extras[EXTRA_TOKEN])
        }

    @Test
    fun `a refusal drops the token and turns the switch off without retrying, and an answer already given stands`() =
        runTest {
            repository.enabled.value = true
            registered(slot = 0, endpoint = ENDPOINT)
            assertNull(client.handle(broadcast(ACTION_REGISTRATION_FAILED, "token-0", EXTRA_REASON to "NETWORK")))
            assertEquals(
                ENDPOINT,
                repository.registrations.value
                    .getValue(0)
                    .endpoint,
            )

            registered(slot = 1)
            val lost = client.handle(broadcast(ACTION_REGISTRATION_FAILED, "token-1", EXTRA_REASON to "INTERNAL_ERROR"))

            assertEquals(UnifiedPushEvent.Lost(1, "INTERNAL_ERROR"), lost)
            assertNull(repository.registrations.value[1])
            assertFalse(repository.enabled.value)
            assertTrue(channel.sent.isEmpty())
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
