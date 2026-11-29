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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** [UnifiedPushClient] against a recording [DistributorChannel], with broadcasts as the distributor sends them. */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class UnifiedPushClientTest {
    private val repository = FakeUnifiedPushRepository()
    private val channel = RecordingChannel()
    private val client = UnifiedPushClient(repository, channel)

    private fun TestScope.events(): List<UnifiedPushEvent> =
        mutableListOf<UnifiedPushEvent>().also { events ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { client.events.collect(events::add) }
        }

    private fun registered(
        slot: Int = 0,
        endpoint: String? = null,
    ): UnifiedPushRegistration {
        repository.distributor.value = NTFY
        val registration = UnifiedPushRegistration("token-$slot", "secret-$slot", endpoint)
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
    fun `registering keeps a new token and secret, identifies Pingogram, and reuses them after`() =
        runTest {
            repository.distributor.value = NTFY

            assertEquals(Outcome.Success(Unit), client.register(1))
            val registration = repository.registrations.value.getValue(1)
            assertNull(registration.endpoint)
            val extras = mapOf(EXTRA_TOKEN to registration.token, EXTRA_MESSAGE to "Pingogram, account 2")
            assertEquals(
                Sent(NTFY, ACTION_REGISTER, registration.token, identify = true, extras),
                channel.sent.single(),
            )

            client.register(1)
            assertEquals(registration, repository.registrations.value.getValue(1))
            assertEquals(registration.token, channel.sent.last().token)
        }

    @Test
    fun `a new endpoint is kept and acknowledged`() =
        runTest {
            registered(slot = 2)

            client.handle(broadcast(ACTION_NEW_ENDPOINT, "token-2", EXTRA_ENDPOINT to ENDPOINT, EXTRA_ID to "id-1"))

            assertEquals(
                ENDPOINT,
                repository.registrations.value
                    .getValue(2)
                    .endpoint,
            )
            val ack = channel.sent.single()
            assertEquals(ACTION_MESSAGE_ACK, ack.action)
            assertEquals(mapOf(EXTRA_TOKEN to "token-2", EXTRA_ID to "id-1"), ack.extras)
            assertEquals(false, ack.identify)
        }

    @Test
    fun `a broadcast with a token Pingogram did not issue, or breaking the protocol, is ignored`() =
        runTest {
            val events = events()
            val registration = registered()

            client.handle(broadcast(ACTION_NEW_ENDPOINT, "forged", EXTRA_ENDPOINT to ENDPOINT))
            client.handle(Intent(ACTION_MESSAGE).putExtra(EXTRA_TOKEN, "forged").putExtra(EXTRA_BYTES_MESSAGE, BYTES))
            client.handle(broadcast(ACTION_MESSAGE, "token-0"))
            client.handle(broadcast(ACTION_NEW_ENDPOINT, "token-0", EXTRA_ENDPOINT to "x".repeat(1001)))

            assertEquals(registration, repository.registrations.value.getValue(0))
            assertTrue(channel.sent.isEmpty())
            assertTrue(events.isEmpty())
        }

    @Test
    fun `a push wakes its account and is acknowledged`() =
        runTest {
            val events = events()
            registered(slot = 1)

            client.handle(broadcast(ACTION_MESSAGE, "token-1", EXTRA_ID to "id-7").putExtra(EXTRA_BYTES_MESSAGE, BYTES))

            assertEquals(listOf(UnifiedPushEvent.Push(1)), events)
            assertEquals(mapOf(EXTRA_TOKEN to "token-1", EXTRA_ID to "id-7"), channel.sent.single().extras)
        }

    @Test
    fun `an ended registration moves to the distributor named, or is lost`() =
        runTest {
            val events = events()
            registered(slot = 0)
            channel.distributors += SUNUP

            client.handle(broadcast(ACTION_UNREGISTERED, "token-0", EXTRA_USE_DISTRIBUTOR to SUNUP))
            assertEquals(SUNUP, repository.distributor.value)
            val moved = repository.registrations.value.getValue(0)
            assertNotEquals("token-0", moved.token)
            val sent = channel.sent.last()
            assertEquals(SUNUP to ACTION_REGISTER, sent.distributor to sent.action)
            assertEquals(moved.token, sent.token)

            client.handle(broadcast(ACTION_UNREGISTERED, moved.token))
            assertTrue(repository.registrations.value.isEmpty())
            assertEquals(listOf(UnifiedPushEvent.Lost(0, reason = null)), events)
        }

    @Test
    fun `a refusal drops the token, an internal error is retried once, and an answer already given stands`() =
        runTest {
            val events = events()
            registered(slot = 0, endpoint = ENDPOINT)
            client.handle(broadcast(ACTION_REGISTRATION_FAILED, "token-0", EXTRA_REASON to "NETWORK"))
            assertEquals(
                ENDPOINT,
                repository.registrations.value
                    .getValue(0)
                    .endpoint,
            )

            registered(slot = 1)
            client.handle(broadcast(ACTION_REGISTRATION_FAILED, "token-1", EXTRA_REASON to "INTERNAL_ERROR"))
            val retry = repository.registrations.value.getValue(1)
            assertNotEquals("token-1", retry.token)
            client.handle(broadcast(ACTION_REGISTRATION_FAILED, retry.token, EXTRA_REASON to "INTERNAL_ERROR"))

            assertNull(repository.registrations.value[1])
            assertEquals(listOf(UnifiedPushEvent.Lost(1, "INTERNAL_ERROR")), events)
        }

    @Test
    fun `unregistering tells the distributor and forgets the token`() =
        runTest {
            registered(slot = 3)

            client.unregister(3)

            assertEquals(Sent(NTFY, ACTION_UNREGISTER, "token-3", identify = true), channel.sent.single())
            assertNull(repository.registrations.value[3])
        }

    private data class Sent(
        val distributor: String,
        val action: String,
        val token: String?,
        val identify: Boolean,
        val extras: Map<String, String> = mapOf(EXTRA_TOKEN to token.orEmpty()),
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
            sent += Sent(distributor, action, extras[EXTRA_TOKEN], identify, extras)
        }
    }

    private companion object {
        const val NTFY = "io.heckel.ntfy"
        const val SUNUP = "org.unifiedpush.distributor.sunup"
        const val ENDPOINT = "https://ntfy.example/upAbC123"
        val BYTES = byteArrayOf(1, 2, 3)
    }
}
