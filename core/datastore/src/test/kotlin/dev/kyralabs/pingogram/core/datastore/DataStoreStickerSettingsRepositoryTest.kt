package dev.kyralabs.pingogram.core.datastore

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.cash.turbine.test
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.repository.StickerSettings
import dev.kyralabs.pingogram.core.domain.repository.StickerSuggestions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** [DataStoreStickerSettingsRepository] on a real Preferences DataStore in a temporary file. */
class DataStoreStickerSettingsRepositoryTest {
    @TempDir
    lateinit var directory: File

    private val file get() = File(directory, "settings.preferences_pb")

    private fun TestScope.repository(scope: CoroutineScope = backgroundScope) =
        DataStoreStickerSettingsRepository(PreferenceDataStoreFactory.create(scope = scope, produceFile = { file }))

    @Test
    fun `starts with the defaults, a tapped custom emoji opening its pack`() =
        runTest {
            val settings = repository().settings.first()

            assertEquals(StickerSettings(), settings)
            assertTrue(settings.opensEmojiPacks)
        }

    @Test
    fun `emits each change as it is saved, leaving the other settings`() =
        runTest {
            val repository = repository()
            repository.setSuggestions(StickerSuggestions.Off)

            repository.settings.test {
                assertTrue(awaitItem().opensEmojiPacks)

                assertEquals(Outcome.Success(Unit), repository.setOpensEmojiPacks(false))
                val saved = awaitItem()
                assertFalse(saved.opensEmojiPacks)
                assertEquals(StickerSuggestions.Off, saved.suggestions)
            }
        }

    @Test
    fun `opening packs stays off after the app process ends`() =
        runTest {
            val firstProcess = CoroutineScope(Job() + StandardTestDispatcher(testScheduler))
            repository(firstProcess).setOpensEmojiPacks(false)
            firstProcess.coroutineContext[Job]?.cancelAndJoin()

            assertFalse(repository().settings.first().opensEmojiPacks)
        }
}
