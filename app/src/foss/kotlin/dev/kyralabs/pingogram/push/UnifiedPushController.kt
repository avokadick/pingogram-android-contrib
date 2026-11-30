package dev.kyralabs.pingogram.push

import android.content.Intent
import dev.kyralabs.pingogram.core.common.ApplicationScope
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.AuthStep
import dev.kyralabs.pingogram.core.domain.repository.AccountGraphs
import dev.kyralabs.pingogram.core.domain.repository.PushRepository
import dev.kyralabs.pingogram.core.domain.repository.UnifiedPushRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps each account's UnifiedPush registration as the switch and the accounts say (`foss`,
 * `docs/adr/0043-unifiedpush-for-foss.md`, points 3 and 4):
 *
 * - While the switch is on, every signed-in account registers with the distributor ([UnifiedPushClient.register],
 *   once per process), and the endpoint the distributor answers goes to that account's Telegram registration
 *   ([PushRepository.registerWebPush]) as its broadcast arrives ([onBroadcast]).
 * - When the switch turns off, every account's registration ends, at the distributor and at Telegram; so does an
 *   account's own when it signs out. An off switch registers nothing, also at the next start: only the user turning it
 *   on again does, as after the distributor ended a registration ([UnifiedPushEvent.Lost]).
 *
 * Started once per process ([start]), on the application scope.
 */
@Singleton
class UnifiedPushController internal constructor(
    private val settings: UnifiedPushRepository,
    private val client: UnifiedPushClient,
    /** Each account's login on the device by slot ([Login]), then every change. */
    private val logins: Flow<Map<Int, Login>>,
    /** The push repository of the account in a slot; null when it is not on the device. */
    private val push: (slot: Int) -> PushRepository?,
    private val scope: CoroutineScope,
) {
    @Inject
    internal constructor(
        settings: UnifiedPushRepository,
        client: UnifiedPushClient,
        graphs: AccountGraphs,
        @ApplicationScope scope: CoroutineScope,
    ) : this(
        settings = settings,
        client = client,
        logins = graphs.logins(),
        push = { slot -> graphs.repositories(slot)?.pushRepository() },
        scope = scope,
    )

    private val started = AtomicBoolean(false)

    /** Follows the switch and the accounts; returns at once, and only the first call does anything. */
    fun start() {
        if (!started.compareAndSet(false, true)) return
        scope.launch {
            combine(settings.enabled, logins) { on, logins -> if (on) logins else null }
                .distinctUntilChanged()
                .collect { logins ->
                    if (logins == null) {
                        endAll()
                    } else {
                        logins.forEach { (slot, login) -> follow(slot, login) }
                    }
                }
        }
    }

    /**
     * Handles a distributor's broadcast ([UnifiedPushClient.handle]) and carries out what it means for the account:
     * a new endpoint is registered with Telegram, a lost registration unregistered there. Returns the event, for the
     * caller to wake the account for a push or tell the user of a lost registration; null for none.
     */
    suspend fun onBroadcast(intent: Intent): UnifiedPushEvent? {
        val event = client.handle(intent) ?: return null
        when (event) {
            is UnifiedPushEvent.Endpoint -> {
                val registration = event.registration
                registration.endpoint?.let { endpoint ->
                    push(event.slot)?.registerWebPush(endpoint, registration.publicKey, registration.authSecret)
                }
            }

            is UnifiedPushEvent.Lost -> {
                push(event.slot)?.unregisterWebPush()
            }

            is UnifiedPushEvent.Push -> {}
        }
        return event
    }

    /** While the switch is on: registers a signed-in account, ends a signed-out one's registration. */
    private suspend fun follow(
        slot: Int,
        login: Login,
    ) {
        when (login) {
            Login.SignedIn -> {
                client.register(slot)
            }

            Login.SignedOut -> {
                if (slot in kept()) end(slot)
            }

            // Its TDLib is still opening its database: neither signed in nor out yet.
            Login.Starting -> {}
        }
    }

    private suspend fun kept(): Set<Int> = (settings.currentRegistrations() as? Outcome.Success)?.value?.keys.orEmpty()

    /** Ends [slot]'s registration at its distributor and at Telegram. */
    private suspend fun end(slot: Int) {
        client.unregister(slot)
        push(slot)?.unregisterWebPush()
    }

    /** Ends every registration kept, whichever account it is for: the switch is off. */
    private suspend fun endAll() {
        kept().forEach { end(it) }
    }

    /** Where an account's login is, as far as its registration goes. */
    enum class Login {
        Starting,
        SignedIn,
        SignedOut,
    }
}

/** Each account's login by slot, as its TDLib reports it. */
@OptIn(ExperimentalCoroutinesApi::class)
private fun AccountGraphs.logins(): Flow<Map<Int, UnifiedPushController.Login>> =
    accounts.flatMapLatest { graphs ->
        if (graphs.isEmpty()) {
            flowOf(emptyMap())
        } else {
            combine(
                graphs.map { graph ->
                    graph.repositories
                        .authRepository()
                        .authStep
                        .map { step -> graph.slot to step.toLogin() }
                },
            ) { logins -> logins.toMap() }
        }
    }

private fun AuthStep.toLogin(): UnifiedPushController.Login =
    when (this) {
        AuthStep.Initializing -> UnifiedPushController.Login.Starting
        AuthStep.Ready -> UnifiedPushController.Login.SignedIn
        else -> UnifiedPushController.Login.SignedOut
    }
