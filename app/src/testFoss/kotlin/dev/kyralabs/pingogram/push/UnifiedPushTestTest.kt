package dev.kyralabs.pingogram.push

import dev.kyralabs.pingogram.core.common.time.WallClock
import dev.kyralabs.pingogram.core.domain.model.PushTestResult
import dev.kyralabs.pingogram.core.testing.FakeUnifiedPushRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/** [UnifiedPushTest]: one push to the account's own address, and what each answer from the push server means. */
@OptIn(ExperimentalCoroutinesApi::class)
class UnifiedPushTestTest {
    private val keys = WebPushKeys(PlainCipher)
    private val settings = FakeUnifiedPushRepository()
    private val posted = mutableListOf<String>()
    private var answer: PushServer.Answer? = PushServer.Answer(code = 201)
    private var delivers = false
    private val others = mutableListOf<Boolean>()
    private var activeSlot = 0
    private val renewed = mutableListOf<Int>()
    private lateinit var test: UnifiedPushTest

    private fun TestScope.newTest() {
        test =
            UnifiedPushTest(
                settings = settings,
                privateKey = keys::privateKey,
                server =
                    PushServer { endpoint, body ->
                        posted += endpoint
                        if (delivers) {
                            val slot =
                                settings.registrations.value.entries
                                    .single { it.value.endpoint == endpoint }
                                    .key
                            // While the test waits: another account's push, then another push for the same account.
                            others += test.recognize(UnifiedPushEvent.Push(slot + 1, body))
                            others += test.recognize(UnifiedPushEvent.Push(slot, ByteArray(body.size)))
                            test.recognize(UnifiedPushEvent.Push(slot, body))
                        }
                        answer
                    },
                activeSlot = { activeSlot },
                clock = FixedClock(NOW),
                renew = { renewed += it },
            )
    }

    private fun register(vararg slots: Int) {
        settings.registrations.value =
            slots.associateWith { keys.newRegistration(NTFY).copy(endpoint = "https://ntfy.sh/up$it") }
    }

    @Test
    fun `the push comes back and decrypts, so notifications work, and it goes to the active account`() =
        runTest {
            register(0, 1)
            activeSlot = 1
            delivers = true
            newTest()

            assertEquals(PushTestResult.Works, test.sendTest())
            assertEquals(listOf("https://ntfy.sh/up1"), posted)
        }

    @Test
    fun `accepted but not back within 10 s, the distributor isn't delivering`() =
        runTest {
            register(0)
            newTest()

            assertEquals(PushTestResult.NotDelivering, test.sendTest())
            assertEquals(UnifiedPushTest.WAIT.inWholeMilliseconds, currentTime)
        }

    @Test
    fun `429 with code 42908 is the daily limit, with its reset from Retry-After`() =
        runTest {
            register(0)
            newTest()

            answer = PushServer.Answer(429, retryAfter = "3600", body = """{"code":42908,"http":429}""")
            val inSeconds = test.sendTest()
            answer = PushServer.Answer(429, retryAfter = "Wed, 02 Dec 2026 00:00:00 GMT", body = """{"code":42908}""")
            val atDate = test.sendTest()
            answer = PushServer.Answer(429, body = """{"code":42908}""")
            val unsaid = test.sendTest()

            assertEquals(PushTestResult.DailyLimit(NOW.plusSeconds(3600)), inSeconds)
            assertEquals(PushTestResult.DailyLimit(Instant.parse("2026-12-02T00:00:00Z")), atDate)
            assertEquals(PushTestResult.DailyLimit(null), unsaid)
        }

    @Test
    fun `404 or 410, or no address at all, means the registration is gone`() =
        runTest {
            newTest()
            val none = test.sendTest()
            register(0)

            answer = PushServer.Answer(404)
            val notFound = test.sendTest()
            answer = PushServer.Answer(410)
            val gone = test.sendTest()

            assertEquals(
                listOf(PushTestResult.RegistrationGone, PushTestResult.RegistrationGone),
                listOf(notFound, gone),
            )
            assertEquals(PushTestResult.RegistrationGone, none)
        }

    @Test
    fun `any other answer, or none, means the distributor isn't delivering`() =
        runTest {
            register(0)
            newTest()

            val results =
                listOf(PushServer.Answer(429, body = """{"code":42901}"""), PushServer.Answer(500), null).map {
                    answer = it
                    test.sendTest()
                }

            assertEquals(List(3) { PushTestResult.NotDelivering }, results)
        }

    @Test
    fun `a push that isn't the test push is not recognized, so it wakes its account`() =
        runTest {
            register(0, 1)
            delivers = true
            newTest()

            val idle = test.recognize(UnifiedPushEvent.Push(0, ByteArray(200)))
            test.sendTest()

            assertFalse(idle)
            assertEquals(listOf(false, false), others)
        }

    @Test
    fun `setting up again renews the tested account, or the active one without any address`() =
        runTest {
            register(1)
            activeSlot = 0
            newTest()

            test.setUpAgain()
            settings.registrations.value = emptyMap()
            test.setUpAgain()

            assertEquals(listOf(1, 0), renewed)
        }

    private class FixedClock(
        private val now: Instant,
    ) : WallClock {
        override fun now(): Instant = now

        override fun zone(): ZoneId = ZoneOffset.UTC

        override val minutes: SharedFlow<Instant> = MutableSharedFlow()
    }

    private object PlainCipher : PrivateKeyCipher {
        override fun wrap(key: ByteArray): ByteArray = key

        override fun unwrap(wrapped: ByteArray): ByteArray = wrapped
    }

    private companion object {
        const val NTFY = "io.heckel.ntfy"
        val NOW: Instant = Instant.parse("2026-12-01T10:00:00Z")
    }
}
