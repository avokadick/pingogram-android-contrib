package dev.kyralabs.pingogram.di

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import coil3.BitmapImage
import coil3.ColorImage
import coil3.ImageLoader
import coil3.annotation.ExperimentalCoilApi
import coil3.decode.DataSource
import coil3.memory.MemoryCache
import coil3.request.ErrorResult
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.AuthStep
import dev.kyralabs.pingogram.core.domain.model.DownloadPriority
import dev.kyralabs.pingogram.core.domain.model.FileState
import dev.kyralabs.pingogram.core.domain.model.FileUpload
import dev.kyralabs.pingogram.core.domain.repository.FileRepository
import dev.kyralabs.pingogram.core.ui.image.TdlibFileImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.seconds

/** The app's Coil image loader: TDLib files through the fetcher, cached in memory only, until TDLib closes. */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class ImageLoaderModuleTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context = RuntimeEnvironment.getApplication()

    // mainCoroutineContext
    @OptIn(ExperimentalCoilApi::class)
    @Test
    fun `loads TDLib files from disk, then from the memory cache, and never caches them on disk`() {
        val image = folder.newFile("photo.png")
        val bitmap = Bitmap.createBitmap(SIZE_PX, SIZE_PX, Bitmap.Config.ARGB_8888)
        image.outputStream().use { output -> bitmap.compress(Bitmap.CompressFormat.PNG, 0, output) }
        val files = DownloadedFiles(mapOf(FILE_ID to image.path))
        // Coil resumes requests on the main thread, which this test blocks under Robolectric.
        val imageLoader =
            tdlibImageLoader(context, files).newBuilder().mainCoroutineContext(Dispatchers.Unconfined).build()

        val first = imageLoader.load(FILE_ID)
        val second = imageLoader.load(FILE_ID)

        assertEquals(DataSource.DISK, first.dataSource)
        assertEquals(DataSource.MEMORY_CACHE, second.dataSource)
        assertNull(imageLoader.diskCache)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `clears the memory cache when TDLib closes, and only then`() =
        runTest {
            val authSteps = MutableSharedFlow<AuthStep>()
            val imageLoader = tdlibImageLoader(context, DownloadedFiles(emptyMap()))
            imageLoader.clearMemoryCacheWhenTdlibCloses(authSteps, backgroundScope)
            runCurrent()
            val memoryCache = checkNotNull(imageLoader.memoryCache)
            memoryCache[MemoryCache.Key("tdlib-file:$FILE_ID")] = MemoryCache.Value(ColorImage())

            authSteps.emit(AuthStep.LoggingOut)
            runCurrent()
            assertEquals(1, memoryCache.keys.size)

            authSteps.emit(AuthStep.Closed)
            runCurrent()
            assertTrue(memoryCache.keys.isEmpty())
        }

    @OptIn(ExperimentalCoilApi::class)
    @Test
    fun `switching accounts clears the memory cache and loads from the new account`() {
        val firstFile = folder.newFile("first.png")
        val secondFile = folder.newFile("second.png")
        val bitmap = Bitmap.createBitmap(SIZE_PX, SIZE_PX, Bitmap.Config.ARGB_8888)
        firstFile.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 0, it) }
        secondFile.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 0, it) }

        val firstRepo = DownloadedFiles(mapOf(FILE_ID to firstFile.path))
        val secondRepo = DownloadedFiles(mapOf(FILE_ID to secondFile.path))
        var activeSlot = 0
        val delegating =
            object : FileRepository {
                private val current get() = if (activeSlot == 0) firstRepo else secondRepo

                override fun observe(fileId: Int) = current.observe(fileId)

                override fun observeUpload(fileId: Int) = current.observeUpload(fileId)

                override suspend fun download(
                    fileId: Int,
                    priority: DownloadPriority,
                ) = current.download(fileId, priority)

                override suspend fun cancelDownload(fileId: Int) = current.cancelDownload(fileId)
            }
        var loader: ImageLoader? = null
        val imageLoader =
            tdlibImageLoader(
                context = context,
                fileRepository = delegating,
                currentAccount = { "slot:$activeSlot" },
                onAccountChanged = { loader?.memoryCache?.clear() },
            ).newBuilder()
                .mainCoroutineContext(Dispatchers.Unconfined)
                .build()
        loader = imageLoader

        assertEquals(DataSource.DISK, imageLoader.load(FILE_ID).dataSource)
        assertEquals(DataSource.MEMORY_CACHE, imageLoader.load(FILE_ID).dataSource)

        activeSlot = 1
        assertEquals(DataSource.DISK, imageLoader.load(FILE_ID).dataSource)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun `clears caches on account switch and when the new active account closes`() =
        runTest {
            val activeAccount = MutableStateFlow("slot:0")
            val firstAuth = MutableSharedFlow<AuthStep>()
            val secondAuth = MutableSharedFlow<AuthStep>()
            var clears = 0

            clearOnAccountChangeOrClose(
                activeAccount = activeAccount,
                activeAuthSteps = { if (activeAccount.value == "slot:0") firstAuth else secondAuth },
                scope = backgroundScope,
                clear = { clears++ },
            )
            runCurrent()
            assertEquals(0, clears)

            activeAccount.value = "slot:1"
            runCurrent()
            assertEquals(1, clears)

            firstAuth.emit(AuthStep.Closed)
            runCurrent()
            assertEquals(1, clears)

            secondAuth.emit(AuthStep.Closed)
            runCurrent()
            assertEquals(2, clears)
        }

    @OptIn(ExperimentalCoilApi::class)
    @Test
    fun `loads non-active account files from their own repository without cache collisions`() {
        val firstFile = folder.newFile("slot0.png")
        val secondFile = folder.newFile("slot1.png")
        Bitmap
            .createBitmap(SIZE_PX, SIZE_PX, Bitmap.Config.ARGB_8888)
            .apply { eraseColor(Color.RED) }
            .also { bitmap -> firstFile.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 0, it) } }
        Bitmap
            .createBitmap(SIZE_PX, SIZE_PX, Bitmap.Config.ARGB_8888)
            .apply { eraseColor(Color.BLUE) }
            .also { bitmap -> secondFile.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 0, it) } }

        val firstRepo = DownloadedFiles(mapOf(FILE_ID to firstFile.path))
        val secondRepo = DownloadedFiles(mapOf(FILE_ID to secondFile.path))
        val repos = mapOf(0 to firstRepo, 1 to secondRepo)
        val imageLoader =
            tdlibImageLoader(
                context = context,
                fileRepositoryFor = { slot -> if (slot == null) firstRepo else repos[slot] },
                currentAccount = { "slot:0" },
            ).newBuilder()
                .mainCoroutineContext(Dispatchers.Unconfined)
                .build()

        val activeFirst = imageLoader.load(FILE_ID)
        val otherFirst = imageLoader.load(FILE_ID, accountSlot = 1)
        val activeCached = imageLoader.load(FILE_ID)
        val otherCached = imageLoader.load(FILE_ID, accountSlot = 1)

        assertEquals(DataSource.DISK, activeFirst.dataSource)
        assertEquals(DataSource.DISK, otherFirst.dataSource)
        assertEquals(DataSource.MEMORY_CACHE, activeCached.dataSource)
        assertEquals(DataSource.MEMORY_CACHE, otherCached.dataSource)
        assertEquals(Color.RED, (activeCached.image as BitmapImage).bitmap.getPixel(0, 0))
        assertEquals(Color.BLUE, (otherCached.image as BitmapImage).bitmap.getPixel(0, 0))

        val missingSlot =
            runBlocking {
                withTimeout(10.seconds) {
                    imageLoader.execute(
                        ImageRequest
                            .Builder(context)
                            .data(TdlibFileImage(FILE_ID, accountSlot = MISSING_SLOT))
                            .size(SIZE_PX)
                            .allowHardware(false)
                            .build(),
                    )
                }
            }
        assertTrue(missingSlot is ErrorResult)
    }

    private fun ImageLoader.load(
        fileId: Int,
        accountSlot: Int? = null,
    ): SuccessResult =
        runBlocking {
            withTimeout(10.seconds) {
                val request =
                    ImageRequest
                        .Builder(context)
                        .data(TdlibFileImage(fileId, accountSlot = accountSlot))
                        .size(SIZE_PX)
                        // Robolectric has no hardware bitmaps.
                        .allowHardware(false)
                        .build()
                val result = execute(request)
                check(result is SuccessResult) { "Not loaded: ${(result as ErrorResult).throwable}" }
                result
            }
        }

    private companion object {
        const val FILE_ID = 7
        const val SIZE_PX = 4
        const val MISSING_SLOT = 99
    }
}

/** Files that are on the device already, at the given paths. */
private class DownloadedFiles(
    private val paths: Map<Int, String>,
) : FileRepository {
    override fun observe(fileId: Int): Flow<FileState> =
        paths[fileId]?.let { path -> flowOf(FileState.Downloaded(path, size = 0)) } ?: flowOf()

    override fun observeUpload(fileId: Int): Flow<FileUpload> = flowOf()

    override suspend fun download(
        fileId: Int,
        priority: DownloadPriority,
    ): Outcome<Unit> = error("Already downloaded: $fileId")

    override suspend fun cancelDownload(fileId: Int): Outcome<Unit> = error("Not downloading: $fileId")
}
