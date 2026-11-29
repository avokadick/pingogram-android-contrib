package dev.kyralabs.pingogram.core.data.repository

import dev.kyralabs.pingogram.core.common.ApplicationScope
import dev.kyralabs.pingogram.core.domain.model.AccountWallpapers
import dev.kyralabs.pingogram.core.domain.model.ChatWallpaperSeeds
import dev.kyralabs.pingogram.core.domain.model.Wallpaper
import dev.kyralabs.pingogram.core.domain.repository.AccountGraphs
import dev.kyralabs.pingogram.core.domain.repository.AppearanceRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatWallpaperSeedsRepository
import dev.kyralabs.pingogram.core.domain.repository.FillSeeds
import dev.kyralabs.pingogram.core.domain.repository.WallpaperSeedRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Keeps the seeds of the active account's chat wallpaper with the appearance settings
 * (`docs/adr/0045-theme-and-wallpaper-as-one-look.md`), for the app's colors when they come from it: for light and
 * for dark theme, a photo's kept seed ([WallpaperSeedRepository], null until found), a fill's from its colors
 * ([FillSeeds]), none for a pattern or no wallpaper. A theme TDLib has not announced yet (`updateDefaultBackground`
 * comes for each at start) keeps the seed kept before, so a start never shows the fallback first. It follows the
 * account the screens show, from [start] on, off the main thread, and writes only a seed that changed.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class ChatWallpaperThemeSeeds
    @Inject
    constructor(
        private val graphs: AccountGraphs,
        private val photoSeeds: WallpaperSeedRepository,
        private val fillSeeds: FillSeeds,
        private val appearance: AppearanceRepository,
        private val kept: ChatWallpaperSeedsRepository,
        // The application's scope runs on the default dispatcher: never the main thread.
        @ApplicationScope private val scope: CoroutineScope,
    ) {
        fun start() {
            scope.launch {
                wallpapers()
                    .flatMapLatest { wallpapers ->
                        combine(seedOf(wallpapers, dark = false), seedOf(wallpapers, dark = true), ::Pair)
                    }.distinctUntilChanged()
                    .collect { (light, dark) ->
                        val before = appearance.appearance.first().chatWallpaperSeeds
                        val seeds = ChatWallpaperSeeds(light.orKept(before.light), dark.orKept(before.dark))
                        if (seeds != before) kept.setSeeds(seeds)
                    }
            }
        }

        /** The wallpapers of the account the screens show, again when another shows or its graph is made. */
        private fun wallpapers(): Flow<AccountWallpapers> =
            combine(graphs.activeSlot, graphs.accounts) { slot, _ -> graphs.repositories(slot) }
                .distinctUntilChanged()
                .flatMapLatest { it?.wallpaperRepository()?.defaults ?: flowOf(AccountWallpapers()) }

        private fun seedOf(
            wallpapers: AccountWallpapers,
            dark: Boolean,
        ): Flow<Seed> {
            if (!wallpapers.isKnown(dark)) return flowOf(Seed.Unknown)
            return when (val wallpaper = wallpapers.forTheme(dark)) {
                is Wallpaper.Photo -> photoSeeds.seed(wallpaper.id).map(Seed::Known)
                is Wallpaper.Fill -> flowOf(Seed.Known(fillSeeds.seedOf(wallpaper.colors)))
                is Wallpaper.Pattern, null -> flowOf(Seed.Known(null))
            }
        }

        /** A theme's seed: [Known] (null for none), or not known yet, when the one kept before stays. */
        private sealed interface Seed {
            data object Unknown : Seed

            data class Known(
                val argb: Int?,
            ) : Seed
        }

        private fun Seed.orKept(kept: Int?): Int? = if (this is Seed.Known) argb else kept
    }
