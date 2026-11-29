package dev.kyralabs.pingogram.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.kyralabs.pingogram.core.domain.repository.FillSeeds
import dev.kyralabs.pingogram.core.ui.theme.WallpaperFillSeeds

/** A fill wallpaper's seed for the data layer, from `core:ui`'s port of Material Color Utilities. */
@Module
@InstallIn(SingletonComponent::class)
object WallpaperSeedsModule {
    @Provides
    fun fillSeeds(): FillSeeds = WallpaperFillSeeds
}
