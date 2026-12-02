package dev.kyralabs.pingogram.feature.chat.ui.gif

import android.view.Surface

/** Plays GIFs (Telegram's MP4 animations) on surfaces, muted and looping. */
internal interface GifPlayers {
    /**
     * Plays the animation at [path] on [surface] until cancelled. Returns early, without throwing, when it cannot be
     * played (no video track, a format the decoder refuses, a decoder failing): the bubble then keeps its still.
     */
    suspend fun play(
        path: String,
        surface: Surface,
    )

    /** Releases the decoders kept for reuse. */
    fun close()
}
