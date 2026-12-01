package dev.kyralabs.pingogram.push

import android.content.Intent
import dev.kyralabs.pingogram.core.domain.repository.AccountGraphs
import dev.kyralabs.pingogram.core.domain.repository.PushRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

/**
 * What a distributor's broadcast does (`docs/adr/0043-unifiedpush-for-foss.md`, point 2): a push wakes its account,
 * whose TDLib connects, fetches what is new and posts its notifications by itself, within the receiver's own time
 * ([RECEIVER_TIME]); what is still open then continues as expedited work ([UnifiedPushWakeWorker]), never as a wait in
 * the receiver. A lost registration tells the user ([UnifiedPushNotice]).
 */
@Singleton
class UnifiedPushWake internal constructor(
    private val broadcast: suspend (Intent) -> UnifiedPushEvent?,
    private val push: (slot: Int) -> PushRepository?,
    private val continueLater: (slot: Int) -> Unit,
    private val notice: (slot: Int) -> Unit,
    /** Whether a push is the test push the user is waiting for ([UnifiedPushTest.recognize]), which wakes nothing. */
    private val isTest: (UnifiedPushEvent.Push) -> Boolean = { false },
) {
    @Inject
    internal constructor(
        controller: UnifiedPushController,
        graphs: AccountGraphs,
        work: UnifiedPushWakeWork,
        notice: UnifiedPushNotice,
        test: UnifiedPushTest,
    ) : this(
        broadcast = controller::onBroadcast,
        push = { slot -> graphs.repositories(slot)?.pushRepository() },
        continueLater = work::enqueue,
        notice = notice::lost,
        isTest = test::recognize,
    )

    /** Handles a distributor's broadcast; returns once the account caught up, or its catching up was handed on. */
    suspend fun handle(intent: Intent) {
        when (val event = broadcast(intent)) {
            is UnifiedPushEvent.Push -> {
                if (isTest(event)) return
                val account = push(event.slot) ?: return
                if (!account.catchUp(RECEIVER_TIME)) continueLater(event.slot)
            }

            is UnifiedPushEvent.Lost -> {
                notice(event.slot)
            }

            is UnifiedPushEvent.Endpoint, null -> {}
        }
    }

    internal companion object {
        /** How long a push may keep the receiver: within `goAsync`'s 10 s, with room for the rest of the broadcast. */
        val RECEIVER_TIME = 8.seconds

        /** How long the work may then wait for the account to catch up. */
        val WORK_TIME = 30.seconds
    }
}
