package dev.kyralabs.pingogram.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.kyralabs.pingogram.background.BackgroundConnection
import dev.kyralabs.pingogram.background.FossBackgroundConnection
import dev.kyralabs.pingogram.background.KeepConnectedController
import dev.kyralabs.pingogram.core.domain.model.PushDelivery
import dev.kyralabs.pingogram.core.domain.repository.PushDistributors
import dev.kyralabs.pingogram.core.domain.repository.UnifiedPushTester
import dev.kyralabs.pingogram.push.AndroidDistributorChannel
import dev.kyralabs.pingogram.push.AndroidPushDistributors
import dev.kyralabs.pingogram.push.DistributorChannel
import dev.kyralabs.pingogram.push.KeystorePrivateKeyCipher
import dev.kyralabs.pingogram.push.PrivateKeyCipher
import dev.kyralabs.pingogram.push.UnifiedPushTest

/**
 * How new messages reach the `foss` flavor in the background: TDLib's own connection, which "Keep connected"
 * ([KeepConnectedController]) may keep open (`docs/adr/0003-keep-connected-foreground-service.md`), and UnifiedPush
 * (`docs/adr/0043-unifiedpush-for-foss.md`), both started by [FossBackgroundConnection].
 */
@Module
@InstallIn(SingletonComponent::class)
interface PushDeliveryModule {
    @Binds
    fun backgroundConnection(connection: FossBackgroundConnection): BackgroundConnection

    /** UnifiedPush's Web Push keys are kept encrypted by a Keystore key (`docs/adr/0043-unifiedpush-for-foss.md`). */
    @Binds
    fun privateKeyCipher(cipher: KeystorePrivateKeyCipher): PrivateKeyCipher

    /** The distributor apps, through Android's broadcasts. */
    @Binds
    fun distributorChannel(channel: AndroidDistributorChannel): DistributorChannel

    /** The distributors the switch in Settings → Notifications offers. */
    @Binds
    fun pushDistributors(distributors: AndroidPushDistributors): PushDistributors

    /** The test push in Settings → Notifications, the one call to a server that isn't Telegram's (ADR 0043). */
    @Binds
    fun unifiedPushTester(test: UnifiedPushTest): UnifiedPushTester

    companion object {
        @Provides
        fun pushDelivery(): PushDelivery = PushDelivery.TdlibConnection
    }
}
