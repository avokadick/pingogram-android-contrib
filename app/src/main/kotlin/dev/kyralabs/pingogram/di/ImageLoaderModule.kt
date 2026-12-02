package dev.kyralabs.pingogram.di

import android.content.Context
import coil3.ImageLoader
import coil3.memory.MemoryCache
import coil3.request.allowHardware
import coil3.serviceLoaderEnabled
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.kyralabs.pingogram.core.common.ApplicationScope
import dev.kyralabs.pingogram.core.domain.repository.AccountGraphs
import dev.kyralabs.pingogram.core.ui.image.TdlibFileFetcher
import dev.kyralabs.pingogram.core.ui.image.TdlibFileImage
import dev.kyralabs.pingogram.core.ui.image.TdlibFileImageKeyer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import javax.inject.Singleton

/**
 * The app's Coil [ImageLoader] (`docs/PERFORMANCE.md` §4), which `PingogramApplication` hands to Coil the first time an
 * image is shown, so nothing is built at start-up.
 */
@Module
@InstallIn(SingletonComponent::class)
object ImageLoaderModule {
    @Provides
    @Singleton
    fun imageLoader(
        @ApplicationContext context: Context,
        graphs: AccountGraphs,
        @ApplicationScope scope: CoroutineScope,
    ): ImageLoader =
        tdlibImageLoader(
            context,
            TdlibFileFetcher.Factory(
                filesOf = { slot -> graphs.repositories(slot)?.fileRepository() },
                activeSlot = { graphs.activeSlot.value },
            ),
        ).also { imageLoader -> imageLoader.clearMemoryCacheOn(graphs.staleAccountFiles(), scope) }
}

/**
 * Loads [TdlibFileImage]s from TDLib's files ([TdlibFileFetcher]) and keeps decoded images in memory only:
 *
 * - a memory cache of 25% of the app's memory class, keyed by file id and, for another account's images, its slot
 *   ([TdlibFileImageKeyer]); the active account's are dropped on a switch ([clearMemoryCacheOn]);
 * - no disk cache: TDLib keeps the files, and a second copy would only take storage;
 * - hardware bitmaps, which keep pixels in graphics memory, out of the app's heap;
 * - no network: Coil has no network fetcher (no `coil-network-*` artifact, `gradle/libs.versions.toml`), and
 *   components that libraries register through Java's service loader are ignored, so none can add one
 *   (`REQUIREMENTS.md` §6.2). Coil's own decoders and its fetchers for local data stay.
 */
internal fun tdlibImageLoader(
    context: Context,
    fetcher: TdlibFileFetcher.Factory,
): ImageLoader =
    ImageLoader
        .Builder(context)
        .components {
            add(TdlibFileImageKeyer())
            add(fetcher)
        }.memoryCache { MemoryCache.Builder().maxSizePercent(context, MEMORY_CACHE_PERCENT).build() }
        .diskCache(null)
        .allowHardware(true)
        .serviceLoaderEnabled(false)
        .build()

/** Empties the memory cache each time [stale] emits: the active account's file ids now name other files. */
internal fun ImageLoader.clearMemoryCacheOn(
    stale: Flow<Unit>,
    scope: CoroutineScope,
) {
    scope.launch { stale.collect { memoryCache?.clear() } }
}

private const val MEMORY_CACHE_PERCENT = 0.25
