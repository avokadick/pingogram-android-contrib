package dev.kyralabs.pingogram.core.ui.sticker

import android.graphics.Bitmap
import android.graphics.Color
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.util.Log
import java.io.File
import java.io.IOException
import java.nio.ByteBuffer
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * [StickerAnimationDecoder] for Telegram video stickers (WebM VP9/VP8 with optional Matroska `AlphaMode=1` alpha
 * channel). Parses the container with [WebmDemuxer] and decodes frames on demand with Android's software VP9
 * [MediaCodec] so hardware video decoder slots stay free for calls and media playback.
 */
class WebmStickerDecoder : StickerAnimationDecoder {
    override fun decode(file: File): StickerAnimation? {
        val length = file.length()
        val bytes =
            if (length in 1L..MAX_WEBM_BYTES) {
                try {
                    file.readBytes()
                } catch (_: IOException) {
                    null
                }
            } else {
                null
            }
        val parsed = bytes?.let(WebmDemuxer::parse)
        if (bytes != null && parsed == null && WebmDemuxer.hasWebmMagic(bytes)) {
            Log.w(TAG, "WebmDemuxer rejected WebM file (${bytes.size} bytes)")
        }
        return parsed?.let { WebmStickerAnimation(it, bytes.size) }
    }
}

private class WebmStickerAnimation(
    private val track: WebmTrack,
    override val byteCount: Int,
) : StickerAnimation {
    override val frameCount: Int = track.frames.size
    override val frameRate: Float = track.frameRate

    override fun newRenderer(): StickerFrameRenderer = WebmFrameRenderer(track)
}

private class WebmFrameRenderer(
    private val track: WebmTrack,
) : StickerFrameRenderer {
    private var colorDecoder: Vp9StreamDecoder? = null
    private var alphaDecoder: Vp9StreamDecoder? = null
    private var pixels: IntArray? = null
    private var failed = false

    override fun render(
        frame: Int,
        bitmap: Bitmap,
    ): Boolean {
        bitmap.eraseColor(Color.TRANSPARENT)
        if (failed || frame !in track.frames.indices) return false
        return try {
            renderFrame(frame, bitmap)
        } catch (
            @Suppress("TooGenericExceptionCaught") e: RuntimeException,
        ) {
            Log.w(TAG, "Could not decode WebM sticker frame: ${e.javaClass.simpleName}")
            failed = true
            close()
            bitmap.eraseColor(Color.TRANSPARENT)
            false
        }
    }

    override fun close() {
        colorDecoder?.release()
        colorDecoder = null
        alphaDecoder?.release()
        alphaDecoder = null
    }

    private fun renderFrame(
        frame: Int,
        bitmap: Bitmap,
    ): Boolean {
        val color = colorDecoder ?: Vp9StreamDecoder(track, isAlpha = false).also { colorDecoder = it }
        val colorOut =
            color.decodeTo(frame) ?: run {
                Log.w(TAG, "Color decode failed at frame $frame/${track.frames.size} (${track.mimeType})")
                return false
            }
        var alphaOut: DecodedOutput? = null
        return try {
            if (track.hasAlpha && track.frames[frame].alpha != null) {
                val alpha = alphaDecoder ?: Vp9StreamDecoder(track, isAlpha = true).also { alphaDecoder = it }
                alphaOut = alpha.decodeTo(frame)
            }
            val colorImage = colorOut.image
            if (colorImage != null) {
                drawYuvToBitmap(colorImage, alphaOut?.image, bitmap)
                true
            } else {
                false
            }
        } finally {
            alphaOut?.release()
            colorOut.release()
        }
    }

    private fun drawYuvToBitmap(
        colorImage: Image,
        alphaImage: Image?,
        bitmap: Bitmap,
    ) {
        val crop = colorImage.cropRect
        val srcW = crop.width().coerceAtLeast(1)
        val srcH = crop.height().coerceAtLeast(1)
        val scale = min(bitmap.width / srcW.toFloat(), bitmap.height / srcH.toFloat())
        val dstW = (srcW * scale).roundToInt().coerceIn(1, bitmap.width)
        val dstH = (srcH * scale).roundToInt().coerceIn(1, bitmap.height)
        val offsetX = (bitmap.width - dstW) / 2
        val offsetY = (bitmap.height - dstH) / 2
        val buf = pixels?.takeIf { it.size >= dstW * dstH } ?: IntArray(dstW * dstH).also { pixels = it }
        convertYuvToArgb(
            colorImage = colorImage,
            alphaImage = alphaImage,
            dstW = dstW,
            dstH = dstH,
            out = buf,
        )
        bitmap.setPixels(buf, 0, dstW, offsetX, offsetY, dstW, dstH)
    }
}

