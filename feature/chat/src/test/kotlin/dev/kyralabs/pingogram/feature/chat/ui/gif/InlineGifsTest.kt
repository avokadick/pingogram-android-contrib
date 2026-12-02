package dev.kyralabs.pingogram.feature.chat.ui.gif

import android.graphics.SurfaceTexture
import android.view.Surface
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * Which GIFs play in their bubbles (`docs/adr/0048-animated-content-plays-in-the-chat.md`): at most the cap at once,
 * only downloaded ones, none starting during a fling, and none while out of view, out of focus or turned off.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class InlineGifsTest {
    private val players = FakeGifPlayers()

    @Test
    fun `the cap is four at most, and two fewer than the device's hardware decoders`() {
        assertEquals(4, InlineGifCap.of(hardwareDecoders = 16))
        assertEquals(4, InlineGifCap.of(hardwareDecoders = 6))
        assertEquals(3, InlineGifCap.of(hardwareDecoders = 5))
        assertEquals(0, InlineGifCap.of(hardwareDecoders = 2))
        assertEquals(0, InlineGifCap.of(hardwareDecoders = 0))
    }

    @Test
    fun `plays at most the cap at once, and the next waiting GIF when one leaves`() =
        runTest {
            val gifs = gifs(cap = 2)
            val slots = List(3) { gifs.shownSlot("gif$it") }
            runCurrent()

            assertEquals(listOf(true, true, false), slots.map { it.hasTurn })
            assertEquals(setOf("gif0", "gif1"), players.playing)

            slots[0].leave()
            runCurrent()

            assertTrue(slots[2].hasTurn)
            assertEquals(setOf("gif1", "gif2"), players.playing)
        }

    @Test
    fun `a GIF whose file is not on the device does not play`() =
        runTest {
            val gifs = gifs(cap = 2)
            val slot = gifs.shownSlot(path = null)
            runCurrent()

            assertFalse(slot.hasTurn)
            assertEquals(emptySet<String>(), players.playing)

            slot.path = "gif"
            runCurrent()
            assertEquals(setOf("gif"), players.playing)
        }

    @Test
    fun `none starts while the list scrolls, and those playing go on`() =
        runTest {
            val gifs = gifs(cap = 2)
            val playing = gifs.shownSlot("playing")
            runCurrent()

            gifs.setSettled(false)
            val arriving = gifs.shownSlot("arriving")
            runCurrent()

            assertTrue(playing.hasTurn)
            assertFalse(arriving.hasTurn)
            assertEquals(setOf("playing"), players.playing)

            gifs.setSettled(true)
            runCurrent()
            assertEquals(setOf("playing", "arriving"), players.playing)
        }

    @Test
    fun `stops while less than a fifth of the bubble is in view, and plays again when it is back`() =
        runTest {
            val gifs = gifs(cap = 2)
            val slot = gifs.shownSlot("gif")
            runCurrent()

            slot.visible = false
            runCurrent()
            assertFalse(slot.hasTurn)
            assertEquals(emptySet<String>(), players.playing)

            slot.visible = true
            runCurrent()
            assertEquals(setOf("gif"), players.playing)
            assertEquals(0.2f, InlineGifs.MIN_VISIBLE_FRACTION)
        }

    @Test
    fun `stops while the window has no focus`() =
        runTest {
            val gifs = gifs(cap = 2)
            gifs.shownSlot("gif")
            runCurrent()

            gifs.setFocused(false)
            runCurrent()
            assertEquals(emptySet<String>(), players.playing)

            gifs.setFocused(true)
            runCurrent()
            assertEquals(setOf("gif"), players.playing)
        }

    @Test
    fun `shows stills while GIFs are turned off, by reduced motion or power saving`() =
        runTest {
            val gifs = gifs(cap = 2)
            gifs.setEnabled(false)
            val slot = gifs.shownSlot("gif")
            runCurrent()

            assertFalse(slot.hasTurn)
            assertEquals(emptySet<String>(), players.playing)
        }

    @Test
    fun `a GIF that cannot play keeps its still and gives its turn to the next`() =
        runTest {
            players.unplayable += "broken"
            val gifs = gifs(cap = 1)
            val broken = gifs.shownSlot("broken")
            val next = gifs.shownSlot("next")
            runCurrent()

            assertFalse(broken.hasTurn)
            assertTrue(next.hasTurn)
            assertEquals(setOf("next"), players.playing)
            assertEquals(listOf("broken", "next"), players.started)
        }

    private fun TestScope.gifs(cap: Int) = InlineGifs(cap, players, backgroundScope)

    /** A bubble on screen showing the GIF at [path], with its surface up whenever it has a turn. */
    private fun InlineGifs.shownSlot(path: String?): GifSlot =
        slot().also { slot ->
            slot.path = path
            slot.visible = true
            slot.surface = surface
        }

    private val surface = Surface(SurfaceTexture(0))
}

/** Plays nothing: records which paths play, until cancelled; [unplayable] ones end at once. */
private class FakeGifPlayers : GifPlayers {
    val playing = mutableSetOf<String>()
    val started = mutableListOf<String>()
    val unplayable = mutableSetOf<String>()

    override suspend fun play(
        path: String,
        surface: Surface,
    ) {
        started += path
        if (path in unplayable) return
        playing += path
        try {
            awaitCancellation()
        } finally {
            playing -= path
        }
    }

    override fun close() = Unit
}
