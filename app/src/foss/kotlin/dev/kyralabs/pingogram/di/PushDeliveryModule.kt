package dev.kyralabs.pingogram.di

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.kyralabs.pingogram.background.BackgroundConnection
import dev.kyralabs.pingogram.background.KeepConnectedController
import dev.kyralabs.pingogram.core.domain.model.PushDelivery
import dev.kyralabs.pingogram.push.AndroidDistributorChannel
import dev.kyralabs.pingogram.push.DistributorChannel
import dev.kyralabs.pingogram.push.KeystorePrivateKeyCipher
import dev.kyralabs.pingogram.push.PrivateKeyCipher

/**
 * How new messages reach the `foss` flavor in the background: TDLib's own connection, which "Keep connected"
 * ([KeepConnectedController]) may keep open (`docs/adr/0003-keep-connected-foreground-service.md`).
 */
@Module
@InstallIn(SingletonComponent::class)
interface PushDeliveryModule {
    @Binds
    fun backgroundConnection(controller: KeepConnectedController): BackgroundConnection

    /** How the UnifiedPush client reaches the distributor apps (`docs/adr/0043-unifiedpush-for-foss.md`). */
    @Binds
    fun distributorChannel(channel: AndroidDistributorChannel): DistributorChannel

    /** Wraps each account's Web Push private key with a Keystore key. */
    @Binds
    fun privateKeyCipher(cipher: KeystorePrivateKeyCipher): PrivateKeyCipher

    companion object {
        @Provides
        fun pushDelivery(): PushDelivery = PushDelivery.TdlibConnection
    }
}
