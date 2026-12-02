package dev.kyralabs.pingogram.core.ui.image

import android.app.Application
import android.graphics.Bitmap
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.decode.DataSource
import coil3.memory.MemoryCache
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.ImageResult
import coil3.request.SuccessResult
import coil3.request.allowHardware
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.DownloadPriority
import dev.kyralabs.pingogram.core.domain.model.FileState
import dev.kyralabs.pingogram.core.domain.model.FileUpload
import dev.kyralabs.pingogram.core.domain.repository.FileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.seconds

/**
 * Images of several accounts through [TdlibFileImageKeyer] and [TdlibFileFetcher.Factory]: each from its own account's
 * files, never sharing a memory cache entry, and the active account's never cached across a switch.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class TdlibFileImageAccountsTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context = RuntimeEnvironment.getApplication()

    // Lazy: the folder exists once the rule runs, after the test's construction.
    private val first by lazy { DownloadedFiles(mapOf(FILE_ID to png("first.png"))) }
    private val second by lazy { DownloadedFiles(mapOf(FILE_ID to png("second.png"))) }
    private val accounts by lazy { mapOf(0 to first, 1 to second) }
    private var active = 0

    @Test
    fun `another account's image loads from that account's files, and never shares the active one's cache entry`() {
        val imageLoader = imageLoader()

        val activeFirst = imageLoader.load(TdlibFileImage(FILE_ID)) as SuccessResult
        val otherFirst = imageLoader.load(TdlibFileImage(FILE_ID, account = 1)) as SuccessResult
        val otherAgain = imageLoader.load(TdlibFileImage(FILE_ID, account = 1)) as SuccessResult

        assertEquals(DataSource.DISK, activeFirst.dataSource)
        assertEquals(DataSource.DISK, otherFirst.dataSource)
        assertEquals(DataSource.MEMORY_CACHE, otherAgain.dataSource)
        assertEquals(listOf(FILE_ID), first.observed)
        assertEquals(listOf(FILE_ID), second.observed)
        assertEquals(2, checkNotNull(imageLoader.memoryCache).keys.size)
    }

    @Test
    fun `the active account's image fails if another account is active once its file is there`() {
        // The switch happens as the first account's file comes.
        val switching = DownloadedFiles(mapOf(FILE_ID to png("switching.png"))) { active = 1 }
        val imageLoader = imageLoader(mapOf(0 to switching, 1 to second))

        val result = imageLoader.load(TdlibFileImage(FILE_ID))

        assertTrue(result is ErrorResult)
        assertTrue(checkNotNull(imageLoader.memoryCache).keys.isEmpty())
    }

    @Test
    fun `an account no longer on the device has no images`() {
        val result = imageLoader().load(TdlibFileImage(FILE_ID, account = 2))

        assertTrue(result is ErrorResult)
    }

    @OptIn(ExperimentalCoilApi::class)
    private fun imageLoader(files: Map<Int, FileRepository> = accounts): ImageLoader =
        ImageLoader
            .Builder(context)
            .components {
                add(TdlibFileImageKeyer())
                add(TdlibFileFetcher.Factory(filesOf = { files[it] }, activeSlot = { active }))
            }.memoryCache { MemoryCache.Builder().maxSizeBytes(MEMORY_BYTES).build() }
            .diskCache(null)
            // Coil resumes requests on the main thread, which these tests block under Robolectric.
            .mainCoroutineContext(Dispatchers.Unconfined)
            .build()

    private fun ImageLoader.load(image: TdlibFileImage): ImageResult =
        runBlocking {
            withTimeout(10.seconds) {
                // Robolectric has no hardware bitmaps.
                execute(
                    ImageRequest
                        .Builder(context)
                        .data(image)
                        .size(SIZE_PX)
                        .allowHardware(false)
                        .build(),
                )
            }
        }

    private fun png(name: String): String =
        folder
            .newFile(name)
            .also { file ->
                val bitmap = Bitmap.createBitmap(SIZE_PX, SIZE_PX, Bitmap.Config.ARGB_8888)
                file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 0, it) }
            }.path

    /** Files on the device already, at the given paths; [onObserve] as each is asked for. */
    private class DownloadedFiles(
        private val paths: Map<Int, String>,
        private val onObserve: () -> Unit = {},
    ) : FileRepository {
        val observed = mutableListOf<Int>()

        override fun observe(fileId: Int): Flow<FileState> {
            observed += fileId
            onObserve()
            return paths[fileId]?.let { flowOf(FileState.Downloaded(it, size = 0)) } ?: flowOf()
        }

        override fun observeUpload(fileId: Int): Flow<FileUpload> = flowOf()

        override suspend fun download(
            fileId: Int,
            priority: DownloadPriority,
        ): Outcome<Unit> = error("Already downloaded: $fileId")

        override suspend fun cancelDownload(fileId: Int): Outcome<Unit> = error("Not downloading: $fileId")

        override suspend fun cancelShownDownload(fileId: Int): Outcome<Unit> = error("Not downloading: $fileId")
    }

    private companion object {
        const val FILE_ID = 7
        const val SIZE_PX = 4
        const val MEMORY_BYTES = 1L shl 20
    }
}
