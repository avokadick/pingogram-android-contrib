package dev.kyralabs.pingogram.push

import android.app.Application
import android.content.Intent
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.UnifiedPushRegistration
import dev.kyralabs.pingogram.core.domain.repository.PushRepository
import dev.kyralabs.pingogram.core.testing.FakeUnifiedPushRepository
import dev.kyralabs.pingogram.push.UnifiedPushController.Login
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_NEW_ENDPOINT
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_REGISTER
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_UNREGISTER
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_UNREGISTERED
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_ENDPOINT
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_TOKEN
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Duration

/** [UnifiedPushController] following the switch and the accounts, with broadcasts as the distributor sends them. */
@RunWith(RobolectricTestRunner::class)
// A plain Application, as for every test but PingogramApplicationTest: Pingogram's own would start the app's work
// for each test, which outlived it and failed a later one.
@Config(application = Application::class)
@OptIn(ExperimentalCoroutinesApi::class)
class UnifiedPushControllerTest {
    private val settings = FakeUnifiedPushRepository().apply { distributor.value = NTFY }
    private val channel = Channel()
    private val client = UnifiedPushClient(settings, channel, WebPushKeys(Plain))
    private val logins = MutableStateFlow(mapOf(0 to Login.SignedIn))
    private val pushes = mapOf(0 to Push(), 1 to Push())

    private fun TestScope.started(): UnifiedPushController =
        UnifiedPushController(settings, client, logins, pushes::get, backgroundScope).also {
            it.start()
            runCurrent()
        }

    private fun kept(slot: Int) =
        UnifiedPushRegistration(NTFY, "token-$slot", "public", "private", "secret", "https://ntfy.sh/up$slot").also {
            settings.registrations.value += slot to it
        }

    private fun sent(action: String) = channel.sent.filter { it.first == action }

    @Test
    fun `a signed-in account registers while the switch is on, and turning it off ends it everywhere`() =
        runTest {
            settings.enabled.value = true
            started()
            assertEquals(1, sent(ACTION_REGISTER).size)

            settings.enabled.value = false
            runCurrent()

            assertEquals(1, sent(ACTION_UNREGISTER).size)
            assertEquals(1, pushes.getValue(0).unregistered)
            assertTrue(settings.registrations.value.isEmpty())
        }

    @Test
    fun `an account whose TDLib is still starting keeps its registration, and one that signed out ends it`() =
        runTest {
            settings.enabled.value = true
            kept(0)
            kept(1)
            logins.value = mapOf(0 to Login.Starting, 1 to Login.Starting)
            started()
            assertTrue(sent(ACTION_UNREGISTER).isEmpty())

            logins.value = mapOf(0 to Login.Starting, 1 to Login.SignedOut)
            runCurrent()

            assertEquals(listOf("token-1"), sent(ACTION_UNREGISTER).map { it.second[EXTRA_TOKEN] })
            assertEquals(0, pushes.getValue(0).unregistered)
            assertEquals(1, pushes.getValue(1).unregistered)
        }

    @Test
    fun `with the switch off nothing registers`() =
        runTest {
            started()

            assertTrue(sent(ACTION_REGISTER).isEmpty())
        }

    @Test
    fun `a new endpoint goes to its account's Telegram registration`() =
        runTest {
            settings.enabled.value = true
            val registration = kept(0)

            controllerBroadcast(ACTION_NEW_ENDPOINT, registration.token, EXTRA_ENDPOINT to "https://ntfy.sh/new")

            assertEquals(listOf(Triple("https://ntfy.sh/new", "public", "secret")), pushes.getValue(0).registered)
        }

    @Test
    fun `an ended registration unregisters at Telegram, turns the switch off, and nothing registers again`() =
        runTest {
            settings.enabled.value = true
            val registration = kept(0)
            val controller = started()
            val registers = sent(ACTION_REGISTER).size

            val event = controller.onBroadcast(broadcast(ACTION_UNREGISTERED, registration.token))
            runCurrent()

            assertEquals(UnifiedPushEvent.Lost(0, reason = null), event)
            assertFalse(settings.enabled.value)
            assertEquals(1, pushes.getValue(0).unregistered)
            assertEquals(registers, sent(ACTION_REGISTER).size)
        }

    private suspend fun TestScope.controllerBroadcast(
        action: String,
        token: String,
        vararg extras: Pair<String, String>,
    ) {
        started().onBroadcast(broadcast(action, token, *extras))
        runCurrent()
    }

    private fun broadcast(
        action: String,
        token: String,
        vararg extras: Pair<String, String>,
    ) = Intent(action).putExtra(EXTRA_TOKEN, token).apply { extras.forEach { (key, value) -> putExtra(key, value) } }

    /** The distributors: ntfy alone; records what is sent to it, by action and extras. */
    private class Channel : DistributorChannel {
        val sent = mutableListOf<Pair<String, Map<String, String>>>()

        override fun installed(): List<String> = listOf(NTFY)

        override fun send(
            distributor: String,
            action: String,
            extras: Map<String, String>,
            identify: Boolean,
        ) {
            sent += action to extras
        }
    }

    /** An account's Telegram registration, as far as Web Push goes. */
    private class Push : PushRepository {
        val registered = mutableListOf<Triple<String, String, String>>()
        var unregistered = 0
        override val receiverId: StateFlow<Long?> = MutableStateFlow(null)

        override fun start() = Unit

        override fun onNewToken(token: String) = Unit

        override suspend fun receiverIdOf(data: Map<String, String>): Long? = null

        override suspend fun processPush(
            data: Map<String, String>,
            sentTimeMillis: Long,
            notificationSound: String?,
        ): Outcome<Unit> = Outcome.Success(Unit)

        override suspend fun registerWebPush(
            endpoint: String,
            publicKey: String,
            authSecret: String,
        ): Outcome<Unit> {
            registered += Triple(endpoint, publicKey, authSecret)
            return Outcome.Success(Unit)
        }

        override suspend fun unregisterWebPush(): Outcome<Unit> {
            unregistered++
            return Outcome.Success(Unit)
        }

        override suspend fun catchUp(within: Duration): Boolean = true
    }

    /** Keeps keys as they are: these tests read no private key. */
    private object Plain : PrivateKeyCipher {
        override fun wrap(key: ByteArray): ByteArray = key

        override fun unwrap(wrapped: ByteArray): ByteArray = wrapped
    }

    private companion object {
        const val NTFY = "io.heckel.ntfy"
    }
}
