package dev.kyralabs.pingogram.core.data.repository

import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.ActiveNotifications
import dev.kyralabs.pingogram.core.domain.repository.NotificationRepository
import dev.kyralabs.pingogram.core.domain.repository.PushTokenSource
import dev.kyralabs.pingogram.core.tdlib.AccountSlot
import dev.kyralabs.pingogram.core.tdlib.AuthState
import dev.kyralabs.pingogram.core.tdlib.ConnectionState
import dev.kyralabs.pingogram.core.tdlib.TdError
import dev.kyralabs.pingogram.core.tdlib.TdResult
import dev.kyralabs.pingogram.core.testing.FakeTdlibClient
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.drinkless.tdlib.TdApi
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.util.Optional
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalCoroutinesApi::class)
class TdlibPushRepositoryTest {
    private val client = FakeTdlibClient()
    private val tokenSource = FakePushTokenSource()
    private val notifications = FakeNotificationRepository()

    /** The device's signed-in accounts' users by slot; this account is slot 0. */
    private val signedIn = MutableStateFlow<Map<Int, Long>>(emptyMap())

    private fun TestScope.repository(source: PushTokenSource? = tokenSource) =
        TdlibPushRepository(
            client,
            backgroundScope,
            notifications,
            Optional.ofNullable(source),
            AccountSlot.First,
            { signedIn },
        )

    private fun registered(): List<Pair<String, Boolean>> =
        client.sentOf<TdApi.RegisterDevice>().map { function ->
            val token = function.deviceToken as TdApi.DeviceTokenFirebaseCloudMessaging
            assertEquals(0, function.otherUserIds.size)
            token.token to token.encrypt
        }

    private fun registerAnswers(vararg results: TdResult<TdApi.PushReceiverId>) {
        val queue = ArrayDeque(results.toList())
        client.on(TdApi.RegisterDevice::class) {
            queue.removeFirstOrNull() ?: TdResult.Success(TdApi.PushReceiverId(1))
        }
    }

    @Test
    fun `without a push service nothing is registered or deleted`() =
        runTest {
            registerAnswers()
            val repository = repository(source = null)

            repository.start()
            repository.onNewToken("token")
            client.authState.value = AuthState.Ready
            runCurrent()
            client.authState.value = AuthState.LoggingOut
            runCurrent()

            assertEquals(emptyList<Pair<String, Boolean>>(), registered())
            assertEquals(0, tokenSource.tokenRequests)
        }

    @Test
    fun `registers the push service's token, encrypted, once logged in`() =
        runTest {
            registerAnswers()
            tokenSource.current = "token-1"
            repository().start()
            runCurrent()
            assertEquals(emptyList<Pair<String, Boolean>>(), registered())
            assertEquals(0, tokenSource.tokenRequests)

            client.authState.value = AuthState.Ready
            runCurrent()

            assertEquals(listOf("token-1" to true), registered())
        }

    @Test
    fun `a new token is registered at once while logged in`() =
        runTest {
            registerAnswers()
            tokenSource.current = "token-1"
            val repository = repository()
            repository.start()
            client.authState.value = AuthState.Ready
            runCurrent()

            repository.onNewToken("token-2")
            runCurrent()

            assertEquals(listOf("token-1" to true, "token-2" to true), registered())
        }

    @Test
    fun `a token announced while logged out waits for the login`() =
        runTest {
            registerAnswers()
            tokenSource.current = null
            val repository = repository()
            repository.start()
            client.authState.value = AuthState.WaitPhoneNumber
            repository.onNewToken("token-2")
            runCurrent()
            assertEquals(emptyList<Pair<String, Boolean>>(), registered())

            client.authState.value = AuthState.Ready
            runCurrent()

            assertEquals(listOf("token-2" to true), registered())
        }

    @Test
    fun `logging out deletes the token, and the next login registers the new one`() =
        runTest {
            registerAnswers()
            tokenSource.current = "token-1"
            repository().start()
            client.authState.value = AuthState.Ready
            runCurrent()

            client.authState.value = AuthState.LoggingOut
            runCurrent()
            assertEquals(1, tokenSource.deletions)

            tokenSource.current = "token-2"
            client.authState.value = AuthState.WaitPhoneNumber
            runCurrent()
            client.authState.value = AuthState.Ready
            runCurrent()

            assertEquals(1, tokenSource.deletions)
            assertEquals(listOf("token-1" to true, "token-2" to true), registered())
        }

    @Test
    fun `a start while logged out deletes nothing`() =
        runTest {
            repository().start()
            client.authState.value = AuthState.WaitPhoneNumber
            runCurrent()
            client.authState.value = AuthState.Closed
            runCurrent()

            assertEquals(0, tokenSource.deletions)
        }

