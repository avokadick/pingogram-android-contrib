package dev.kyralabs.pingogram.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.ChatWallpaperSeeds
import dev.kyralabs.pingogram.core.domain.repository.ChatWallpaperSeedsRepository
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/** [ChatWallpaperSeedsRepository] in the app's settings, where [DataStoreAppearanceRepository] reads them. */
@Singleton
class DataStoreChatWallpaperSeedsRepository
    @Inject
    constructor(
        @param:SettingsDataStore private val dataStore: DataStore<Preferences>,
    ) : ChatWallpaperSeedsRepository {
        override suspend fun setSeeds(seeds: ChatWallpaperSeeds): Outcome<Unit> =
            try {
                dataStore.edit {
                    it.putOrRemove(LIGHT_SEED, seeds.light)
                    it.putOrRemove(DARK_SEED, seeds.dark)
                }
                Outcome.Success(Unit)
            } catch (error: IOException) {
                Outcome.Failure(DomainError.Unknown(code = 0, message = "Seeds not saved: ${error.message}"))
            }
    }

private fun MutablePreferences.putOrRemove(
    key: Preferences.Key<Int>,
    value: Int?,
) {
    if (value == null) remove(key) else this[key] = value
}
