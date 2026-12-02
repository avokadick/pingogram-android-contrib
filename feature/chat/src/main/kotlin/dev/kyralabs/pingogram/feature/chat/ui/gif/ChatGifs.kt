package dev.kyralabs.pingogram.feature.chat.ui.gif

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalWindowInfo
import dev.kyralabs.pingogram.core.domain.model.FileState
import dev.kyralabs.pingogram.core.ui.transition.LocalAnimationsPaused
import dev.kyralabs.pingogram.core.ui.transition.LocalAutoplay
import dev.kyralabs.pingogram.core.ui.transition.focusedUnless
import dev.kyralabs.pingogram.core.ui.transition.isReducedMotion
import dev.kyralabs.pingogram.feature.chat.ui.ChatTransfers
import dev.kyralabs.pingogram.feature.chat.ui.TransferStates
import dev.kyralabs.pingogram.feature.chat.ui.collect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The conversation's GIFs ([gifs]) and where each one's file is ([downloadedPath]), for its bubble
 * (`docs/adr/0048-animated-content-plays-in-the-chat.md`).
 */
@Stable
internal class ChatGifs(
    val gifs: InlineGifs,
    private val files: TransferStates,
) {
    /** Where GIF file [fileId] is once all of it is on the device; null until then. Reading it starts no download. */
    @Composable
    fun downloadedPath(fileId: Int): String? =
        (files.fileState(fileId) as? FileState.Downloaded)?.path?.ifEmpty { null }
}

/** The conversation's [ChatGifs]; null where GIFs keep their stills (previews, a device that cannot play them). */
internal val LocalChatGifs = staticCompositionLocalOf<ChatGifs?> { null }

/**
 * The [ChatGifs] of a conversation whose list is [listState] and whose files' states are in [transfers], playing on
 * the device's hardware H.264 decoder ([InlineGifCap]), found once off the main thread; null until then, and without
 * one. No GIF starts while [listState] scrolls; all of them stop while the window has no focus (or the message menu
 * holds animations still), under reduced motion, and while power saving stops autoplay ([LocalAutoplay]).
 */
@Composable
internal fun rememberChatGifs(
    listState: LazyListState,
    transfers: ChatTransfers,
): ChatGifs? {
    val files = transfers.collect()
    val decoder by produceState<HardwareDecoder?>(null) {
        value = withContext(Dispatchers.Default) { InlineGifCap.hardwareDecoder() }
    }
    val found = decoder?.takeIf { InlineGifCap.of(it.instances) > 0 } ?: return null
    val cap = InlineGifCap.of(found.instances)
    val scope = rememberCoroutineScope()
    val players = remember(found) { MediaCodecGifPlayers(found.name, Dispatchers.IO.limitedParallelism(cap)) }
    val enabled = LocalAutoplay.current && !isReducedMotion()
    // Turned off from the start where it is, so no GIF starts before the effect below runs.
    val gifs = remember(players, scope) { InlineGifs(cap, players, scope).also { it.setEnabled(enabled) } }
    DisposableEffect(players) { onDispose(players::close) }
    val window = LocalWindowInfo.current.focusedUnless(LocalAnimationsPaused.current)
    LaunchedEffect(gifs, window) { snapshotFlow { window.isWindowFocused }.collect(gifs::setFocused) }
    LaunchedEffect(gifs, listState) { snapshotFlow { !listState.isScrollInProgress }.collect(gifs::setSettled) }
    LaunchedEffect(gifs, enabled) { gifs.setEnabled(enabled) }
    return remember(gifs, files) { ChatGifs(gifs, files) }
}