private class DecodedOutput(
    private val codec: MediaCodec,
    private val bufferId: Int,
    val image: Image?,
) {
    fun release() {
        runCatching { image?.close() }
        runCatching { codec.releaseOutputBuffer(bufferId, false) }
    }
}

/**
 * Sequential software VP9/VP8 decoder for one plane stream (either color or Matroska alpha) of a [WebmTrack].
 */
private class Vp9StreamDecoder(
    private val track: WebmTrack,
    private val isAlpha: Boolean,
) {
    private val codec: MediaCodec = createSoftwareDecoder(track.mimeType)
    private val bufferInfo = MediaCodec.BufferInfo()
    private var nextInputIndex = 0
    private var lastDecodedIndex = -1
    private var eosQueued = false

    init {
        val format = MediaFormat.createVideoFormat(track.mimeType, track.width, track.height)
        format.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
        codec.configure(format, null, null, 0)
        codec.start()
    }

    /** Advances the decoder to frame [targetIndex] and returns its output image, or null on timeout/error. */
    fun decodeTo(targetIndex: Int): DecodedOutput? {
        if (targetIndex < lastDecodedIndex) {
            codec.flush()
            nextInputIndex = 0
            lastDecodedIndex = -1
            eosQueued = false
        }
        var result: DecodedOutput? = null
        var attempts = 0
        var done = false
        while (!done && attempts++ < MAX_DECODE_ATTEMPTS) {
            feedInputIfNeeded()
            val outIndex = codec.dequeueOutputBuffer(bufferInfo, DEQUEUE_TIMEOUT_US)
            when {
                outIndex >= 0 -> {
                    val decodedFrame = ++lastDecodedIndex
                    if (decodedFrame == targetIndex) {
                        result = DecodedOutput(codec, outIndex, codec.getOutputImage(outIndex))
                        done = true
                    } else {
                        codec.releaseOutputBuffer(outIndex, false)
                        done = decodedFrame > targetIndex
                    }
                }

                outIndex == MediaCodec.INFO_TRY_AGAIN_LATER && eosQueued && attempts >= MAX_EOS_DRAIN_ATTEMPTS -> {
                    done = true
                }
            }
        }
        return result
    }

    fun release() {
        runCatching { codec.stop() }
        runCatching { codec.release() }
    }

    private fun feedInputIfNeeded() {
        val inputIndex = if (eosQueued) -1 else codec.dequeueInputBuffer(0L)
        if (inputIndex < 0) return
        if (nextInputIndex >= track.frames.size) {
            codec.queueInputBuffer(inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            eosQueued = true
        } else {
            queuePacket(inputIndex, track.frames[nextInputIndex++])
        }
    }

    private fun queuePacket(
        inputIndex: Int,
        packet: WebmPacket,
    ) {
        val data = if (isAlpha) packet.alpha else packet.color
        val inputBuffer = if (data == null || data.isEmpty()) null else codec.getInputBuffer(inputIndex)
        if (inputBuffer == null || data == null) {
            codec.queueInputBuffer(inputIndex, 0, 0, packet.ptsUs, 0)
        } else {
            inputBuffer.clear()
            val length = data.size.coerceAtMost(inputBuffer.capacity())
            inputBuffer.put(data, 0, length)
            val flags = if (packet.isKeyFrame) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0
            codec.queueInputBuffer(inputIndex, 0, length, packet.ptsUs, flags)
        }
    }

    private companion object {
        const val DEQUEUE_TIMEOUT_US = 5_000L
        const val MAX_DECODE_ATTEMPTS = 240
        const val MAX_EOS_DRAIN_ATTEMPTS = 60

        fun createSoftwareDecoder(mimeType: String): MediaCodec {
            val preferred =
                if (mimeType == "video/x-vnd.on2.vp9") {
                    listOf("c2.android.vp9.decoder", "OMX.google.vp9.decoder")
                } else {
                    listOf("c2.android.vp8.decoder", "OMX.google.vp8.decoder")
                }
            for (name in preferred) {
                runCatching { return MediaCodec.createByCodecName(name) }
            }
            return MediaCodec.createDecoderByType(mimeType)
        }
    }
}

private fun convertYuvToArgb(
    colorImage: Image,
    alphaImage: Image?,
    dstW: Int,
    dstH: Int,
    out: IntArray,
) {
    val crop = colorImage.cropRect
    val srcW = crop.width().coerceAtLeast(1)
    val srcH = crop.height().coerceAtLeast(1)
    val yPlane = colorImage.planes[0]
    val uPlane = colorImage.planes[1]
    val vPlane = colorImage.planes[2]
    val yBuf = yPlane.buffer
    val uBuf = uPlane.buffer
    val vBuf = vPlane.buffer
    val yRowStride = yPlane.rowStride
    val yPixStride = yPlane.pixelStride
    val uRowStride = uPlane.rowStride
    val uPixStride = uPlane.pixelStride
    val vRowStride = vPlane.rowStride
    val vPixStride = vPlane.pixelStride

    val alphaPlane = alphaImage?.planes?.getOrNull(0)
    val aBuf = alphaPlane?.buffer
    val aRowStride = alphaPlane?.rowStride ?: 0
    val aPixStride = alphaPlane?.pixelStride ?: 0
    val aCrop = alphaImage?.cropRect
    val aSrcW = aCrop?.width()?.coerceAtLeast(1) ?: srcW
    val aSrcH = aCrop?.height()?.coerceAtLeast(1) ?: srcH

    var dstIdx = 0
    for (dy in 0 until dstH) {
        val sy = crop.top + (dy * srcH) / dstH
        val yRowOffset = sy * yRowStride
        val uvRow = sy ushr 1
        val uRowOffset = uvRow * uRowStride
        val vRowOffset = uvRow * vRowStride
        val aRowOffset =
            if (aBuf != null && aCrop != null) {
                (aCrop.top + (dy * aSrcH) / dstH) * aRowStride
            } else {
                0
            }
        for (dx in 0 until dstW) {
            val sx = crop.left + (dx * srcW) / dstW
            val y = readUnsignedByte(yBuf, yRowOffset + sx * yPixStride)
            val uvCol = sx ushr 1
            val u = readUnsignedByte(uBuf, uRowOffset + uvCol * uPixStride)
            val v = readUnsignedByte(vBuf, vRowOffset + uvCol * vPixStride)
            val alpha =
                if (aBuf != null && aCrop != null) {
                    val ax = aCrop.left + (dx * aSrcW) / dstW
                    readUnsignedByte(aBuf, aRowOffset + ax * aPixStride)
                } else {
                    OPAQUE_ALPHA
                }
            out[dstIdx++] = yuvToArgbPixel(y, u, v, alpha)
        }
    }
}

private fun readUnsignedByte(
    buffer: ByteBuffer,
    index: Int,
): Int = if (index in 0 until buffer.limit()) buffer.get(index).toInt() and BYTE_MASK else 0

private fun yuvToArgbPixel(
    y: Int,
    u: Int,
    v: Int,
    alpha: Int,
): Int {
    val c = (y - Y_OFFSET).coerceAtLeast(0)
    val d = u - UV_OFFSET
    val e = v - UV_OFFSET
    val r = ((YUV_Y_COEFF * c + YUV_RV_COEFF * e + YUV_ROUND) shr YUV_SHIFT).coerceIn(0, BYTE_MASK)
    val g = ((YUV_Y_COEFF * c - YUV_GU_COEFF * d - YUV_GV_COEFF * e + YUV_ROUND) shr YUV_SHIFT).coerceIn(0, BYTE_MASK)
    val b = ((YUV_Y_COEFF * c + YUV_BU_COEFF * d + YUV_ROUND) shr YUV_SHIFT).coerceIn(0, BYTE_MASK)
    return (alpha shl ALPHA_SHIFT) or (r shl RED_SHIFT) or (g shl GREEN_SHIFT) or b
}

private const val TAG = "WebmStickerDecoder"
private const val MAX_WEBM_BYTES = 2 * 1024 * 1024L
private const val BYTE_MASK = 0xFF
private const val OPAQUE_ALPHA = 255
private const val Y_OFFSET = 16
private const val UV_OFFSET = 128
private const val YUV_Y_COEFF = 298
private const val YUV_RV_COEFF = 409
private const val YUV_GU_COEFF = 100
private const val YUV_GV_COEFF = 208
private const val YUV_BU_COEFF = 516
private const val YUV_ROUND = 128
private const val YUV_SHIFT = 8
private const val ALPHA_SHIFT = 24
private const val RED_SHIFT = 16
private const val GREEN_SHIFT = 8
