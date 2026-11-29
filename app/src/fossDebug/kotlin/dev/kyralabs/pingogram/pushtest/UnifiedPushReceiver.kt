package dev.kyralabs.pingogram.pushtest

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

/** Hands the distributor's broadcasts to [PushTest], within the receiver's own time. */
class UnifiedPushReceiver : BroadcastReceiver() {
    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Dependencies {
        fun pushTest(): PushTest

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
                dependencies.pushTest().handle(intent)
            } finally {
                pending.finish()
            }
        }
    }
}
