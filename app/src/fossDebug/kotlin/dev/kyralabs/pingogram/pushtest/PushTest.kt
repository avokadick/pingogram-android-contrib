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
import dev.kyralabs.pingogram.core.tdlib.AuthState
import dev.kyralabs.pingogram.core.tdlib.TdError
import dev.kyralabs.pingogram.core.tdlib.TdResult
import dev.kyralabs.pingogram.core.tdlib.TdlibClient
import dev.kyralabs.pingogram.push.UnifiedPushClient
import dev.kyralabs.pingogram.push.UnifiedPushEvent
import dev.kyralabs.pingogram.push.WebPushDecryption
import dev.kyralabs.pingogram.push.WebPushKeys
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.drinkless.tdlib.TdApi
import org.json.JSONException
import org.json.JSONObject
import java.net.URI
import java.security.GeneralSecurityException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

/**
 * The UnifiedPush spike (debug builds only, `docs/adr/0043-unifiedpush-for-foss.md`). It registers the first account
 * once per process with the chosen distributor, then gives Telegram its endpoint and Web Push key
 * (`deviceTokenWebPush`) once the account's client is signed in. It decrypts each push (RFC 8291) and hands it to
 * TDLib (`processPushNotification`). It records each step, never a push's content, so a phone test shows where the path
 * breaks; the records survive the process, which a push may have started.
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
            val registration: String = "none",
            val step: String = "",
            val lastPush: String = "none",
        )

        private val records = context.getSharedPreferences("push_test", Context.MODE_PRIVATE)
        private val installed = MutableStateFlow(client.distributors())
        private val step = MutableStateFlow(records.getString(STEP, null) ?: "Not registered")
        private val lastPush = MutableStateFlow(records.getString(LAST_PUSH, null) ?: "none")

        val state: StateFlow<State> =
            combine(installed, repository.distributor, repository.registrations, step, lastPush) {
                distributors,
                distributor,
                registrations,
                step,
                lastPush,
                ->
                State(distributors, distributor, describe(registrations[SLOT]), step, lastPush)
            }.catch { emit(State(step = "Settings unreadable: ${it.message}")) }
                .stateIn(scope, SharingStarted.Eagerly, State())

        init {
            // Once per process: the registration the distributor and Telegram already have, sent again.
            scope.launch {
                if (client.register(SLOT) is Outcome.Success) {
                    (repository.currentRegistrations() as? Outcome.Success)?.value?.get(SLOT)?.let { registration ->
                        if (registration.endpoint != null) registerWithTelegram(registration)
                    }
                }
            }
        }

        fun refresh() {
            installed.value = client.distributors()
        }

        /** The tester picked [distributor]: registers with it, unregistering a registration with another first. */
        fun register(distributor: String) {
            scope.launch {
                repository.setDistributor(distributor)
                record(STEP, step, "Waiting for the distributor's endpoint…")
                when (val outcome = client.register(SLOT)) {
                    is Outcome.Success -> {}

                    is Outcome.Failure -> {
                        record(STEP, step, "Not registered: ${outcome.error}")
                    }
                }
            }
        }

        /** Handles a distributor's broadcast, within the receiver's time. */
        suspend fun handle(intent: Intent) {
            when (val event = client.handle(intent)) {
                is UnifiedPushEvent.Endpoint -> {
                    registerWithTelegram(event.registration)
                }

                is UnifiedPushEvent.Push -> {
                    onPush(event.body)
                }

                is UnifiedPushEvent.Lost -> {
                    record(STEP, step, "Distributor ended it: ${event.reason ?: "unregistered"}")
                }

                null -> {}
            }
        }

        private suspend fun registerWithTelegram(registration: UnifiedPushRegistration) {
            val endpoint = registration.endpoint ?: return
            val tdlib = signedInClient() ?: return record(STEP, step, NOT_READY)
            val token = TdApi.DeviceTokenWebPush(endpoint, registration.publicKey, registration.authSecret)
            val answer =
                when (val result = tdlib.send(TdApi.RegisterDevice(token, LongArray(0)))) {
                    is TdResult.Success -> "Telegram accepted the registration"
                    is TdResult.Failure -> refusal(result.error)
                }
            record(STEP, step, answer)
        }

        private suspend fun onPush(body: ByteArray) {
            val time =
                android.text.format.DateFormat
                    .format("HH:mm:ss", System.currentTimeMillis())
            val registration = (repository.currentRegistrations() as? Outcome.Success)?.value?.get(SLOT)
            val status =
                when (val result = registration?.let { decrypt(body, it) }) {
                    null -> {
                        "$time: no registration to decrypt it with"
                    }

                    is WebPushDecryption.Result.Failed -> {
                        "$time: ${body.size} bytes, not decrypted: ${result.reason}; ${shapeOf(body)}"
                    }

                    is WebPushDecryption.Result.Decrypted -> {
                        val payload = String(result.plaintext, Charsets.UTF_8)
                        val decrypted = "$time: decrypted OK, ${result.plaintext.size} bytes, type ${typeOf(payload)}"
                        record(LAST_PUSH, lastPush, "$decrypted; handing it to TDLib…")
                        "$decrypted; ${process(payload)}"
                    }
                }
            record(LAST_PUSH, lastPush, status)
        }

        private fun decrypt(
            body: ByteArray,
            registration: UnifiedPushRegistration,
        ): WebPushDecryption.Result =
            try {
                WebPushDecryption.decrypt(
                    body = body,
                    privateKey = keys.privateKey(registration.privateKey),
                    publicKey = WebPushKeys.decodeBase64Url(registration.publicKey),
                    authSecret = WebPushKeys.decodeBase64Url(registration.authSecret),
                )
            } catch (error: GeneralSecurityException) {
                WebPushDecryption.Result.Failed("the key could not be unwrapped (${error.javaClass.simpleName})")
            }

        /** Hands a decrypted push to TDLib once the account is signed in, and says how it answered. */
        private suspend fun process(payload: String): String {
            val tdlib = signedInClient() ?: return NOT_READY
            return when (val processed = tdlib.send(TdApi.ProcessPushNotification(payload))) {
                is TdResult.Success -> "TDLib processed it"
                is TdResult.Failure -> refusal(processed.error)
            }
        }

        /**
         * The first account's client once it is signed in: a push may have just started the process, and TDLib answers
         * nothing before `setTdlibParameters` and authorization. Null after [READY_TIMEOUT].
         */
        private suspend fun signedInClient(): TdlibClient? {
            val tdlib = accounts.firstAccount.client
            return withTimeoutOrNull(READY_TIMEOUT) { tdlib.authState.first { it == AuthState.Ready } }?.let { tdlib }
        }

        private fun record(
            key: String,
            flow: MutableStateFlow<String>,
            value: String,
        ) {
            records.edit { putString(key, value) }
            flow.value = value
        }

        private companion object {
            const val SLOT = 0
            const val BYTE = 0xFF
            const val PERCENT = 100
            const val KEY_ID_LENGTH_AT = 20
            val PRINTABLE = 0x20..0x7E

            /** How much of a token the screen shows, enough to tell two apart in the distributor's list. */
            const val TOKEN_SHOWN = 4
            const val STEP = "step"
            const val LAST_PUSH = "last_push"
            val READY_TIMEOUT = 30.seconds
            const val NOT_READY = "TDLib (on the phone) was not signed in within 30 s"

            /** Telegram's errors are upper-case codes (`PUSH_TOKEN_INVALID`); TDLib's own are sentences. */
            val TELEGRAM_ERROR = Regex("[A-Z][A-Z0-9_]*")

            fun refusal(error: TdError): String =
                if (TELEGRAM_ERROR.matches(error.message)) {
                    "Telegram refused it: ${error.code} ${error.message}"
                } else {
                    "TDLib (on the phone) refused it: ${error.code} ${error.message}"
                }

            /** The payload's kind, never its content: Telegram's `loc_key` (`MESSAGE_TEXT`), else its fields' names. */
            fun typeOf(payload: String): String =
                try {
                    val json = JSONObject(payload)
                    val data = json.optJSONObject("data") ?: json
                    data.optString("loc_key").ifEmpty { "without loc_key, fields ${data.keys().asSequence().toList()}" }
                } catch (_: JSONException) {
                    "not JSON"
                }

            /**
             * What a push that is not `aes128gcm` looks like, never what it says: whether it starts like JSON, base64
             * text or binary, how much of it is printable, and its header's would-be key id length.
             */
            fun shapeOf(body: ByteArray): String {
                val first = body.firstOrNull()?.toInt()?.and(BYTE) ?: return "empty"
                val printable = body.count { (it.toInt() and BYTE) in PRINTABLE } * PERCENT / body.size
                val start =
                    when {
                        first == '{'.code -> "starts like JSON"

                        first.toChar().let {
                            it.isLetterOrDigit() || it == '-' || it == '_'
                        } -> "starts like base64 text"

                        else -> "starts with a binary byte"
                    }
                val keyIdLength = body.getOrNull(KEY_ID_LENGTH_AT)?.toInt()?.and(BYTE)
                return "$start, $printable% printable, byte 20 (aes128gcm's key id length) = $keyIdLength"
            }

            fun describe(registration: UnifiedPushRegistration?): String =
                registration?.let {
                    val host =
                        it.endpoint?.let { endpoint -> runCatching { URI(endpoint).host }.getOrNull() }
                            ?: "no endpoint yet"
                    "token ${it.token.take(TOKEN_SHOWN)}…, with ${it.distributor}, endpoint $host"
                } ?: "none"
        }
    }
