package dev.kyralabs.pingogram.core.data.repository

import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.testing.FakeTdlibClient
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.drinkless.tdlib.TdApi
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** The bots whose Mini Apps the user agreed to, kept on the device in a file of their own, gone at logout only. */
class FileMiniAppConsentRepositoryTest {
    @TempDir
    lateinit var directory: File

    private val client = FakeTdlibClient()

    private val file get() = File(directory, FileMiniAppConsentRepository.FILE_NAME)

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
    fun `logging out forgets them, closing keeps them`() =
        runTest {
            val repository = repository()
            repository.confirm(BOT)

            client.emitAuthorizationState(TdApi.AuthorizationStateClosed())
            testScheduler.runCurrent()
            assertTrue(file.exists())

            client.emitAuthorizationState(TdApi.AuthorizationStateLoggingOut())
            testScheduler.runCurrent()
            assertFalse(file.exists())
            assertFalse(repository.isConfirmed(BOT))
        }

    @Test
    fun `the demo keeps them in memory`() =
        runTest {
            val repository = repository(file = null)
            repository.confirm(BOT)

            assertTrue(repository.isConfirmed(BOT))
            assertFalse(file.exists())
        }

    private companion object {
        const val BOT = 1_234_567L
        const val OTHER_BOT = 7_654_321L
    }
}
