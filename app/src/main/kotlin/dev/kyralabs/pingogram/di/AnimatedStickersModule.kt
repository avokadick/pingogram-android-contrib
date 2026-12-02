package dev.kyralabs.pingogram.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.kyralabs.pingogram.core.common.ApplicationScope
import dev.kyralabs.pingogram.core.domain.repository.AccountGraphs
import dev.kyralabs.pingogram.core.domain.repository.PowerSavingPolicy
import dev.kyralabs.pingogram.core.domain.repository.StickerSettingsRepository
import dev.kyralabs.pingogram.core.ui.sticker.AnimatedStickers
import dev.kyralabs.pingogram.core.ui.sticker.LottieStickerDecoder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Singleton

/**
 * The player of animated stickers (`core:ui` [AnimatedStickers], `docs/adr/0008-lottie-for-animated-stickers.md`),
 * which `MainActivity` hands to the composition. It plays the active account's files, and forgets its animations
 * whenever that changes or a TDLib closes, as the image loader does: file ids belong to one TDLib instance. Power
 * saving holds them at their first frame (`PowerSaving.stillStickers`), and with "Loop animated stickers" off each
 * plays once (`StickerSettings.loop`).
 */
@Module
@InstallIn(SingletonComponent::class)
object AnimatedStickersModule {
    @Provides
    @Singleton
    fun animatedStickers(
        graphs: AccountGraphs,
        powerSaving: PowerSavingPolicy,
        stickerSettings: StickerSettingsRepository,
        @ApplicationScope scope: CoroutineScope,
    ): AnimatedStickers =
        AnimatedStickers(
            files = ActiveAccountFiles(graphs),
            decoder = LottieStickerDecoder(),
            still =
                powerSaving.inEffect
                    .map { it.stillStickers }
                    .stateIn(scope, SharingStarted.Eagerly, initialValue = false),
            loop =
                stickerSettings.settings
                    .map { it.loop }
                    .stateIn(scope, SharingStarted.Eagerly, initialValue = true),
        ).also { stickers ->
            scope.launch { graphs.staleAccountFiles().collect { stickers.clear() } }
        }
}
