package dev.kyralabs.pingogram.feature.chat.ui.gif

import android.view.Surface
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Which GIFs play in their bubbles (`docs/adr/0048-animated-content-plays-in-the-chat.md`), at most [cap] at once,
 * through [players], their playing in [scope]. A bubble's GIF ([GifSlot]) may play while:
 * - its file is on the device ([GifSlot.path]): something else downloaded it, as playing never downloads;
 * - at least [MIN_VISIBLE_FRACTION] of it is in the window ([GifSlot.visible]);
 * - the window has the focus ([setFocused]), and GIFs play at all ([setEnabled]: not under reduced motion or power
 *   saving's "Stop autoplay");
 * - it has not failed to play before.
 *
 * Such a GIF gets a turn ([GifSlot.hasTurn]) once the list rests ([setSettled]): none starts during a fling. Turns go
 * in the order the bubbles came, while fewer than [cap] are taken; a GIF that may no longer play gives its turn up at
 * once, and the next waiting one takes it. With a turn the bubble shows a surface ([GifSlot.surface]), and the GIF
 * plays on it. Called on the main thread only.
 */
@Stable
internal class InlineGifs(
    private val cap: Int,
    private val players: GifPlayers,
    private val scope: CoroutineScope,
) {
    private val slots = mutableListOf<GifSlot>()
    private var settled = true
    private var focused = true
    private var enabled = true

    /** A bubble's GIF, from when the bubble shows until it [GifSlot.leave]s. */
    fun slot(): GifSlot = GifSlot(this).also { slots += it }

    /** Whether the list rests: no GIF starts while it scrolls. */
    fun setSettled(settled: Boolean) {
        this.settled = settled
        update()
    }

    /** Whether the window has the focus. */
    fun setFocused(focused: Boolean) {
        this.focused = focused
        update()
    }

    /** Whether GIFs play at all. */
    fun setEnabled(enabled: Boolean) {
        this.enabled = enabled
        update()
    }

    internal fun leave(slot: GifSlot) {
        slots -= slot
        slot.giveUpTurn()
        update()
    }

    internal fun play(
        path: String,
        surface: Surface,
    ): Job = scope.launch { players.play(path, surface) }

    internal fun update() {
        slots.filter { it.hasTurn && !mayPlay(it) }.forEach(GifSlot::giveUpTurn)
        if (!settled) return
        var turns = slots.count { it.hasTurn }
        for (slot in slots) {
            if (turns >= cap) break
            if (!slot.hasTurn && mayPlay(slot)) {
                slot.takeTurn()
                turns++
            }
        }
    }

    private fun mayPlay(slot: GifSlot): Boolean =
        enabled && focused && slot.path != null && slot.visible && !slot.failed

    companion object {
        /** Less of a bubble than this in the window, and its GIF stops. */
        const val MIN_VISIBLE_FRACTION = 0.2f
    }
}

/**
 * A bubble's GIF in [gifs]: the bubble sets its file's [path] once downloaded, whether it is [visible], and the
 * [surface] it shows while it [hasTurn]; it plays the GIF there.
 */
@Stable
internal class GifSlot internal constructor(
    private val gifs: InlineGifs,
) {
    /** Whether the GIF may take its turn to play: the bubble then shows its [surface]. */
    var hasTurn by mutableStateOf(false)
        private set

    var path: String? = null
        set(value) {
            if (field == value) return
            field = value
            gifs.update()
        }

    var visible: Boolean = false
        set(value) {
            if (field == value) return
            field = value
            gifs.update()
        }

    var surface: Surface? = null
        set(value) {
            if (field == value) return
            field = value
            restart()
        }

    internal var failed = false
        private set

    private var playing: Job? = null

    /** The bubble left: its GIF stops, and the next waiting one may take its turn. */
    fun leave() = gifs.leave(this)

    internal fun takeTurn() {
        hasTurn = true
        restart()
    }

    internal fun giveUpTurn() {
        hasTurn = false
        playing?.cancel()
        playing = null
    }

    private fun restart() {
        playing?.cancel()
        playing = null
        val path = path
        val surface = surface
        if (!hasTurn || path == null || surface == null) return
        val job = gifs.play(path, surface)
        playing = job
        // Ended by itself: it could not play. Its still stays, and it gives its turn to the next.
        job.invokeOnCompletion { cause ->
            if (cause == null && playing === job) {
                failed = true
                giveUpTurn()
                gifs.update()
            }
        }
    }
}