    @Test
    fun `starting twice follows the login once`() =
        runTest {
            registerAnswers()
            tokenSource.current = "token-1"
            val repository = repository()
            repository.start()
            repository.start()
            client.authState.value = AuthState.Ready
            runCurrent()

            assertEquals(1, registered().size)
        }

    @Test
    fun `a flood wait is waited out, then the token is registered again`() =
        runTest {
            registerAnswers(TdResult.Failure(TdError(429, "Too Many Requests: retry after 30")))
            tokenSource.current = "token-1"
            repository().start()
            client.authState.value = AuthState.Ready
            runCurrent()
            assertEquals(1, registered().size)

            advanceTimeBy(29.seconds)
            runCurrent()
            assertEquals(1, registered().size)
            advanceTimeBy(2.seconds)
            runCurrent()

            assertEquals(2, registered().size)
        }

    @Test
    fun `a logout stops waiting out a flood wait`() =
        runTest {
            registerAnswers(TdResult.Failure(TdError(429, "Too Many Requests: retry after 30")))
            tokenSource.current = "token-1"
            repository().start()
            client.authState.value = AuthState.Ready
            runCurrent()

            client.authState.value = AuthState.LoggingOut
            advanceTimeBy(60.seconds)
            runCurrent()

            assertEquals(1, registered().size)
        }

    @Test
    fun `other failures are not retried`() =
        runTest {
            registerAnswers(TdResult.Failure(TdError(400, "DEVICE_TOKEN_INVALID")))
            tokenSource.current = "token-1"
            repository().start()
            client.authState.value = AuthState.Ready
            runCurrent()
            advanceTimeBy(3600.seconds)

            assertEquals(1, registered().size)
        }

    @Test
    fun `a push goes to TDLib and waits for held-back notifications`() =
        runTest {
            client.on(TdApi.ProcessPushNotification::class, TdResult.Success(TdApi.Ok()))
            notifications.pending.value = true
            val repository = repository()

            val result = async { repository.processPush(mapOf("p" to "abc"), 1_000, null) }
            runCurrent()
            assertEquals(
                listOf("""{"p":"abc","google.sent_time":1000}"""),
                client.sentOf<TdApi.ProcessPushNotification>().map { it.payload },
            )
            assertFalse(result.isCompleted)

            notifications.pending.value = false
            runCurrent()

            assertEquals(Outcome.Success(Unit), result.await())
        }

    @Test
    fun `a push TDLib cannot read without connecting waits for the connection`() =
        runTest {
            client.on(TdApi.ProcessPushNotification::class, TdResult.Failure(TdError(406, "")))
            val repository = repository()

            val result = async { repository.processPush(emptyMap(), 0, null) }
            runCurrent()
            assertFalse(result.isCompleted)

            client.connectionState.value = ConnectionState.Ready
            runCurrent()

            assertEquals(Outcome.Failure(DomainError.Silent), result.await())
        }

    @Test
    fun `a push returns within the time a push service gives, whatever TDLib does`() =
        runTest {
            val never = CompletableDeferred<TdResult<TdApi.Ok>>()
            client.on(TdApi.ProcessPushNotification::class) { never.await() }
            val repository = repository()

            val result = async { repository.processPush(emptyMap(), 0, null) }
            advanceTimeBy(TdlibPushRepository.PUSH_TIMEOUT + 1.seconds)

            assertTrue(result.isCompleted)
            assertEquals(Outcome.Failure(DomainError.Network), result.await())
        }

    @Test
    fun `waiting after a push is bounded too`() =
        runTest {
            client.on(TdApi.ProcessPushNotification::class, TdResult.Success(TdApi.Ok()))
            notifications.pending.value = true
            val repository = repository()

            val result = async { repository.processPush(emptyMap(), 0, null) }
            advanceTimeBy(TdlibPushRepository.SETTLE_TIMEOUT + 1.seconds)

            assertTrue(result.isCompleted)
            assertEquals(Outcome.Success(Unit), result.await())
        }

    private class FakePushTokenSource : PushTokenSource {
        var current: String? = null
        var tokenRequests = 0
        var deletions = 0

        override suspend fun token(): String? {
            tokenRequests++
            return current
        }

        override suspend fun deleteToken() {
            deletions++
        }
    }

    private class FakeNotificationRepository : NotificationRepository {
        val pending = MutableStateFlow(false)

        override val notifications: Flow<ActiveNotifications> = emptyFlow()
        override val hasPendingNotifications: Flow<Boolean> = pending

