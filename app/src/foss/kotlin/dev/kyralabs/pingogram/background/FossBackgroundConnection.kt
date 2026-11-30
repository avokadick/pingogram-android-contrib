package dev.kyralabs.pingogram.background

import dev.kyralabs.pingogram.push.UnifiedPushController
import javax.inject.Inject

/**
 * How new messages reach `foss` in the background: "Keep connected" ([KeepConnectedController],
 * `docs/adr/0003-keep-connected-foreground-service.md`) and UnifiedPush ([UnifiedPushController],
 * `docs/adr/0043-unifiedpush-for-foss.md`), each as its own switch says; both may be on.
 */
class FossBackgroundConnection
    @Inject
    internal constructor(
        private val keepConnected: KeepConnectedController,
        private val unifiedPush: UnifiedPushController,
    ) : BackgroundConnection {
        override fun start() {
            keepConnected.start()
            unifiedPush.start()
        }
    }
