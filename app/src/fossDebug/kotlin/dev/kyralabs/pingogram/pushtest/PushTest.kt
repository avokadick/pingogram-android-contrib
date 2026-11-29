package dev.kyralabs.pingogram.pushtest

import android.content.Context
import android.content.Intent
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.kyralabs.pingogram.core.common.ApplicationScope
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.data.di.Accounts
import dev.kyralabs.pingogram.core.domain.model.UnifiedPushRegistration
import dev.kyralabs.pingogram.core.domain.repository.UnifiedPushRepository
import dev.kyralabs.pingogram.core.tdlib.TdResult
import dev.kyralabs.pingogram.push.UnifiedPushClient
import dev.kyralabs.pingogram.push.UnifiedPushEvent
import dev.kyralabs.pingogram.push.WebPushKeys
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.drinkless.tdlib.TdApi
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The UnifiedPush spike (debug builds only, `docs/adr/0043-unifiedpush-for-foss.md`): registers the first account with
 * the distributor the tester picks, then its endpoint and Web Push key with Telegram (`deviceTokenWebPush`), and
 * records each step and the last push received, so a phone test shows where the path breaks.
 */
@Singleton
class PushTest
    @Inject
    internal constructor(
        @ApplicationContext context: Context,
        private val client: UnifiedPushClient,
        private val repository: UnifiedPushRepository,
        private val keys: WebPushKeys,
        private val accounts: Accounts,
        @param:ApplicationScope private val scope: CoroutineScope,
    ) {
        /** What the screen shows. */
        data class State(
            val distributors: List<String> = emptyList(),
            val distributor: String? = null,
            val endpointHost: String? = null,
            val step: String = "Not registered",
            val lastPush: Long? = null,
        )

        private val preferences = context.getSharedPreferences("push_test", Context.MODE_PRIVATE)
        private val installed = MutableStateFlow(client.distributors())
        private val step = MutableStateFlow("Not registered")
        private val lastPush = MutableStateFlow(preferences.getLong(LAST_PUSH, 0L).takeIf { it > 0 })

        val state: StateFlow<State> =
            combine(installed, repository.distributor, repository.registrations, step, lastPush) {
                distributors,
                distributor,
                registrations,
                step,
                lastPush,
                ->
                State(distributors, distributor, registrations[SLOT]?.endpoint?.let(::hostOf), step, lastPush)
            }.stateIn(scope, SharingStarted.Eagerly, State())

        init {
            scope.launch {
                repository.registrations
                    .map { it[SLOT]?.takeIf { registration -> registration.endpoint != null } }
                    .distinctUntilChanged()
                    .filterNotNull()
                    .collect(::registerWithTelegram)
            }
            scope.launch {
                client.events.collect { event ->
                    when (event) {
                        is UnifiedPushEvent.Push -> {
                            val now = System.currentTimeMillis()
                            preferences.edit { putLong(LAST_PUSH, now) }
                            lastPush.value = now
                        }

                        is UnifiedPushEvent.Lost -> {
                            step.value =
                                "Distributor ended it: ${event.reason ?: "unregistered"}"
                        }
                    }
                }
            }
        }

        fun refresh() {
            installed.value = client.distributors()
        }

        fun register(distributor: String) {
            scope.launch {
                repository.setDistributor(distributor)
                step.value = "Waiting for the distributor's endpoint…"
                if (client.register(SLOT) is Outcome.Failure) step.value = "Distributor not installed"
            }
        }

        suspend fun handle(intent: Intent) = client.handle(intent)

        private suspend fun registerWithTelegram(registration: UnifiedPushRegistration) {
            val endpoint = registration.endpoint ?: return
            step.value = "Registering with Telegram…"
            val token = TdApi.DeviceTokenWebPush(endpoint, keys.publicKey(SLOT), registration.authSecret)
            step.value =
                when (val result = accounts.firstAccount.client.send(TdApi.RegisterDevice(token, LongArray(0)))) {
                    is TdResult.Success -> "Telegram accepted the registration"
                    is TdResult.Failure -> "Telegram refused it: ${result.error.code} ${result.error.message}"
                }
        }

        private fun hostOf(endpoint: String): String = runCatching { URI(endpoint).host }.getOrNull() ?: "?"

        private companion object {
            const val SLOT = 0
            const val LAST_PUSH = "last_push"
        }
    }
