package dev.kyralabs.pingogram.core.data.repository

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.testing.FakeTdlibClient
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.drinkless.tdlib.TdApi
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/**
 * The bots whose Mini Apps the user agreed to, and the answers about their location, kept on the device in files of
 * their own, per account, gone at logout only.
 */
class FileMiniAppConsentRepositoryTest {
    @TempDir
    lateinit var directory: File

    private val client = FakeTdlibClient()

    private val file get() = File(directory, FileMiniAppConsentRepository.FILE_NAME)

    private val locationFile get() = File(directory, FileMiniAppConsentRepository.LOCATION_FILE_NAME)

    private fun TestScope.repository(file: File? = this@FileMiniAppConsentRepositoryTest.file) =
        FileMiniAppConsentRepository(client, backgroundScope, file, StandardTestDispatcher(testScheduler))

    @Test
    fun `agreeing to a bot keeps it, and survives the app process`() =
        runTest {
            assertFalse(repository().isConfirmed(BOT))

            assertEquals(Outcome.Success(Unit), repository().confirm(BOT))

            assertTrue(repository().isConfirmed(BOT))
            assertFalse(repository().isConfirmed(OTHER_BOT))
            assertEquals("${FileMiniAppConsentRepository.FORMAT}\n$BOT\n", file.readText())
        }

    @Test
    fun `a file of another format, cut short or with a line that is not an id agrees to no bot`() =
        runTest {
            val format = FileMiniAppConsentRepository.FORMAT
            for (text in listOf("$BOT\n", "miniapp-bots 2\n$BOT\n", "$format\n$BOT\nx\n")) {
                file.writeText(text)

                assertFalse(repository().isConfirmed(BOT), text)
            }
            file.delete()
            file.mkdirs()
            assertFalse(repository().isConfirmed(BOT))
        }

    @Test
    fun `agreeing again after a bad file starts it anew`() =
        runTest {
            file.writeText("garbage\n$OTHER_BOT\n")
            val repository = repository()

            repository.confirm(BOT)

            assertEquals("${FileMiniAppConsentRepository.FORMAT}\n$BOT\n", file.readText())
        }

    @Test
    fun `each bot's location answer is kept, both Allow and Don't allow, and survives the app process`() =
        runTest {
            assertNull(repository().locationAccess(BOT))

            assertEquals(Outcome.Success(Unit), repository().setLocationAccess(BOT, allowed = true))
            repository().setLocationAccess(OTHER_BOT, allowed = false)

            assertEquals(true, repository().locationAccess(BOT))
            assertEquals(false, repository().locationAccess(OTHER_BOT))
            assertFalse(repository().isConfirmed(BOT))
            assertEquals(
                "${FileMiniAppConsentRepository.LOCATION_FORMAT}\n$BOT allowed\n$OTHER_BOT refused\n",
                locationFile.readText(),
            )
        }

    @Test
    fun `a changed answer replaces the one before`() =
        runTest {
            val repository = repository()
            repository.setLocationAccess(BOT, allowed = true)

            repository.setLocationAccess(BOT, allowed = false)

            assertEquals(false, repository().locationAccess(BOT))
            assertEquals("${FileMiniAppConsentRepository.LOCATION_FORMAT}\n$BOT refused\n", locationFile.readText())
        }

    @Test
    fun `another account's answers are its own`() =
        runTest {
            val otherAccount = File(directory, "other").resolve(FileMiniAppConsentRepository.FILE_NAME)
            repository().setLocationAccess(BOT, allowed = true)

            assertNull(repository(file = otherAccount).locationAccess(BOT))
        }

    @Test
    fun `a location file of another format or with a line it does not expect counts as never asked`() =
        runTest {
            val format = FileMiniAppConsentRepository.LOCATION_FORMAT
            for (text in listOf("$BOT allowed\n", "$format\n$BOT yes\n", "$format\n$BOT allowed\nx refused\n")) {
                locationFile.writeText(text)

                assertNull(repository().locationAccess(BOT), text)
            }
        }

    @Test
    fun `logging out forgets them, closing keeps them`() =
        runTest {
            val repository = repository()
            repository.confirm(BOT)
            repository.setLocationAccess(BOT, allowed = true)

            client.emitAuthorizationState(TdApi.AuthorizationStateClosed())
            testScheduler.runCurrent()
            assertTrue(file.exists())
            assertTrue(locationFile.exists())

            client.emitAuthorizationState(TdApi.AuthorizationStateLoggingOut())
            testScheduler.runCurrent()
            assertFalse(file.exists())
            assertFalse(locationFile.exists())
            assertFalse(repository.isConfirmed(BOT))
            assertNull(repository.locationAccess(BOT))
        }

    @Test
    fun `the demo keeps them in memory`() =
        runTest {
            val repository = repository(file = null)
            repository.confirm(BOT)
            repository.setLocationAccess(BOT, allowed = false)

            assertTrue(repository.isConfirmed(BOT))
            assertEquals(false, repository.locationAccess(BOT))
            assertFalse(file.exists())
            assertFalse(locationFile.exists())
        }

    private companion object {
        const val BOT = 1_234_567L
        const val OTHER_BOT = 7_654_321L
    }
}
