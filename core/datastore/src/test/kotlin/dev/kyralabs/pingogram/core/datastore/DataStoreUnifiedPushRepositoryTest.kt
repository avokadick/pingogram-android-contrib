package dev.kyralabs.pingogram.core.datastore

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.UnifiedPushRegistration
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.io.IOException

/** [DataStoreUnifiedPushRepository] on a real Preferences DataStore in a temporary file. */
class DataStoreUnifiedPushRepositoryTest {
    @TempDir
    lateinit var directory: File

    private val file get() = File(directory, "settings.preferences_pb")

    private fun TestScope.dataStore(scope: CoroutineScope = backgroundScope): DataStore<Preferences> =
        PreferenceDataStoreFactory.create(scope = scope, produceFile = { file })

    @Test
    fun `is off, with no distributor and no registrations, until set`() =
        runTest {
            val repository = DataStoreUnifiedPushRepository(dataStore())

            assertEquals(false, repository.enabled.first())
            assertNull(repository.distributor.first())
            assertEquals(emptyMap<Int, UnifiedPushRegistration>(), repository.registrations.first())
        }

    @Test
    fun `keeps the switch and the distributor, and forgets the distributor when cleared`() =
        runTest {
            val repository = DataStoreUnifiedPushRepository(dataStore())

            assertEquals(Outcome.Success(Unit), repository.setEnabled(true))
            repository.setDistributor("io.heckel.ntfy")
            assertEquals(true, repository.enabled.first())
            assertEquals("io.heckel.ntfy", repository.distributor.first())

            repository.setDistributor(null)
            assertNull(repository.distributor.first())
        }

    @Test
    fun `keeps each slot's registration apart, and removes one without touching the others`() =
        runTest {
            val repository = DataStoreUnifiedPushRepository(dataStore())

            repository.setRegistration(0, registration("token-0"))
            repository.setRegistration(
                2,
                registration("token-2", "https://push.example/abc"),
            )
            assertEquals(
                mapOf(
                    0 to registration("token-0"),
                    2 to registration("token-2", "https://push.example/abc"),
                ),
                repository.registrations.first(),
            )

            repository.setRegistration(
                0,
                registration("token-0", "https://push.example/def"),
            )
            repository.setRegistration(2, null)
            assertEquals(
                mapOf(0 to registration("token-0", "https://push.example/def")),
                repository.registrations.first(),
            )
        }

    @Test
    fun `a new token without an endpoint drops the endpoint of the token before`() =
        runTest {
            val repository = DataStoreUnifiedPushRepository(dataStore())

            repository.setRegistration(1, registration("old", "https://push.example/old"))
            repository.setRegistration(1, registration("new"))

            assertEquals(mapOf(1 to registration("new")), repository.registrations.first())
        }

    @Test
    fun `everything survives the app process`() =
        runTest {
            val firstProcess = CoroutineScope(Job() + StandardTestDispatcher(testScheduler))
            DataStoreUnifiedPushRepository(dataStore(firstProcess)).apply {
                setEnabled(true)
                setDistributor("org.example.distributor")
                setRegistration(0, registration("token", "https://push.example/abc"))
            }
            firstProcess.coroutineContext[Job]?.cancelAndJoin()

            val repository = DataStoreUnifiedPushRepository(dataStore())
            assertEquals(true, repository.enabled.first())
            assertEquals("org.example.distributor", repository.distributor.first())
            assertEquals(
                mapOf(0 to registration("token", "https://push.example/abc")),
                repository.registrations.first(),
            )
        }

    @Test
    fun `a settings file that cannot be read is off, its registrations unknown rather than none, and saving fails`() =
        runTest {
            val repository = DataStoreUnifiedPushRepository(FailingDataStore())

            assertEquals(false, repository.enabled.first())
            assertTrue((repository.currentRegistrations() as Outcome.Failure).error is DomainError.Unknown)
            assertTrue((repository.currentDistributor() as Outcome.Failure).error is DomainError.Unknown)
            assertTrue((repository.setEnabled(true) as Outcome.Failure).error is DomainError.Unknown)
            assertTrue((repository.setRegistration(0, null) as Outcome.Failure).error is DomainError.Unknown)
        }

    @Test
    fun `values of another type, from some other build, read as none instead of failing`() =
        runTest {
            val store = dataStore()
            store.edit { preferences ->
                preferences[stringPreferencesKey("notifications.unified_push")] = "true"
                preferences[longPreferencesKey("notifications.push_distributor")] = 1L
                preferences[stringPreferencesKey("notifications.push_registration.0.token")] = "token"
                preferences[longPreferencesKey("notifications.push_registration.0.public_key")] = 2L
            }
            val repository = DataStoreUnifiedPushRepository(store)

            assertEquals(false, repository.enabled.first())
            assertEquals(Outcome.Success(null), repository.currentDistributor())
            assertEquals(Outcome.Success(emptyMap<Int, UnifiedPushRegistration>()), repository.currentRegistrations())

            // Saving writes the key's own type, which reads again.
            repository.setEnabled(true)
            repository.setRegistration(0, registration("token"))
            assertEquals(true, repository.enabled.first())
            assertEquals(mapOf(0 to registration("token")), repository.registrations.first())
        }

    @Test
    fun `the current reads match the flows`() =
        runTest {
            val repository = DataStoreUnifiedPushRepository(dataStore())
            repository.setDistributor("io.heckel.ntfy")
            repository.setRegistration(1, registration("token", "https://push.example/abc"))

            assertEquals(Outcome.Success("io.heckel.ntfy"), repository.currentDistributor())
            assertEquals(Outcome.Success(repository.registrations.first()), repository.currentRegistrations())
        }

    private fun registration(
        token: String,
        endpoint: String? = null,
    ) = UnifiedPushRegistration(
        distributor = "io.heckel.ntfy",
        token = token,
        publicKey = "public-$token",
        privateKey = "private-$token",
        authSecret = "auth-$token",
        endpoint = endpoint,
    )

    /** A settings file that can be neither read nor written, as on a failing disk. */
    private class FailingDataStore : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow { throw IOException("Disk unavailable") }

        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            throw IOException("Disk full: ${transform(emptyPreferences()).asMap().size} keys not written")
    }
}
