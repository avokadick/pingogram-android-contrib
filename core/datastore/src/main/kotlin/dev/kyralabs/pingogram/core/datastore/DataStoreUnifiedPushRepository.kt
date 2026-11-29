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
import kotlinx.coroutines.flow.first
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
        override val enabled: Flow<Boolean> =
            dataStore.data
                .catch { error -> if (error is IOException) emit(emptyPreferences()) else throw error }
                .map { it[ENABLED] ?: false }
                .distinctUntilChanged()

        override suspend fun setEnabled(enabled: Boolean): Outcome<Unit> = edit { it[ENABLED] = enabled }

        override val distributor: Flow<String?> = dataStore.data.map { it[DISTRIBUTOR] }.distinctUntilChanged()

        override suspend fun currentDistributor(): Outcome<String?> = read { it[DISTRIBUTOR] }

        override suspend fun setDistributor(packageName: String?): Outcome<Unit> =
            edit { if (packageName == null) it.remove(DISTRIBUTOR) else it[DISTRIBUTOR] = packageName }

        override val registrations: Flow<Map<Int, UnifiedPushRegistration>> =
            dataStore.data.map(::registrationsOf).distinctUntilChanged()

        override suspend fun currentRegistrations(): Outcome<Map<Int, UnifiedPushRegistration>> =
            read(::registrationsOf)

        override suspend fun setRegistration(
            slot: Int,
            registration: UnifiedPushRegistration?,
        ): Outcome<Unit> =
            edit { preferences ->
                Field.entries.forEach { preferences.remove(it.key(slot)) }
                if (registration != null) {
                    Field.entries.forEach { field -> field.of(registration)?.let { preferences[field.key(slot)] = it } }
                }
            }

        private suspend fun <T> read(value: (Preferences) -> T): Outcome<T> =
            try {
                Outcome.Success(value(dataStore.data.first()))
            } catch (error: IOException) {
                Outcome.Failure(DomainError.Unknown(code = 0, message = "Settings not read: ${error.message}"))
            }

        private suspend fun edit(change: (MutablePreferences) -> Unit): Outcome<Unit> =
            try {
                dataStore.edit(change)
                Outcome.Success(Unit)
            } catch (error: IOException) {
                Outcome.Failure(DomainError.Unknown(code = 0, message = "Settings not saved: ${error.message}"))
            }
    }

/** Every complete registration in [preferences], by slot; a slot missing a part has none. */
private fun registrationsOf(preferences: Preferences): Map<Int, UnifiedPushRegistration> =
    preferences
        .asMap()
        .keys
        .mapNotNull { key -> slotOf(key.name) }
        .mapNotNull { slot ->
            val parts = Field.entries.associateWith { preferences[it.key(slot)] }
            UnifiedPushRegistration(
                distributor = parts[Field.Distributor] ?: return@mapNotNull null,
                token = parts[Field.Token] ?: return@mapNotNull null,
                publicKey = parts[Field.PublicKey] ?: return@mapNotNull null,
                privateKey = parts[Field.PrivateKey] ?: return@mapNotNull null,
                authSecret = parts[Field.AuthSecret] ?: return@mapNotNull null,
                endpoint = parts[Field.Endpoint],
            ).let { slot to it }
        }.toMap()

/**
 * A registration's parts, each kept under its own key per slot (`notifications.unified_push_registration.token.0`);
 * renaming one loses what users saved under it.
 */
private enum class Field(
    private val part: String,
    val of: (UnifiedPushRegistration) -> String?,
) {
    Distributor("distributor", { it.distributor }),
    Token("token", { it.token }),
    PublicKey("public_key", { it.publicKey }),
    PrivateKey("private_key", { it.privateKey }),
    AuthSecret("auth_secret", { it.authSecret }),
    Endpoint("endpoint", { it.endpoint }),
    ;

    fun key(slot: Int) = stringPreferencesKey("notifications.unified_push_registration.$part.$slot")
}

// The keys in the settings file; renaming one loses what users saved under it.
private val ENABLED = booleanPreferencesKey("notifications.unified_push")
private val DISTRIBUTOR = stringPreferencesKey("notifications.unified_push_distributor")

/** The slot whose token [name] is the key of, or null for another key. */
private fun slotOf(name: String): Int? =
    name.removePrefix("notifications.unified_push_registration.token.").takeIf { it != name }?.toIntOrNull()
