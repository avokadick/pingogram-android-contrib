package dev.kyralabs.pingogram.push

import android.app.Application
import android.content.Intent
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.UnifiedPushRegistration
import dev.kyralabs.pingogram.core.domain.repository.PushRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Duration

/** [UnifiedPushWake]: a push wakes its account within the receiver's time, and a lost registration tells the user. */
@RunWith(RobolectricTestRunner::class)
// A plain Application, as for every test but PingogramApplicationTest: Pingogram's own would start the app's work
// for each test, which outlived it and failed a later one.
@Config(application = Application::class)
class UnifiedPushWakeTest {
    private val later = mutableListOf<Int>()
    private val notices = mutableListOf<Int>()
    private val account = Account()

    private fun wake(
        event: UnifiedPushEvent?,
        isTest: Boolean = false,
    ) = UnifiedPushWake(
        broadcast = { event },
        push = { slot -> account.takeIf { slot == 1 } },
        continueLater = { later += it },
        notice = { notices += it },
        isTest = { isTest },
    )

    @Test
    fun `a push that catches up within the receiver's time hands nothing on`() =
        runTest {
            account.caughtUp = true

            wake(UnifiedPushEvent.Push(1, byteArrayOf(1))).handle(Intent())

            assertEquals(listOf(UnifiedPushWake.RECEIVER_TIME), account.waited)
            assertEquals(emptyList<Int>(), later)
        }

    @Test
    fun `a push that does not catch up in time continues as work, not as a wait in the receiver`() =
        runTest {
            account.caughtUp = false

            wake(UnifiedPushEvent.Push(1, byteArrayOf(1))).handle(Intent())

            assertEquals(listOf(UnifiedPushWake.RECEIVER_TIME), account.waited)
            assertEquals(listOf(1), later)
        }

    @Test
    fun `the test push the user waits for wakes no account`() =
        runTest {
            wake(UnifiedPushEvent.Push(1, byteArrayOf(1)), isTest = true).handle(Intent())

            assertEquals(emptyList<Any>(), account.waited)
            assertEquals(emptyList<Int>(), later)
        }

    @Test
    fun `a lost registration tells the user, and other broadcasts do nothing`() =
        runTest {
            wake(UnifiedPushEvent.Lost(1, reason = null)).handle(Intent())
            wake(UnifiedPushEvent.Endpoint(1, UnifiedPushRegistration("d", "t", "p", "k", "a", "e"))).handle(Intent())
            wake(null).handle(Intent())

            assertEquals(listOf(1), notices)
            assertEquals(emptyList<Duration>(), account.waited)
        }

    /** An account's push, as far as waking it goes: whether it catches up, and how long it was given. */
    private class Account : PushRepository {
        var caughtUp = true
        val waited = mutableListOf<Duration>()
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
        ): Outcome<Unit> = Outcome.Success(Unit)

        override suspend fun unregisterWebPush(): Outcome<Unit> = Outcome.Success(Unit)

        override suspend fun catchUp(within: Duration): Boolean {
            waited += within
            return caughtUp
        }
    }
}
