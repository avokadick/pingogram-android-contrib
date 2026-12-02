package dev.kyralabs.pingogram.feature.chat.ui.gif

import androidx.compose.foundation.AndroidEmbeddedExternalSurface
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onVisibilityChanged

/**
 * The GIF of file [fileId] in its bubble ([ChatGifs]): the bubble's turn to play while at least a fifth of it is in the
 * window ([InlineGifs.MIN_VISIBLE_FRACTION]) and its file is on the device, and while it has its turn, a surface over
 * its still that the GIF plays on: see-through until the first frame, so the still shows until then. Whether it has
 * its turn, so the bubble can leave its badge out.
 */
@Composable
internal fun BoxScope.inlineGifSurface(
    gifs: ChatGifs,
    fileId: Int,
): Boolean {
    // Taken where the bubble is shown, not while composing it: a composition left unused leaves no slot behind.
    var slot by remember { mutableStateOf<GifSlot?>(null) }
    DisposableEffect(gifs) {
        val taken = gifs.gifs.slot()
        slot = taken
        onDispose {
            taken.leave()
            slot = null
        }
    }
    val shown = slot ?: return false
    val path = gifs.downloadedPath(fileId)
    SideEffect { shown.path = path }
    Box(
        Modifier
            .matchParentSize()
            .onVisibilityChanged(minFractionVisible = InlineGifs.MIN_VISIBLE_FRACTION) { shown.visible = it },
    )
    if (shown.hasTurn) {
        AndroidEmbeddedExternalSurface(modifier = Modifier.matchParentSize(), isOpaque = false) {
            onSurface { surface, _, _ ->
                shown.surface = surface
                surface.onDestroyed { if (shown.surface === surface) shown.surface = null }
            }
        }
    }
    return shown.hasTurn
}
