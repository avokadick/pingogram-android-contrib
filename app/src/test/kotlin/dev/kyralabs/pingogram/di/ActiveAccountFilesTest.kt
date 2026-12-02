package dev.kyralabs.pingogram.di

import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.FileState
import dev.kyralabs.pingogram.core.testing.FakeAccountGraphs
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** [ActiveAccountFiles]: each call goes to the account active at that moment, and to none when it is gone. */
class ActiveAccountFilesTest {
    private val first = DownloadedFiles(mapOf(FILE_ID to "/first"))
    private val second = DownloadedFiles(mapOf(FILE_ID to "/second"))
    private val graphs = FakeAccountGraphs(persistentListOf(account(0, first), account(1, second)), activeSlot = 0)
    private val files = ActiveAccountFiles(graphs)

    @Test
    fun `reads the file of the account active at each call`() =
        runTest {
            val before = files.observe(FILE_ID).toList()
            graphs.active.value = 1
            val after = files.observe(FILE_ID).toList()

            assertEquals(listOf(FileState.Downloaded("/first", size = 0)), before)
            assertEquals(listOf(FileState.Downloaded("/second", size = 0)), after)
            assertEquals(listOf(FILE_ID), first.observed)
            assertEquals(listOf(FILE_ID), second.observed)
        }

    @Test
    fun `with the active account gone, reads nothing and fails what it is asked`() =
        runTest {
            graphs.active.value = 2

            assertEquals(emptyList<FileState>(), files.observe(FILE_ID).toList())
            assertEquals(Outcome.Failure(DomainError.NotFound), files.cancelDownload(FILE_ID))
        }

    private companion object {
        const val FILE_ID = 7
    }
}
