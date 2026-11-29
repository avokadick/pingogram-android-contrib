package dev.kyralabs.pingogram.push

import android.content.Intent
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.common.result.map
import dev.kyralabs.pingogram.core.domain.model.UnifiedPushRegistration
import dev.kyralabs.pingogram.core.domain.repository.UnifiedPushRepository
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_MESSAGE_ACK
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_REGISTER
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_UNREGISTER
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_ID
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_MESSAGE
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_TOKEN
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.first
import java.security.SecureRandom
import java.util.Base64
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pingogram's own client of the UnifiedPush protocol (`docs/adr/0043-unifiedpush-for-foss.md`, no connector library):
 * registers each account slot with the distributor the user chose under a random connection token, keeps the endpoint
 * it answers ([UnifiedPushRepository]), acknowledges what the protocol asks, and turns its broadcasts into
 * [events], reaching the distributor through [DistributorChannel]. A broadcast naming a token Pingogram did not
 * issue is ignored, as the protocol says: the receiver is exported, so anyone could send one.
 */
@Singleton
class UnifiedPushClient
    @Inject
    internal constructor(
        private val repository: UnifiedPushRepository,
        private val channel: DistributorChannel,
    ) {
        private val random = SecureRandom()

        private val mutableEvents = MutableSharedFlow<UnifiedPushEvent>(extraBufferCapacity = EVENT_BUFFER)
        val events: SharedFlow<UnifiedPushEvent> = mutableEvents.asSharedFlow()

        /** Slots whose registration was retried after the distributor's `INTERNAL_ERROR`, once each per process. */
        private val retried: MutableSet<Int> = ConcurrentHashMap.newKeySet()

        /**
         * Registers [slot] with the chosen distributor, under the token it already has, or a new token and Web Push
         * secret. The endpoint comes later, in the distributor's answer ([handle]). Fails with `DomainError.NotFound`
         * while no distributor is chosen or the chosen one is no longer installed.
         */
        suspend fun register(slot: Int): Outcome<Unit> {
            val distributor =
                repository.distributor.first()?.takeIf { it in channel.installed() }
                    ?: return Outcome.Failure(DomainError.NotFound)
            return registrationOf(slot).map { registration ->
                channel.send(
                    distributor,
                    ACTION_REGISTER,
                    mapOf(EXTRA_TOKEN to registration.token, EXTRA_MESSAGE to "Pingogram, account ${slot + 1}"),
                    identify = true,
                )
            }
        }

        /** The installed distributor apps' package names, Pingogram's own left out. */
        fun distributors(): List<String> = channel.installed()

        /** [slot]'s registration, or a new token and Web Push secret, saved before they are sent. */
        private suspend fun registrationOf(slot: Int): Outcome<UnifiedPushRegistration> {
            repository.registrations.first()[slot]?.let { return Outcome.Success(it) }
            val registration = UnifiedPushRegistration(UUID.randomUUID().toString(), newAuthSecret())
            return repository.setRegistration(slot, registration).map { registration }
        }

        /** Ends [slot]'s registration: tells the distributor and forgets the token at once, as the protocol asks. */
        suspend fun unregister(slot: Int) {
            val registration = repository.registrations.first()[slot] ?: return
            repository.distributor.first()?.let { distributor ->
                channel.send(distributor, ACTION_UNREGISTER, mapOf(EXTRA_TOKEN to registration.token), identify = true)
            }
            repository.setRegistration(slot, null)
        }

        /** Handles a distributor's broadcast; one that breaks the protocol or names an unknown token does nothing. */
        suspend fun handle(intent: Intent) {
            val event = DistributorEvent.of(intent) ?: return
            val (slot, registration) =
                repository.registrations
                    .first()
                    .entries
                    .firstOrNull { it.value.token == event.token } ?: return
            when (event) {
                is DistributorEvent.NewEndpoint -> {
                    repository.setRegistration(slot, registration.copy(endpoint = event.endpoint))
                    acknowledge(event.token, event.id)
                }

                is DistributorEvent.Message -> {
                    acknowledge(event.token, event.id)
                    mutableEvents.emit(UnifiedPushEvent.Push(slot))
                }

                is DistributorEvent.Unregistered -> {
                    onUnregistered(slot, event.useDistributor)
                }

                // An answer already given stands; otherwise the token must not be used again.
                is DistributorEvent.RegistrationFailed -> {
                    if (registration.endpoint == null) onRefused(slot, event.reason)
                }

                // Pushes resume by themselves once the distributor's server is back.
                is DistributorEvent.TempUnavailable -> {}
            }
        }

        private suspend fun onUnregistered(
            slot: Int,
            useDistributor: String?,
        ) {
            repository.setRegistration(slot, null)
            if (useDistributor != null && useDistributor in channel.installed()) {
                repository.setDistributor(useDistributor)
                if (register(slot) is Outcome.Success) return
            }
            mutableEvents.emit(UnifiedPushEvent.Lost(slot, reason = null))
        }

        private suspend fun onRefused(
            slot: Int,
            reason: String?,
        ) {
            repository.setRegistration(slot, null)
            if (reason == REASON_INTERNAL_ERROR && retried.add(slot) && register(slot) is Outcome.Success) return
            mutableEvents.emit(UnifiedPushEvent.Lost(slot, reason))
        }

        private suspend fun acknowledge(
            token: String,
            id: String?,
        ) {
            id ?: return
            val distributor = repository.distributor.first() ?: return
            channel.send(distributor, ACTION_MESSAGE_ACK, mapOf(EXTRA_TOKEN to token, EXTRA_ID to id), identify = false)
        }

        private fun newAuthSecret(): String =
            Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(AUTH_SECRET_BYTES).also(random::nextBytes))

        private companion object {
            const val AUTH_SECRET_BYTES = 16
            const val EVENT_BUFFER = 16
            const val REASON_INTERNAL_ERROR = "INTERNAL_ERROR"
        }
    }
