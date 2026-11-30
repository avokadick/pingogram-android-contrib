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
 * read reads as off, with no distributor and no registrations: nothing is registered unless the user turned it on. A
 * value of another type than the key's, written by some other build, reads as none rather than failing the read.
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
                .map { it.valueOf<Boolean>(ENABLED) ?: false }
                .distinctUntilChanged()

        override suspend fun setEnabled(enabled: Boolean): Outcome<Unit> = edit { it[ENABLED] = enabled }

        override val distributor: Flow<String?> =
            dataStore.data.map { it.valueOf<String>(DISTRIBUTOR) }.distinctUntilChanged()

        override suspend fun currentDistributor(): Outcome<String?> = read { it.valueOf<String>(DISTRIBUTOR) }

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

/**
 * The value of [key], or null when there is none or it is of another type: `Preferences.get` casts unchecked, so a
 * value some other build wrote under the name would fail where it is used.
 */
private inline fun <reified T : Any> Preferences.valueOf(key: Preferences.Key<*>): T? = asMap()[key] as? T

/** Every complete registration in [preferences], by slot; a slot missing a part, or with one unreadable, has none. */
private fun registrationsOf(preferences: Preferences): Map<Int, UnifiedPushRegistration> =
    preferences
        .asMap()
        .keys
        .mapNotNull { key -> slotOf(key.name) }
        .mapNotNull { slot ->
            val parts = Field.entries.associateWith { preferences.valueOf<String>(it.key(slot)) }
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
 * A registration's parts, each kept under its own key per slot (`notifications.push_registration.0.token`); renaming
 * one loses what users saved under it.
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

    fun key(slot: Int) = stringPreferencesKey("notifications.push_registration.$slot.$part")
}

// The keys in the settings file; renaming one loses what users saved under it. The registrations' names differ from
// the debug spike's (ADR 0043), whose keys and private keys this build does not read.
private val ENABLED = booleanPreferencesKey("notifications.unified_push")
private val DISTRIBUTOR = stringPreferencesKey("notifications.push_distributor")
private const val REGISTRATION_PREFIX = "notifications.push_registration."

/** The slot whose token [name] is the key of, or null for another key. */
private fun slotOf(name: String): Int? =
    name
        .removePrefix(REGISTRATION_PREFIX)
        .takeIf { it != name && it.endsWith(".token") }
        ?.removeSuffix(".token")
        ?.toIntOrNull()
