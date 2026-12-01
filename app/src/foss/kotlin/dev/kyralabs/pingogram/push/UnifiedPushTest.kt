package dev.kyralabs.pingogram.push

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.common.time.WallClock
import dev.kyralabs.pingogram.core.domain.model.PushTestResult
import dev.kyralabs.pingogram.core.domain.model.UnifiedPushRegistration
import dev.kyralabs.pingogram.core.domain.repository.AccountGraphs
import dev.kyralabs.pingogram.core.domain.repository.UnifiedPushRepository
import dev.kyralabs.pingogram.core.domain.repository.UnifiedPushTester
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import java.security.PrivateKey
import java.security.SecureRandom
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

/**
 * The test push (owner, 2026-11-30): one Web Push to the active account's own address, encrypted with its own key as
 * Telegram encrypts its pushes (RFC 8291), posted to the push server ([PushServer]) and waited for until it comes back
 * through the distributor ([recognize]), within [WAIT]. Only when the user taps; it wakes no account.
 */
@Singleton
class UnifiedPushTest internal constructor(
    private val settings: UnifiedPushRepository,
    private val privateKey: (wrapped: String) -> PrivateKey?,
    private val server: PushServer,
    private val activeSlot: () -> Int,
    private val clock: WallClock,
    /** Ends an account slot's registration everywhere and makes a new one. */
    private val renew: suspend (slot: Int) -> Unit,
) : UnifiedPushTester {
    @Inject
    internal constructor(
        settings: UnifiedPushRepository,
        keys: WebPushKeys,
        server: HttpsPushServer,
        graphs: AccountGraphs,
        clock: WallClock,
        client: UnifiedPushClient,
    ) : this(
        settings = settings,
        privateKey = keys::privateKey,
        server = server,
        activeSlot = { graphs.activeSlot.value },
        clock = clock,
        renew = { slot ->
            client.unregister(slot)
            graphs.repositories(slot)?.pushRepository()?.unregisterWebPush()
            client.register(slot)
        },
    )

    private val random = SecureRandom()
    private val waiting = AtomicReference<Waiting?>(null)

    override suspend fun sendTest(): PushTestResult {
        val (slot, registration, endpoint) = target() ?: return PushTestResult.RegistrationGone
        val test = Waiting(slot, registration, ByteArray(MARK_BYTES).also(random::nextBytes))
        waiting.set(test)
        return try {
            withTimeoutOrNull(WAIT) {
                val body =
                    WebPushCrypto.encrypt(
                        plaintext = test.mark,
                        receiverKey = WebPushKeys.decodeBase64Url(registration.publicKey),
                        authSecret = WebPushKeys.decodeBase64Url(registration.authSecret),
                    )
                val answer = server.post(endpoint, body)
                if (answer != null && answer.code in ACCEPTED) {
                    test.arrived.await()
                    PushTestResult.Works
                } else {
                    answer.toResult()
                }
            } ?: PushTestResult.NotDelivering
        } finally {
            waiting.compareAndSet(test, null)
        }
    }

    override suspend fun setUpAgain() {
        renew(target()?.slot ?: activeSlot())
    }

    /**
     * Whether [push] is the test push now awaited: it decrypts with that account's key to the test's mark. Then the
     * test learns it arrived, and the push wakes no account. False for every other push, which is not decrypted.
     */
    fun recognize(push: UnifiedPushEvent.Push): Boolean {
        val test = waiting.get()?.takeIf { it.slot == push.slot } ?: return false
        val plaintext =
            privateKey(test.registration.privateKey)?.let { key ->
                WebPushCrypto.decrypt(
                    body = push.body,
                    privateKey = key,
                    publicKey = WebPushKeys.decodeBase64Url(test.registration.publicKey),
                    authSecret = WebPushKeys.decodeBase64Url(test.registration.authSecret),
                )
            }
        val isTest = plaintext?.contentEquals(test.mark) == true
        if (isTest) test.arrived.complete(Unit)
        return isTest
    }

    /** The active account's registration with an address, or else the first account's that has one. */
    private suspend fun target(): Target? {
        val targets =
            (settings.currentRegistrations() as? Outcome.Success)
                ?.value
                .orEmpty()
                .mapNotNull { (slot, registration) -> registration.endpoint?.let { Target(slot, registration, it) } }
        return targets.firstOrNull { it.slot == activeSlot() } ?: targets.minByOrNull { it.slot }
    }

    /** Where the test push goes: the account [slot], its [registration] and the [endpoint] the distributor gave. */
    private data class Target(
        val slot: Int,
        val registration: UnifiedPushRegistration,
        val endpoint: String,
    )

    private fun PushServer.Answer?.toResult(): PushTestResult =
        when {
            this == null -> PushTestResult.NotDelivering
            code == TOO_MANY_REQUESTS && DAILY_LIMIT in body -> PushTestResult.DailyLimit(resetsAt(retryAfter))
            code == NOT_FOUND || code == GONE -> PushTestResult.RegistrationGone
            else -> PushTestResult.NotDelivering
        }

    /** When the limit resets, from `Retry-After`: seconds from now, or an HTTP date (RFC 9110 §10.2.3). */
    private fun resetsAt(retryAfter: String?): Instant? {
        val value = retryAfter?.trim().orEmpty()
        return value.toLongOrNull()?.let { clock.now().plusSeconds(it) }
            ?: try {
                ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant()
            } catch (_: DateTimeParseException) {
                null
            }
    }

    /** The test push awaited: the account [slot] and [registration] it went to, its [mark], whether it [arrived]. */
    private class Waiting(
        val slot: Int,
        val registration: UnifiedPushRegistration,
        val mark: ByteArray,
    ) {
        val arrived = CompletableDeferred<Unit>()
    }

    internal companion object {
        /** How long the push has to come back once sent, the server's answer included. */
        val WAIT = 10.seconds

        private const val MARK_BYTES = 16
        private val ACCEPTED = 200..299
        private const val NOT_FOUND = 404
        private const val GONE = 410
        private const val TOO_MANY_REQUESTS = 429

        /** ntfy's error code for a used-up daily message quota, in its JSON error body. */
        private const val DAILY_LIMIT = "42908"
    }
}
