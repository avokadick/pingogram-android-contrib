package dev.kyralabs.pingogram.feature.chat.ui.gif

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.view.Surface
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.IOException
import kotlin.coroutines.EmptyCoroutineContext

/**
 * [GifPlayers] on one hardware decoder ([decoderName]) per GIF, in a `MediaCodec` loop on [dispatcher], never the main
 * thread: no player library and no buffers beyond the decoder's own, so a GIF costs far less memory than a player
 * would (`docs/adr/0048-animated-content-plays-in-the-chat.md`). The video track only, so it is silent; at most
 * [FramePacer.MAX_FRAMES_PER_SECOND], dropping frames that come sooner; from the start again at its end. A stopped
 * decoder is kept (up to [InlineGifCap.MAX]) and configured for the next GIF rather than created again.
 */
internal class MediaCodecGifPlayers(
    private val decoderName: String,
    private val dispatcher: CoroutineDispatcher,
) : GifPlayers {
    private val idle = ArrayDeque<MediaCodec>()

    override suspend fun play(
        path: String,
        surface: Surface,
    ) = withContext(dispatcher) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(path)
            val track = videoTrackOf(extractor) ?: return@withContext
            extractor.selectTrack(track)
            codec = idleCodec() ?: MediaCodec.createByCodecName(decoderName)
            codec.configure(extractor.getTrackFormat(track), surface, null, 0)
            codec.start()
            loop(extractor, codec)
        } catch (_: IOException) {
            // Unplayable: the bubble keeps its still. Nothing to tell the user, and the reason may name the file.
        } catch (_: IllegalStateException) {
            // The decoder refused the format or failed (MediaCodec.CodecException is one): the still, as above.
        } catch (_: IllegalArgumentException) {
            // A file the extractor cannot read: the still, as above.
        } finally {
            extractor.release()
            codec?.let(::recycle)
        }
    }

    /** Releases the decoders kept for reuse on [dispatcher], not the caller's thread, typically the main one. */
    override fun close() {
        val codecs = synchronized(idle) { idle.toList().also { idle.clear() } }
        if (codecs.isNotEmpty()) {
            dispatcher.dispatch(
                EmptyCoroutineContext,
                Runnable { codecs.forEach(MediaCodec::release) },
            )
        }
    }

    private suspend fun loop(
        extractor: MediaExtractor,
        codec: MediaCodec,
    ) {
        val info = MediaCodec.BufferInfo()
        val pacer = FramePacer()
        var inputEnded = false
        while (true) {
            currentCoroutineContext().ensureActive()
            if (!inputEnded) inputEnded = queueSample(extractor, codec)
            val index = codec.dequeueOutputBuffer(info, TIMEOUT_US)
            if (index < 0) continue
            val show = info.size > 0 && pacer.shows(info.presentationTimeUs)
            if (show) {
                val waitMillis = pacer.millisUntil(info.presentationTimeUs)
                if (waitMillis > 0) delay(waitMillis)
                pacer.shown(info.presentationTimeUs)
            }
            codec.releaseOutputBuffer(index, show)
            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) {
                extractor.seekTo(0, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
                codec.flush()
                inputEnded = false
                pacer.restart()
            }
        }
    }

    /** Feeds the decoder the next sample, if it has room: true once the input has ended. */
    private fun queueSample(
        extractor: MediaExtractor,
        codec: MediaCodec,
    ): Boolean {
        val index = codec.dequeueInputBuffer(TIMEOUT_US)
        if (index < 0) return false
        val buffer = checkNotNull(codec.getInputBuffer(index)) { "No input buffer $index" }
        val size = extractor.readSampleData(buffer, 0)
        return if (size < 0) {
            codec.queueInputBuffer(index, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            true
        } else {
            codec.queueInputBuffer(index, 0, size, extractor.sampleTime, 0)
            extractor.advance()
            false
        }
    }

    private fun idleCodec(): MediaCodec? = synchronized(idle) { idle.removeFirstOrNull() }

    /** Stops [codec] and keeps it for the next GIF, or releases it if it cannot be stopped or enough are kept. */
    private fun recycle(codec: MediaCodec) {
        val kept =
            try {
                codec.stop()
                synchronized(idle) { idle.size < InlineGifCap.MAX && idle.add(codec) }
            } catch (_: IllegalStateException) {
                false
            }
        if (!kept) codec.release()
    }

    private fun videoTrackOf(extractor: MediaExtractor): Int? =
        (0 until extractor.trackCount).firstOrNull { track ->
            extractor.getTrackFormat(track).getString(MediaFormat.KEY_MIME)?.startsWith(VIDEO) == true
        }

    private companion object {
        const val VIDEO = "video/"
        const val TIMEOUT_US = 10_000L
    }
}

/**
 * When a GIF's frames show: each at its time from the loop's start ([millisUntil]), the first of a loop always, and
 * none sooner than a 30th of a second after the last one shown ([shows]), so a GIF plays at [MAX_FRAMES_PER_SECOND]
 * at most. [restart] at each loop; [nanoTime] is the clock.
 */
internal class FramePacer(
    private val nanoTime: () -> Long = System::nanoTime,
) {
    private var startNanos = nanoTime()
    private var lastShownUs: Long? = null

    /** Whether the frame at [presentationUs] shows, rather than being dropped to keep the rate. */
    fun shows(presentationUs: Long): Boolean = lastShownUs.let { it == null || presentationUs - it >= MIN_FRAME_US }

    /** The frame at [presentationUs] showed. */
    fun shown(presentationUs: Long) {
        lastShownUs = presentationUs
    }

    /** How long until the frame at [presentationUs] is due; 0 or less once it is. */
    fun millisUntil(presentationUs: Long): Long =
        (startNanos + presentationUs * NANOS_PER_US - nanoTime()) / NANOS_PER_MS

    /** The loop starts again from its first frame, now. */
    fun restart() {
        startNanos = nanoTime()
        lastShownUs = null
    }

    companion object {
        const val MAX_FRAMES_PER_SECOND = 30

        /** A little under a 30th of a second, so a 30 fps GIF keeps every frame. */
        private const val MIN_FRAME_US = 1_000_000L / MAX_FRAMES_PER_SECOND - 500L
        private const val NANOS_PER_US = 1_000L
        private const val NANOS_PER_MS = 1_000_000L
    }
}
