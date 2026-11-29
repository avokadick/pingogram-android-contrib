package dev.kyralabs.pingogram.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.UnifiedPushRegistration
import dev.kyralabs.pingogram.core.domain.repository.UnifiedPushRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [UnifiedPushRepository] in the app's settings, a Preferences DataStore ([SettingsDataStore]). A file that cannot be
 * read reads as off, with no distributor and no registrations: nothing is registered unless the user turned it on.
 */
@Singleton
class DataStoreUnifiedPushRepository
    @Inject
    constructor(
        @param:SettingsDataStore private val dataStore: DataStore<Preferences>,
    ) : UnifiedPushRepository {
        private val preferences: Flow<Preferences> =
            dataStore.data.catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }

        override val enabled: Flow<Boolean> = preferences.map { it[ENABLED] ?: false }.distinctUntilChanged()

        override suspend fun setEnabled(enabled: Boolean): Outcome<Unit> = edit { it[ENABLED] = enabled }

        override val distributor: Flow<String?> = preferences.map { it[DISTRIBUTOR] }.distinctUntilChanged()

        override suspend fun setDistributor(packageName: String?): Outcome<Unit> =
            edit { if (packageName == null) it.remove(DISTRIBUTOR) else it[DISTRIBUTOR] = packageName }

        override val registrations: Flow<Map<Int, UnifiedPushRegistration>> =
            preferences
                .map { preferences ->
                    preferences
                        .asMap()
                        .keys
                        .mapNotNull { key -> slotOf(key.name) }
                        .mapNotNull { slot ->
                            val token = preferences[tokenKey(slot)] ?: return@mapNotNull null
                            val authSecret = preferences[authSecretKey(slot)] ?: return@mapNotNull null
                            slot to UnifiedPushRegistration(token, authSecret, preferences[endpointKey(slot)])
                        }.toMap()
                }.distinctUntilChanged()

        override suspend fun setRegistration(
            slot: Int,
            registration: UnifiedPushRegistration?,
        ): Outcome<Unit> =
            edit {
                it.remove(tokenKey(slot))
                it.remove(authSecretKey(slot))
                it.remove(endpointKey(slot))
                if (registration != null) {
                    it[tokenKey(slot)] = registration.token
                    it[authSecretKey(slot)] = registration.authSecret
                    registration.endpoint?.let { endpoint -> it[endpointKey(slot)] = endpoint }
                }
            }

        private suspend fun edit(change: (MutablePreferences) -> Unit): Outcome<Unit> =
            try {
                dataStore.edit(change)
                Outcome.Success(Unit)
            } catch (error: IOException) {
                Outcome.Failure(DomainError.Unknown(code = 0, message = "Settings not saved: ${error.message}"))
            }
    }

// The keys in the settings file; renaming one loses what users saved under it.
private val ENABLED = booleanPreferencesKey("notifications.unified_push")
private val DISTRIBUTOR = stringPreferencesKey("notifications.unified_push_distributor")
private const val TOKEN_PREFIX = "notifications.unified_push_token."

/** The slot whose token [name] is the key of, or null for another key. */
private fun slotOf(name: String): Int? =
    if (name.startsWith(TOKEN_PREFIX)) name.removePrefix(TOKEN_PREFIX).toIntOrNull() else null

private fun tokenKey(slot: Int) = stringPreferencesKey("notifications.unified_push_token.$slot")

private fun authSecretKey(slot: Int) = stringPreferencesKey("notifications.unified_push_auth.$slot")

private fun endpointKey(slot: Int) = stringPreferencesKey("notifications.unified_push_endpoint.$slot")
