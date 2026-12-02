package dev.kyralabs.pingogram.core.ui.image

import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import dev.kyralabs.pingogram.core.common.result.onFailure
import dev.kyralabs.pingogram.core.domain.model.DownloadPriority
import dev.kyralabs.pingogram.core.domain.model.FileState
import dev.kyralabs.pingogram.core.domain.repository.FileRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.withContext
import okio.FileSystem
import okio.Path.Companion.toPath
import java.io.IOException

/**
 * Loads a [TdlibFileImage] from TDLib's files (`docs/ARCHITECTURE.md`, Files and media). It follows the file through
 * [FileRepository.observe] and, if the file is not on the device yet, asks TDLib once to download it at
 * [DownloadPriority.Visible]. As soon as the file is downloaded it hands Coil the local file, read in place: TDLib
 * keeps the file, so Coil needs no disk cache of its own (`docs/PERFORMANCE.md` §4).
 *
 * The request fails with a [TdlibFileImageException] when TDLib cannot download the file, refuses the download, or
 * the download stops before completing (it failed, or something cancelled it); it is not retried. An image without
 * [TdlibFileImage.download] asks for nothing and never gives up: it waits until the file is downloaded (a tap on its
 * download button, which the user may cancel and tap again) or the request is cancelled.
 *
 * Cancelling the request, e.g. when the image leaves the screen, stops waiting but lets TDLib's download finish:
 * avatars and thumbnails are about 10 KB, so finishing costs less than cancelling and starting over, and the file is
 * ready the next time it is shown. A photo's is not ([TdlibFileImage.cancelsWhenGone]): its download stops if a photo's
 * request started it and no other request still wants the file ([ShownDownloads]), unless the user asked for the file
 * ([FileRepository.cancelShownDownload]); what came stays, and the next request continues it. A file id TDLib does not
 * know is waited for until the request is cancelled.
 */
class TdlibFileFetcher internal constructor(
    private val image: TdlibFileImage,
    private val fileRepository: FileRepository,
    private val shown: ShownDownloads = ShownDownloads(),
    /** Whether the account the file was asked of is still the one it belongs to: false once a switch overtook it. */
    private val stillCurrent: () -> Boolean = { true },
) : Fetcher {
    override suspend fun fetch(): FetchResult {
        val download = Download()
        if (image.download) shown.want(image.fileId)
        val path =
            try {
                fileRepository.observe(image.fileId).mapNotNull(download::pathOnceDownloaded).first()
            } finally {
                if (image.download && shown.release(image.fileId) && !download.completed) {
                    withContext(NonCancellable) { fileRepository.cancelShownDownload(image.fileId) }
                }
            }
        // The active account changed while it waited: the file is the old account's, not to be cached as the new one's.
        if (!stillCurrent()) throw TdlibFileImageException(image.fileId, "the active account changed")
        return SourceFetchResult(
            source = ImageSource(file = path.toPath(), fileSystem = FileSystem.SYSTEM),
            // Coil's decoders recognise the format from the file's header.
            mimeType = null,
            dataSource = DataSource.DISK,
        )
    }

    /**
     * The download of one request: asked for once, and again once if it stopped without completing (someone else
     * cancelled it, e.g. the media viewer closing over a photo whose bubble still waits for it), then failed if it
     * stops again.
     */
    private inner class Download {
        private var requested = false
        private var started = false
        private var restarted = false

        /** Whether the file has downloaded in full. */
        var completed = false
            private set

        /** The local path once the file is downloaded; null while waiting for it. */
        suspend fun pathOnceDownloaded(state: FileState): String? {
            when (state) {
                is FileState.Downloaded -> {
                    completed = true
                    return state.path.ifEmpty { fail("downloaded without a path") }
                }

                is FileState.NotDownloaded -> {
                    if (!state.canBeDownloaded) fail("cannot be downloaded")
                }

                is FileState.Downloading -> {
                    if (state.isActive) started = true
                }
            }
            if (image.download) {
                // Only an inactive state that follows an active one: right after the request, TDLib may still report
                // the state from before it.
                val active = state is FileState.Downloading && state.isActive
                if (started && !active) {
                    if (restarted) fail("the download stopped")
                    restarted = true
                    started = false
                    requested = false
                }
                if (!requested) {
                    requested = true
                    // Started here unless it was already on its way: someone else's download is theirs to stop.
                    if (image.cancelsWhenGone && !active) shown.started(image.fileId)
                    fileRepository
                        .download(image.fileId, DownloadPriority.Visible)
                        .onFailure { error -> fail("the download was refused ($error)") }
                }
            }
            return null
        }

        private fun fail(reason: String): Nothing = throw TdlibFileImageException(image.fileId, reason)
    }

    /**
     * Creates a [TdlibFileFetcher] for each [TdlibFileImage], all sharing one [ShownDownloads]; register it in the
     * app's `ImageLoader`. An image of a named account asks that account's files ([filesOf]); one of the active account
     * asks the account active as it starts ([activeSlot]), and fails if another is active once the file is there.
     */
    class Factory(
        private val filesOf: (slot: Int) -> FileRepository?,
        private val activeSlot: () -> Int,
    ) : Fetcher.Factory<TdlibFileImage> {
        /** One account's files, for previews and tests. */
        constructor(fileRepository: FileRepository) : this(filesOf = { fileRepository }, activeSlot = { 0 })

        private val shown = ShownDownloads()

        override fun create(
            data: TdlibFileImage,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher {
            val slot = data.account ?: activeSlot()
            val files =
                filesOf(slot) ?: return Fetcher { throw TdlibFileImageException(data.fileId, "no account $slot") }
            val stillCurrent: () -> Boolean = if (data.account == null) ({ activeSlot() == slot }) else ({ true })
            return TdlibFileFetcher(data, files, shown, stillCurrent)
        }
    }
}

/** Why TDLib file [fileId] could not be shown; Coil reports it as the request's error. */
class TdlibFileImageException(
    val fileId: Int,
    reason: String,
) : IOException("TDLib file $fileId: $reason")
