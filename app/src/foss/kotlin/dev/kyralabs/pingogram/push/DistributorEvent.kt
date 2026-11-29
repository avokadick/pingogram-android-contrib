package dev.kyralabs.pingogram.push

import android.content.Intent
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_MESSAGE
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_NEW_ENDPOINT
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_REGISTRATION_FAILED
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_TEMP_UNAVAILABLE
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_UNREGISTERED
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_BYTES_MESSAGE
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_ENDPOINT
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_ID
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_REASON
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_TOKEN
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_USE_DISTRIBUTOR
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.MAX_ENDPOINT_BYTES
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.MAX_ID_BYTES
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.MAX_MESSAGE_BYTES
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.MAX_TOKEN_BYTES

/**
 * A broadcast from the distributor app, read from its intent ([of]). Each names the registration by its connection
 * [token]; the protocol's message id ([id]), where given, must be acknowledged. A broadcast that breaks the protocol
 * (a missing or oversized extra) is no event: the protocol says to ignore it.
 */
internal sealed interface DistributorEvent {
    val token: String

    /** The distributor's endpoint for the registration, where Telegram sends its pushes. */
    data class NewEndpoint(
        override val token: String,
        val endpoint: String,
        val id: String?,
    ) : DistributorEvent

    /** A push arrived. Its bytes are not read: for Pingogram every push only means "connect" (ADR 0043). */
    data class Message(
        override val token: String,
        val id: String?,
    ) : DistributorEvent

    /** The registration ended; the distributor may name another to register with instead. */
    data class Unregistered(
        override val token: String,
        val useDistributor: String?,
    ) : DistributorEvent

    /** The registration was refused, for a [reason] such as `NETWORK` or `ACTION_REQUIRED` where given. */
    data class RegistrationFailed(
        override val token: String,
        val reason: String?,
    ) : DistributorEvent

    /** The distributor's server is unavailable for a while; pushes resume by themselves. */
    data class TempUnavailable(
        override val token: String,
    ) : DistributorEvent

    companion object {
        /** The event [intent] carries, or null when it is none of the protocol's or breaks it. */
        fun of(intent: Intent): DistributorEvent? {
            val token = intent.string(EXTRA_TOKEN, MAX_TOKEN_BYTES)
            val id = intent.string(EXTRA_ID, MAX_ID_BYTES)
            val valid = token != null && (id != null || !intent.hasExtra(EXTRA_ID))
            return if (valid) event(intent, requireNotNull(token), id) else null
        }

        private fun event(
            intent: Intent,
            token: String,
            id: String?,
        ): DistributorEvent? =
            when (intent.action) {
                ACTION_NEW_ENDPOINT -> {
                    intent.string(EXTRA_ENDPOINT, MAX_ENDPOINT_BYTES)?.let { NewEndpoint(token, it, id) }
                }

                ACTION_MESSAGE -> {
                    intent
                        .getByteArrayExtra(EXTRA_BYTES_MESSAGE)
                        ?.takeIf { it.size in 1..MAX_MESSAGE_BYTES }
                        ?.let { Message(token, id) }
                }

                ACTION_UNREGISTERED -> {
                    Unregistered(token, intent.getStringExtra(EXTRA_USE_DISTRIBUTOR))
                }

                ACTION_REGISTRATION_FAILED -> {
                    RegistrationFailed(token, intent.getStringExtra(EXTRA_REASON))
                }

                ACTION_TEMP_UNAVAILABLE -> {
                    TempUnavailable(token)
                }

                else -> {
                    null
                }
            }

        private fun Intent.string(
            name: String,
            maxBytes: Int,
        ): String? = getStringExtra(name)?.takeIf { it.isNotEmpty() && it.toByteArray().size <= maxBytes }
    }
}
