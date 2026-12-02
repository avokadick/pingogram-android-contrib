package dev.kyralabs.pingogram.core.ui.image

/**
 * The files image requests are downloading, by how many requests want each right now, and those a photo's request
 * started ([TdlibFileImage.cancelsWhenGone]): only the last request to let go of one of those stops its download, so
 * a row leaving the screen never cuts off the same photo in another row or the media viewer.
 */
internal class ShownDownloads {
    private val wanted = HashMap<Int, Int>()
    private val startedByPhotos = HashSet<Int>()

    @Synchronized
    fun want(fileId: Int) {
        wanted[fileId] = (wanted[fileId] ?: 0) + 1
    }

    /** A photo's request started downloading [fileId]. */
    @Synchronized
    fun started(fileId: Int) {
        startedByPhotos += fileId
    }

    /** One request lets go of [fileId]: true if it was the last, and a photo's request started its download. */
    @Synchronized
    fun release(fileId: Int): Boolean {
        val left = (wanted[fileId] ?: 1) - 1
        if (left > 0) {
            wanted[fileId] = left
            return false
        }
        wanted -= fileId
        return startedByPhotos.remove(fileId)
    }
}
