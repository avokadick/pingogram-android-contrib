package dev.kyralabs.pingogram.core.ui.image

import coil3.key.Keyer
import coil3.memory.MemoryCache
import coil3.request.Options

/**
 * A TDLib file shown as an image, by its id (`FileRef.id`): the `model` of a Coil `AsyncImage` or `ImageRequest`
 * (`docs/ARCHITECTURE.md`, Files and media). The app's `ImageLoader` loads it with [TdlibFileFetcher] from TDLib's own
 * files and caches the decoded image in memory under [TdlibFileImageKeyer]'s key; nothing is cached on disk twice.
 *
 * With [download] (the default) the fetcher downloads the file if it is not on the device yet; without, it only waits
 * for it: a photo that automatic download leaves for a tap (`docs/PERFORMANCE.md` §7) shows once something else
 * downloaded it. With [cancelsWhenGone] (a message's photo, large enough to matter), a download it started stops once
 * no image wants the file any more, e.g. its row has left the screen ([TdlibFileFetcher]).
 *
 * File ids belong to one TDLib instance: after logout the next session reuses them for other files, and each account
 * has its own (`docs/adr/0031-multiple-accounts.md`). An image of the active account ([account] null, as the screens
 * show) is fetched from whichever account is active, and the app clears the memory cache whenever that changes or a
 * TDLib closes; one of another account (the account switcher's avatars) names its [account] slot, is fetched from that
 * account's TDLib and cached under keys of its own.
 */
data class TdlibFileImage(
    val fileId: Int,
    val download: Boolean = true,
    val cancelsWhenGone: Boolean = false,
    val account: Int? = null,
)

/**
 * Keys the memory cache by file id (Coil adds the requested size), whether or not the request downloads; an image of a
 * named account by its slot and file id, so the same id in two accounts never shares an entry. Without a keyer Coil
 * would not cache [TdlibFileImage]s in memory at all.
 */
class TdlibFileImageKeyer : Keyer<TdlibFileImage> {
    override fun key(
        data: TdlibFileImage,
        options: Options,
    ): String = data.account?.let { "$ACCOUNT_PREFIX$it:${data.fileId}" } ?: keyOf(data.fileId)

    companion object {
        /** The memory cache key of TDLib file [fileId], before Coil adds the size it was decoded at. */
        fun keyOf(fileId: Int): String = "$PREFIX$fileId"

        /** The file id of a memory cache key [keyOf] made; null for any other image's. */
        internal fun fileIdOf(key: String): Int? =
            if (key.startsWith(PREFIX)) key.substring(PREFIX.length).toIntOrNull() else null

        private const val PREFIX = "tdlib-file:"

        /** A named account's images' keys, which [fileIdOf] never reads as the active account's. */
        private const val ACCOUNT_PREFIX = "tdlib-file-of-"
    }
}

/**
 * The key of the largest image of each TDLib file in this memory cache, by file id, whatever size it was decoded at,
 * found in one pass over its keys. A screen that shows files at other sizes than the ones that loaded them (the media
 * viewer, after the conversation's bubbles) takes this once as it opens and looks each file up in it, rather than
 * scanning every key for every image; it passes the key as its request's `placeholderMemoryCacheKey`, so what is
 * already in memory shows at once, instead of nothing until the file is decoded again at the new size.
 */
fun MemoryCache.largestImageKeys(): Map<Int, MemoryCache.Key> =
    keys
        .mapNotNull { cached ->
            val fileId = TdlibFileImageKeyer.fileIdOf(cached.key)
            val image = fileId?.let { get(cached)?.image }
            image?.let { CachedCopy(fileId, cached, it.width.toLong() * it.height) }
        }.groupBy { it.fileId }
        .mapValues { (_, copies) -> copies.maxBy { it.pixels }.key }

/** One decoded copy of a TDLib file in the memory cache, and how many pixels it has. */
private class CachedCopy(
    val fileId: Int,
    val key: MemoryCache.Key,
    val pixels: Long,
)
