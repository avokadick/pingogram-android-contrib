package dev.kyralabs.pingogram.push

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import dev.kyralabs.pingogram.core.common.ApplicationScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds

/**
 * The distributor's broadcasts (`docs/adr/0043-unifiedpush-for-foss.md`): handed to [UnifiedPushWake] within the
 * receiver's own time (`goAsync`, at most [WINDOW]). Exported, as the protocol needs; a broadcast naming a token
 * Pingogram did not issue does nothing ([UnifiedPushClient]). Declared in the manifest by its own change.
 */
class UnifiedPushReceiver : BroadcastReceiver() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun wake(): UnifiedPushWake

        @ApplicationScope
        fun scope(): CoroutineScope
    }

    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val dependencies = EntryPointAccessors.fromApplication(context.applicationContext, Dependencies::class.java)
        val pending = goAsync()
        dependencies.scope().launch {
            try {
                withTimeoutOrNull(WINDOW) { dependencies.wake().handle(intent) }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        /** Android gives a receiver that went asynchronous 10 s; it must finish before. */
        val WINDOW = 9.seconds
    }
}