        override suspend fun reply(
            chatId: Long,
            text: String,
            replyToMessageId: Long?,
        ): Outcome<Unit> = error("not used")

        override suspend fun markAsRead(
            chatId: Long,
            messageIds: List<Long>,
        ): Outcome<Unit> = error("not used")

        override suspend fun dismiss(
            groupId: Int,
            maxNotificationId: Int,
        ): Outcome<Unit> = error("not used")
    }

    // Several accounts (docs/adr/0031-multiple-accounts.md)

    @Test
    fun `the registration names the other signed-in accounts' users, again as they change, and keeps its id`() =
        runTest {
            client.on(TdApi.RegisterDevice::class) { TdResult.Success(TdApi.PushReceiverId(77)) }
            tokenSource.current = "token"
            signedIn.value = mapOf(0 to 1L, 1 to 2L)
            val repository = repository().apply { start() }
            client.authState.value = AuthState.Ready
            runCurrent()

            signedIn.value = mapOf(0 to 1L, 1 to 2L, 2 to 3L)
            runCurrent()

            assertEquals(
                listOf(listOf(2L), listOf(2L, 3L)),
                client.sentOf<TdApi.RegisterDevice>().map { it.otherUserIds.toList() },
            )
            assertEquals(77L, repository.receiverId.value)
        }

    @Test
    fun `logging out while another account is signed in keeps the app's token`() =
        runTest {
            registerAnswers()
            tokenSource.current = "token"
            signedIn.value = mapOf(0 to 1L, 1 to 2L)
            val repository = repository().apply { start() }
            client.authState.value = AuthState.Ready
            runCurrent()

            signedIn.value = mapOf(1 to 2L)
            client.authState.value = AuthState.LoggingOut
            runCurrent()

            assertEquals(0, tokenSource.deletions)
            assertNull(repository.receiverId.value)
        }

    @Test
    fun `a UnifiedPush endpoint is registered as Web Push, without a push service and without other accounts`() =
        runTest {
            registerAnswers()
            signedIn.value = mapOf(0 to 1L, 1 to 2L)
            val repository = repository(source = null)

            val outcome = repository.registerWebPush("https://ntfy.sh/up1", "public", "secret")

            assertEquals(Outcome.Success(Unit), outcome)
            val function = client.sentOf<TdApi.RegisterDevice>().single()
            val token = function.deviceToken as TdApi.DeviceTokenWebPush
            assertEquals(
                listOf("https://ntfy.sh/up1", "public", "secret"),
                listOf(token.endpoint, token.p256dhBase64url, token.authBase64url),
            )
            assertEquals(0, function.otherUserIds.size)
        }

    @Test
    fun `unregistering Web Push sends an empty endpoint, and a flood wait is waited out`() =
        runTest {
            registerAnswers(TdResult.Failure(TdError(429, "Too Many Requests: retry after 30")))
            val repository = repository(source = null)

            val outcome = async { repository.unregisterWebPush() }
            runCurrent()
            assertEquals(1, client.sentOf<TdApi.RegisterDevice>().size)
            advanceTimeBy(31.seconds)
            runCurrent()

            assertEquals(Outcome.Success(Unit), outcome.await())
            val tokens = client.sentOf<TdApi.RegisterDevice>().map { it.deviceToken as TdApi.DeviceTokenWebPush }
            assertEquals(listOf("", ""), tokens.map { it.endpoint })
        }

    @Test
    fun `a refused Web Push registration fails without retrying`() =
        runTest {
            registerAnswers(TdResult.Failure(TdError(400, "WEBPUSH_TOKEN_INVALID")))

            val outcome = repository(source = null).registerWebPush("https://ntfy.sh/up1", "public", "secret")

            assertTrue(outcome is Outcome.Failure)
            assertEquals(1, client.sentOf<TdApi.RegisterDevice>().size)
        }

    @Test
    fun `catching up after a wake-up waits for the connection and held-back notifications, within its time`() =
        runTest {
            val repository = repository(source = null)
            notifications.pending.value = true

            val caughtUp = async { repository.catchUp(8.seconds) }
            runCurrent()
            client.connectionState.value = ConnectionState.Ready
            notifications.pending.value = false
            runCurrent()
            assertTrue(caughtUp.await())

            notifications.pending.value = true
            val late = async { repository.catchUp(8.seconds) }
            advanceTimeBy(9.seconds)
            assertFalse(late.await())
        }

    @Test
    fun `the receiver id of a push comes from TDLib`() =
        runTest {
            client.on(TdApi.GetPushReceiverId::class) { TdResult.Success(TdApi.PushReceiverId(5)) }

            assertEquals(5L, repository().receiverIdOf(mapOf("p" to "x")))
        }
}
