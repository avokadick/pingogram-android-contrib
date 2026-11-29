package dev.kyralabs.pingogram.push

import android.content.Intent
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.UnifiedPushRegistration
import dev.kyralabs.pingogram.core.domain.repository.UnifiedPushRepository
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_MESSAGE_ACK
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_REGISTER
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_UNREGISTER
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_ID
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_MESSAGE
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_TOKEN
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Pingogram's own client of the UnifiedPush protocol (`docs/adr/0043-unifiedpush-for-foss.md`, no connector library).
 * Each account slot keeps one registration ([UnifiedPushRepository]): the distributor, a random connection token, a Web
 * Push key and secret ([WebPushKeys]) and the endpoint. It is sent to the distributor once per process, and again
 * only when the distributor ends it; a new distributor first unregisters the old token. A broadcast naming a token
 * Pingogram did not issue is ignored, as the protocol says: the receiver is exported, so anyone could send one.
 */
@Singleton
class UnifiedPushClient
    @Inject
    internal constructor(
        private val repository: UnifiedPushRepository,
        private val channel: DistributorChannel,
        private val keys: WebPushKeys,
    ) {
        /** Registrations and their changes, one at a time: two callers must never both make a token. */
        private val mutex = Mutex()

        /** Slots registered with their distributor in this process; touched under [mutex]. */
        private val registered = mutableSetOf<Int>()

        /** Slots retried after the distributor's `INTERNAL_ERROR`, once each per process; touched under [mutex]. */
        private val retried = mutableSetOf<Int>()

        /** The installed distributor apps' package names, Pingogram's own left out. */
        fun distributors(): List<String> = channel.installed()

        /**
         * Registers [slot] with the chosen distributor, once per process: under the registration it has with that
         * distributor, or with a new token and key after unregistering one it has with another. The endpoint comes in
         * the distributor's answer ([handle]). Fails with `DomainError.NotFound` while no distributor is chosen or it
         * is no longer installed, and with the read error if the settings cannot be read, so no token is made then.
         */
        suspend fun register(slot: Int): Outcome<Unit> = mutex.withLock { registerLocked(slot) }

        /** Ends [slot]'s registration: tells its distributor and forgets it at once, as the protocol asks. */
        suspend fun unregister(slot: Int): Unit =
            mutex.withLock {
                val saved = (repository.currentRegistrations() as? Outcome.Success)?.value?.get(slot) ?: return@withLock
                forget(slot, saved)
            }

        /**
         * Handles a distributor's broadcast and says what it means for an account; one that breaks the protocol or
         * names an unknown token means nothing (null).
         */
        suspend fun handle(intent: Intent): UnifiedPushEvent? {
            val event = DistributorEvent.of(intent) ?: return null
            return mutex.withLock {
                val saved = (repository.currentRegistrations() as? Outcome.Success)?.value ?: return@withLock null
                val (slot, registration) =
                    saved.entries.firstOrNull { it.value.token == event.token }
                        ?: return@withLock null
                when (event) {
                    is DistributorEvent.NewEndpoint -> {
                        val updated = registration.copy(endpoint = event.endpoint)
                        repository.setRegistration(slot, updated)
                        channel.acknowledge(registration, event.id)
                        UnifiedPushEvent.Endpoint(slot, updated)
                    }

                    is DistributorEvent.Message -> {
                        channel.acknowledge(registration, event.id)
                        UnifiedPushEvent.Push(slot, event.body)
                    }

                    is DistributorEvent.Unregistered -> {
                        onUnregistered(slot, event.useDistributor)
                    }

                    // An answer already given stands; otherwise the token must not be used again.
                    is DistributorEvent.RegistrationFailed -> {
                        if (registration.endpoint == null) onRefused(slot, event.reason) else null
                    }

                    // Pushes resume by themselves once the distributor's server is back.
                    is DistributorEvent.TempUnavailable -> {
                        null
                    }
                }
            }
        }

        private suspend fun registerLocked(slot: Int): Outcome<Unit> =
            when (val state = stateOf(slot)) {
                is Outcome.Failure -> state
                is Outcome.Success -> registerWith(slot, distributor = state.value.first, saved = state.value.second)
            }

        /**
         * The chosen distributor, if it is installed, and [slot]'s registration; the read error if the settings cannot
         * be read, `DomainError.NotFound` without a distributor.
         */
        private suspend fun stateOf(slot: Int): Outcome<Pair<String, UnifiedPushRegistration?>> =
            when (val chosen = repository.currentDistributor()) {
                is Outcome.Failure -> {
                    chosen
                }

                is Outcome.Success -> {
                    when (val current = repository.currentRegistrations()) {
                        is Outcome.Failure -> {
                            current
                        }

                        is Outcome.Success -> {
                            chosen.value
                                ?.takeIf { it in channel.installed() }
                                ?.let { Outcome.Success(it to current.value[slot]) }
                                ?: Outcome.Failure(DomainError.NotFound)
                        }
                    }
                }
            }

        private suspend fun registerWith(
            slot: Int,
            distributor: String,
            saved: UnifiedPushRegistration?,
        ): Outcome<Unit> {
            if (saved?.distributor == distributor && slot in registered) return Outcome.Success(Unit)
            if (saved != null && saved.distributor != distributor) forget(slot, saved)
            val registration = saved?.takeIf { it.distributor == distributor } ?: keys.newRegistration(distributor)
            val stored =
                if (registration ===
                    saved
                ) {
                    Outcome.Success(Unit)
                } else {
                    repository.setRegistration(slot, registration)
                }
            if (stored is Outcome.Success) {
                channel.send(
                    distributor,
                    ACTION_REGISTER,
                    mapOf(EXTRA_TOKEN to registration.token, EXTRA_MESSAGE to "Pingogram, account ${slot + 1}"),
                    identify = true,
                )
                registered += slot
            }
            return stored
        }

        /** Unregisters [registration] at its own distributor and forgets it, under [mutex]. */
        private suspend fun forget(
            slot: Int,
            registration: UnifiedPushRegistration,
        ) {
            channel.send(
                registration.distributor,
                ACTION_UNREGISTER,
                mapOf(EXTRA_TOKEN to registration.token),
                identify = true,
            )
            repository.setRegistration(slot, null)
            registered -= slot
        }

        private suspend fun onUnregistered(
            slot: Int,
            useDistributor: String?,
        ): UnifiedPushEvent? {
            repository.setRegistration(slot, null)
            registered -= slot
            if (useDistributor != null && useDistributor in channel.installed()) {
                repository.setDistributor(useDistributor)
                if (registerLocked(slot) is Outcome.Success) return null
            }
            return UnifiedPushEvent.Lost(slot, reason = null)
        }

        private suspend fun onRefused(
            slot: Int,
            reason: String?,
        ): UnifiedPushEvent? {
            repository.setRegistration(slot, null)
            registered -= slot
            val retry = reason == REASON_INTERNAL_ERROR && retried.add(slot)
            if (retry && registerLocked(slot) is Outcome.Success) return null
            return UnifiedPushEvent.Lost(slot, reason)
        }

        private companion object {
            const val REASON_INTERNAL_ERROR = "INTERNAL_ERROR"
        }
    }

/** Acknowledges the message [id] of [registration], as the protocol asks for every id a distributor sends. */
private fun DistributorChannel.acknowledge(
    registration: UnifiedPushRegistration,
    id: String?,
) {
    id ?: return
    send(
        registration.distributor,
        ACTION_MESSAGE_ACK,
        mapOf(EXTRA_TOKEN to registration.token, EXTRA_ID to id),
        identify = false,
    )
}
