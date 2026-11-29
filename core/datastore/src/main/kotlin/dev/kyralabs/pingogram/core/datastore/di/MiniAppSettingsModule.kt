package dev.kyralabs.pingogram.core.datastore.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.kyralabs.pingogram.core.datastore.DataStoreMiniAppSettingsRepository
import dev.kyralabs.pingogram.core.domain.repository.MiniAppSettingsRepository

/** The Mini Apps switch, in the settings file. */
@Module
@InstallIn(SingletonComponent::class)
interface MiniAppSettingsModule {
    @Binds
    fun miniAppSettingsRepository(repository: DataStoreMiniAppSettingsRepository): MiniAppSettingsRepository
}
