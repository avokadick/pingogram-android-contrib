package dev.kyralabs.pingogram.core.ui.sticker

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.Log
import com.airbnb.lottie.LottieComposition
import com.airbnb.lottie.LottieCompositionFactory
import com.airbnb.lottie.LottieDrawable
import java.io.File
import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.GZIPInputStream
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * [StickerAnimationDecoder] on Lottie (`com.airbnb.android:lottie`, docs/adr/0008-lottie-for-animated-stickers.md): a
 * TGS file is gzipped Lottie JSON, which [LottieCompositionFactory] parses into a [LottieComposition]; each renderer
 * draws it with a [LottieDrawable] of its own into a software [Canvas] over the target bitmap, on whatever thread
 * calls it. Lottie's own cache is not used (no cache key): [AnimatedStickers] keeps the compositions.
 */
class LottieStickerDecoder : StickerAnimationDecoder {
    override fun decode(file: File): StickerAnimation? {
        var jsonBytes = 0L
        val composition =
            try {
                CountingInputStream(GZIPInputStream(file.inputStream().buffered())).use { stream ->
                    val parsed = LottieCompositionFactory.fromJsonInputStreamSync(stream, null).value
                    jsonBytes = stream.count
                    parsed
                }
            } catch (_: IOException) {
                null
            }
        // A composition holds about what its JSON said, parsed: counted as that.
        val byteCount = jsonBytes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        return composition?.takeIf { it.durationFrames >= 1f }?.let { LottieStickerAnimation(it, byteCount) }
    }
}

private class LottieStickerAnimation(
    private val composition: LottieComposition,
    override val byteCount: Int,
) : StickerAnimation {
    override val frameCount: Int = composition.durationFrames.roundToInt().coerceAtLeast(1)
    override val frameRate: Float = composition.frameRate.takeIf { it > 0f } ?: DEFAULT_FRAME_RATE

    override fun newRenderer(): StickerFrameRenderer = LottieFrameRenderer(composition)
}

private class LottieFrameRenderer(
    private val composition: LottieComposition,
) : StickerFrameRenderer {
    /** Null where Lottie could not build the sticker's layers: it draws nothing. */
    private val drawable = lottieOrNull("build") { LottieDrawable().also { it.setComposition(composition) } }
    private val startFrame = composition.startFrame.roundToInt()
    private val canvas = Canvas()

    override fun render(
        frame: Int,
        bitmap: Bitmap,
    ): Boolean {
        bitmap.eraseColor(Color.TRANSPARENT)
        val drawable = drawable
        val drawn =
            when {
                drawable == null -> false

                // A sticker without a size has nothing to scale: its frames stay blank.
                composition.bounds.isEmpty -> true

                else -> draw(drawable, frame, bitmap)
            }
        if (!drawn) bitmap.eraseColor(Color.TRANSPARENT)
        return drawn
    }

    /** Draws frame [frame] with [drawable] into [bitmap], scaled to fit and centred; false where Lottie failed. */
    private fun draw(
        drawable: LottieDrawable,
        frame: Int,
        bitmap: Bitmap,
    ): Boolean {
        val bounds = composition.bounds
        val scale = min(bitmap.width / bounds.width().toFloat(), bitmap.height / bounds.height().toFloat())
        val width = (bounds.width() * scale).roundToInt()
        val height = (bounds.height() * scale).roundToInt()
        val left = (bitmap.width - width) / 2
        val top = (bitmap.height - height) / 2
        drawable.setBounds(left, top, left + width, top + height)
        drawable.frame = startFrame + frame
        canvas.setBitmap(bitmap)
        return lottieOrNull("draw") { drawable.draw(canvas) } != null
    }
}

/**
 * What [block] makes of a sticker; null where Lottie fails on a malformed sticker that parsed, as it builds its layers
 * ([what]: "build") or draws them ("draw"), in whatever way it meets it. This runs on the render thread, where the
 * failure would take the app down.
 */
private inline fun <T : Any> lottieOrNull(
    what: String,
    block: () -> T,
): T? =
    try {
        block()
    } catch (
        @Suppress("TooGenericExceptionCaught") e: RuntimeException, // Lottie's failures have no common type.
    ) {
        Log.w(TAG, "Could not $what a sticker: ${e.javaClass.simpleName}")
        null
    }

private const val TAG = "LottieStickerDecoder"

/** Telegram's animated stickers run at 30 or 60 frames per second; a file without a rate gets the lower one. */
private const val DEFAULT_FRAME_RATE = 30f

/** Counts the bytes read through it ([count]). */
private class CountingInputStream(
    stream: InputStream,
) : FilterInputStream(stream) {
    var count = 0L
        private set

    override fun read(): Int = super.read().also { if (it >= 0) count++ }

    override fun read(
        buffer: ByteArray,
        offset: Int,
        length: Int,
    ): Int = super.read(buffer, offset, length).also { if (it > 0) count += it }
}
