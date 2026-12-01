package dev.kyralabs.pingogram.core.ui.sticker

import kotlin.math.roundToLong

/** A video track parsed from a WebM sticker file, with its compressed color (and optional alpha) frames. */
internal data class WebmTrack(
    val width: Int,
    val height: Int,
    val mimeType: String,
    val hasAlpha: Boolean,
    val frameRate: Float,
    val frames: List<WebmPacket>,
)

/** One compressed video frame from a WebM cluster: presentation time in microseconds, keyframe flag, color, alpha. */
internal class WebmPacket(
    val ptsUs: Long,
    val isKeyFrame: Boolean,
    val color: ByteArray,
    val alpha: ByteArray?,
)

/**
 * Minimal pure-Kotlin EBML/WebM demuxer for Telegram video stickers (VP9/VP8 with optional Matroska `AlphaMode=1`
 * alpha frames carried in `BlockAdditions`/`BlockMore`).
 */
@Suppress("TooManyFunctions") // One small helper per Matroska/WebM container element.
internal object WebmDemuxer {
    private const val ID_EBML = 0x1A45DFA3L
    private const val ID_SEGMENT = 0x18538067L
    private const val ID_INFO = 0x1549A966L
    private const val ID_TIMESTAMP_SCALE = 0x2AD7B1L
    private const val ID_TRACKS = 0x1654AE6BL
    private const val ID_TRACK_ENTRY = 0xAEL
    private const val ID_TRACK_NUMBER = 0xD7L
    private const val ID_TRACK_TYPE = 0x83L
    private const val ID_CODEC_ID = 0x86L
    private const val ID_DEFAULT_DURATION = 0x23E383L
    private const val ID_VIDEO = 0xE0L
    private const val ID_PIXEL_WIDTH = 0xB0L
    private const val ID_PIXEL_HEIGHT = 0xBAL
    private const val ID_ALPHA_MODE = 0x53C0L
    private const val ID_CLUSTER = 0x1F43B675L
    private const val ID_CLUSTER_TIMESTAMP = 0xE7L
    private const val ID_SIMPLE_BLOCK = 0xA3L
    private const val ID_BLOCK_GROUP = 0xA0L
    private const val ID_BLOCK = 0xA1L
    private const val ID_REFERENCE_BLOCK = 0xFBL
    private const val ID_BLOCK_ADDITIONS = 0x75A1L
    private const val ID_BLOCK_MORE = 0xA6L
    private const val ID_BLOCK_ADD_ID = 0xEEL
    private const val ID_BLOCK_ADDITIONAL = 0xA5L
    private const val ID_SEEK_HEAD = 0x114D9B74L
    private const val ID_CUES = 0x1C53BB6BL
    private const val ID_TAGS = 0x1254C367L

    private const val TRACK_TYPE_VIDEO = 1L
    private const val DEFAULT_TIMESTAMP_SCALE_NS = 1_000_000L
    private const val DEFAULT_FRAME_RATE = 30f
    private const val MIN_FRAME_RATE = 1f
    private const val MAX_FRAME_RATE = 60f
    private const val NANOS_PER_SECOND = 1_000_000_000.0
    private const val NANOS_PER_MICRO = 1_000L
    private const val MICROS_PER_SECOND = 1_000_000f
    private const val MAX_DIMENSION = 2048
    private const val MAX_FRAMES = 300
    private const val MAGIC_BYTES = 4
    private const val MAGIC_IDX_3 = 3
    private const val BLOCK_HEADER_BYTES = 3
    private const val KEYFRAME_FLAG = 0x80
    private const val LACING_MASK = 0x03
    private const val BITS_PER_BYTE = 8
    private const val BYTE_MASK = 0xFF
    private const val EBML_MAGIC_0 = 0x1A.toByte()
    private const val EBML_MAGIC_1 = 0x45.toByte()
    private const val EBML_MAGIC_2 = 0xDF.toByte()
    private const val EBML_MAGIC_3 = 0xA3.toByte()

    /** Fast check for the 4-byte EBML/WebM header. */
    fun hasWebmMagic(bytes: ByteArray): Boolean =
        bytes.size >= MAGIC_BYTES &&
            bytes[0] == EBML_MAGIC_0 &&
            bytes[1] == EBML_MAGIC_1 &&
            bytes[2] == EBML_MAGIC_2 &&
            bytes[MAGIC_IDX_3] == EBML_MAGIC_3

    /** Parses [bytes] into a [WebmTrack], or null if it is not a supported WebM video track. */
    fun parse(bytes: ByteArray): WebmTrack? {
        if (!hasWebmMagic(bytes)) return null
        val reader = EbmlReader(bytes)
        val state = ParseState()
        while (reader.hasRemaining(bytes.size)) {
            val header = reader.readElementHeader(bytes.size) ?: break
            when (header.id) {
                ID_EBML -> reader.pos = header.end
                ID_SEGMENT -> parseSegment(reader, header.end, state)
                else -> reader.pos = header.end
            }
        }
        return state.build()
    }

    private fun parseSegment(
        reader: EbmlReader,
        end: Int,
        state: ParseState,
    ) {
        while (reader.hasRemaining(end)) {
            val header = reader.readElementHeader(end) ?: break
            when (header.id) {
                ID_INFO -> parseInfo(reader, header.end, state)
                ID_TRACKS -> parseTracks(reader, header.end, state)
                ID_CLUSTER -> parseCluster(reader, header.end, state)
                else -> reader.pos = header.end
            }
        }
    }

    private fun parseInfo(
        reader: EbmlReader,
        end: Int,
        state: ParseState,
    ) {
        while (reader.hasRemaining(end)) {
            val header = reader.readElementHeader(end) ?: break
            if (header.id == ID_TIMESTAMP_SCALE) {
                state.timestampScaleNs = reader.readUnsignedInt(header.size).coerceAtLeast(1L)
            } else {
                reader.pos = header.end
            }
        }
    }

    private fun parseTracks(
        reader: EbmlReader,
        end: Int,
        state: ParseState,
    ) {
        while (reader.hasRemaining(end)) {
            val header = reader.readElementHeader(end) ?: break
            if (header.id == ID_TRACK_ENTRY && state.videoTrackNumber == null) {
                parseTrackEntry(reader, header.end, state)
            } else {
                reader.pos = header.end
            }
        }
    }

    private fun parseTrackEntry(
        reader: EbmlReader,
        end: Int,
        state: ParseState,
    ) {
        var trackNumber = 0L
        var trackType = 0L
        var codecId = ""
        var defaultDurationNs = 0L
        var videoInfo = VideoInfo(width = 0, height = 0, alphaMode = 0L)

        while (reader.hasRemaining(end)) {
            val header = reader.readElementHeader(end) ?: break
            when (header.id) {
                ID_TRACK_NUMBER -> trackNumber = reader.readUnsignedInt(header.size)
                ID_TRACK_TYPE -> trackType = reader.readUnsignedInt(header.size)
                ID_CODEC_ID -> codecId = reader.readAscii(header.size)
                ID_DEFAULT_DURATION -> defaultDurationNs = reader.readUnsignedInt(header.size)
                ID_VIDEO -> videoInfo = parseVideoInfo(reader, header.end)
                else -> reader.pos = header.end
            }
        }

        val mimeType = mimeTypeFor(codecId)
        if (trackType == TRACK_TYPE_VIDEO && trackNumber > 0L && mimeType != null) {
            state.videoTrackNumber = trackNumber
            state.mimeType = mimeType
            state.width = videoInfo.width
            state.height = videoInfo.height
            state.hasAlpha = videoInfo.alphaMode == 1L
            state.defaultDurationNs = defaultDurationNs
        }
    }

    private fun parseVideoInfo(
        reader: EbmlReader,
        end: Int,
    ): VideoInfo {
        var width = 0
        var height = 0
        var alphaMode = 0L
        while (reader.hasRemaining(end)) {
            val vh = reader.readElementHeader(end) ?: break
            when (vh.id) {
                ID_PIXEL_WIDTH -> width = reader.readUnsignedInt(vh.size).toInt()
                ID_PIXEL_HEIGHT -> height = reader.readUnsignedInt(vh.size).toInt()
                ID_ALPHA_MODE -> alphaMode = reader.readUnsignedInt(vh.size)
                else -> reader.pos = vh.end
            }
        }
        return VideoInfo(width = width, height = height, alphaMode = alphaMode)
    }

    private fun mimeTypeFor(codecId: String): String? =
        when (codecId) {
            "V_VP9" -> "video/x-vnd.on2.vp9"
            "V_VP8" -> "video/x-vnd.on2.vp8"
            else -> null
        }

    private fun parseCluster(
        reader: EbmlReader,
        end: Int,
        state: ParseState,
    ) {
        val videoTrack =
            state.videoTrackNumber ?: run {
                reader.pos = end
                return
            }
        var clusterTimecode = 0L
        var endedEarly = false
        while (!endedEarly && reader.hasRemaining(end) && state.frames.size < MAX_FRAMES) {
            val elemStart = reader.pos
            val header = reader.readElementHeader(end)
            if (header == null) {
                endedEarly = true
            } else {
                when (header.id) {
                    ID_CLUSTER, ID_CUES, ID_TAGS, ID_INFO, ID_TRACKS, ID_SEEK_HEAD -> {
                        // Unknown-size cluster ended at the next top-level Segment element.
                        reader.pos = elemStart
                        endedEarly = true
                    }

                    ID_CLUSTER_TIMESTAMP -> {
                        clusterTimecode = reader.readUnsignedInt(header.size)
                    }

                    ID_SIMPLE_BLOCK -> {
                        val blockBytes = reader.readBytes(header.size)
                        parseBlock(
                            block = blockBytes,
                            videoTrack = videoTrack,
                            clusterTimecode = clusterTimecode,
                            timestampScaleNs = state.timestampScaleNs,
                            alpha = null,
                            forceKeyFrame = state.frames.isEmpty(),
                        )?.let(state.frames::add)
                    }

                    ID_BLOCK_GROUP -> {
                        parseBlockGroup(reader, header.end, videoTrack, clusterTimecode, state)
                    }

                    else -> {
                        reader.pos = header.end
                    }
                }
            }
        }
        if (!endedEarly) reader.pos = end
    }

    private fun parseBlockGroup(
        reader: EbmlReader,
        end: Int,
        videoTrack: Long,
        clusterTimecode: Long,
        state: ParseState,
    ) {
        var blockBytes: ByteArray? = null
        var alphaBytes: ByteArray? = null
        var hasReferenceBlock = false
        while (reader.hasRemaining(end)) {
            val header = reader.readElementHeader(end) ?: break
            when (header.id) {
                ID_BLOCK -> {
                    blockBytes = reader.readBytes(header.size)
                }

                ID_REFERENCE_BLOCK -> {
                    hasReferenceBlock = true
                    reader.pos = header.end
                }

                ID_BLOCK_ADDITIONS -> {
                    alphaBytes = parseBlockAdditions(reader, header.end)
                }

                else -> {
                    reader.pos = header.end
                }
            }
        }
        val rawBlock = blockBytes ?: return
        if (alphaBytes != null) state.hasAlpha = true
        parseBlock(
            block = rawBlock,
            videoTrack = videoTrack,
            clusterTimecode = clusterTimecode,
            timestampScaleNs = state.timestampScaleNs,
            alpha = alphaBytes,
            forceKeyFrame = !hasReferenceBlock || state.frames.isEmpty(),
        )?.let(state.frames::add)
    }

    private fun parseBlockAdditions(
        reader: EbmlReader,
        end: Int,
    ): ByteArray? {
        var alpha: ByteArray? = null
        while (reader.hasRemaining(end)) {
            val header = reader.readElementHeader(end) ?: break
            if (header.id == ID_BLOCK_MORE) {
                parseBlockMore(reader, header.end)?.let { alpha = it }
            } else {
                reader.pos = header.end
            }
        }
        return alpha
    }

    private fun parseBlockMore(
        reader: EbmlReader,
        end: Int,
    ): ByteArray? {
        var addId = 1L
        var data: ByteArray? = null
        while (reader.hasRemaining(end)) {
            val mh = reader.readElementHeader(end) ?: break
            when (mh.id) {
                ID_BLOCK_ADD_ID -> addId = reader.readUnsignedInt(mh.size)
                ID_BLOCK_ADDITIONAL -> data = reader.readBytes(mh.size)
                else -> reader.pos = mh.end
            }
        }
        return data?.takeIf { addId == 1L }
    }

    @Suppress("LongParameterList") // Raw Matroska block bytes plus its cluster context.
    private fun parseBlock(
        block: ByteArray,
        videoTrack: Long,
        clusterTimecode: Long,
        timestampScaleNs: Long,
        alpha: ByteArray?,
        forceKeyFrame: Boolean = false,
    ): WebmPacket? {
        val r = EbmlReader(block)
        val trackNum = r.readVintValue(block.size)
        if (trackNum != videoTrack || r.pos + BLOCK_HEADER_BYTES > block.size) return null
        val relHigh = block[r.pos].toInt() shl BITS_PER_BYTE
        val relLow = block[r.pos + 1].toInt() and BYTE_MASK
        val relTime = (relHigh or relLow).toShort().toLong()
        val flags = block[r.pos + 2].toInt() and BYTE_MASK
        r.pos += BLOCK_HEADER_BYTES
        val lacing = (flags ushr 1) and LACING_MASK
        return if (lacing != 0 || r.pos >= block.size) {
            null
        } else {
            val isKeyFrame = forceKeyFrame || (flags and KEYFRAME_FLAG) != 0
            val ptsNs = (clusterTimecode + relTime).coerceAtLeast(0L) * timestampScaleNs
            val payload = block.copyOfRange(r.pos, block.size)
            WebmPacket(ptsUs = ptsNs / NANOS_PER_MICRO, isKeyFrame = isKeyFrame, color = payload, alpha = alpha)
        }
    }

    private data class VideoInfo(
        val width: Int,
        val height: Int,
        val alphaMode: Long,
    )

    private class ParseState {
        var timestampScaleNs: Long = DEFAULT_TIMESTAMP_SCALE_NS
        var videoTrackNumber: Long? = null
        var mimeType: String? = null
        var width: Int = 0
        var height: Int = 0
        var hasAlpha: Boolean = false
        var defaultDurationNs: Long = 0L
        val frames = ArrayList<WebmPacket>()

        fun build(): WebmTrack? {
            val mime = mimeType
            val valid = mime != null && width in 1..MAX_DIMENSION && height in 1..MAX_DIMENSION && frames.isNotEmpty()
            return if (!valid) {
                null
            } else {
                WebmTrack(
                    width = width,
                    height = height,
                    mimeType = checkNotNull(mime),
                    hasAlpha = hasAlpha && frames.any { it.alpha != null },
                    frameRate = computeFrameRate(),
                    frames = frames,
                )
            }
        }

        private fun computeFrameRate(): Float {
            val fromDuration =
                if (defaultDurationNs > 0L) {
                    (NANOS_PER_SECOND / defaultDurationNs.toDouble()).toFloat()
                } else {
                    null
                }
            val fromTimestamps =
                if (fromDuration == null && frames.size >= 2) {
                    val totalUs = (frames.last().ptsUs - frames.first().ptsUs).coerceAtLeast(0L)
                    if (totalUs > 0L) {
                        val avgUs = totalUs.toDouble() / (frames.size - 1)
                        MICROS_PER_SECOND / avgUs.roundToLong().coerceAtLeast(1L)
                    } else {
                        null
                    }
                } else {
                    null
                }
            return (fromDuration ?: fromTimestamps ?: DEFAULT_FRAME_RATE).coerceIn(MIN_FRAME_RATE, MAX_FRAME_RATE)
        }
    }
}

private data class ElementHeader(
    val id: Long,
    val size: Int,
    val end: Int,
)

/** Low-allocation reader for EBML variable-length integers and element headers. */
private class EbmlReader(
    private val data: ByteArray,
) {
    var pos: Int = 0

    fun hasRemaining(limit: Int): Boolean = pos < limit && pos < data.size

    fun readElementHeader(limit: Int): ElementHeader? {
        val id = readElementId(limit)
        val rawSize = if (id != null) readVintSize(limit) else null
        return if (id == null || rawSize == null) {
            null
        } else {
            val end =
                if (rawSize < 0L) {
                    limit
                } else {
                    (pos.toLong() + rawSize).coerceAtMost(limit.toLong()).toInt()
                }
            ElementHeader(id = id, size = (end - pos).coerceAtLeast(0), end = end)
        }
    }

    fun readVintValue(limit: Int): Long? = readVintSize(limit)?.takeIf { it >= 0L }

    fun readUnsignedInt(size: Int): Long {
        val count = size.coerceAtMost(MAX_VINT_SIZE_LEN).coerceAtMost(data.size - pos)
        var value = 0L
        for (i in 0 until count) {
            value = (value shl BITS_PER_BYTE) or (data[pos + i].toLong() and LONG_BYTE_MASK)
        }
        pos = (pos + size).coerceAtMost(data.size)
        return value
    }

    fun readAscii(size: Int): String {
        val count = size.coerceAtMost(data.size - pos)
        val result = String(data, pos, count, Charsets.US_ASCII)
        pos += count
        return result
    }

    fun readBytes(size: Int): ByteArray {
        val count = size.coerceAtMost(data.size - pos)
        val out = data.copyOfRange(pos, pos + count)
        pos += count
        return out
    }

    private fun readElementId(limit: Int): Long? {
        val first = if (pos < limit) data[pos].toInt() and BYTE_MASK else return null
        val length = vintLength(first, maxLen = MAX_VINT_ID_LEN)
        return if (length == null || pos + length > limit) {
            null
        } else {
            var value = first.toLong()
            for (i in 1 until length) {
                value = (value shl BITS_PER_BYTE) or (data[pos + i].toLong() and LONG_BYTE_MASK)
            }
            pos += length
            value
        }
    }

    /** Returns the VINT size, or -1L for an unknown-size (all data bits = 1) element. */
    private fun readVintSize(limit: Int): Long? {
        val first = if (pos < limit) data[pos].toInt() and BYTE_MASK else return null
        val length = vintLength(first, maxLen = MAX_VINT_SIZE_LEN)
        return if (length == null || pos + length > limit) {
            null
        } else {
            val mask = (1 shl (BITS_PER_BYTE - length)) - 1
            var value = (first and mask).toLong()
            var allOnes = value == mask.toLong()
            for (i in 1 until length) {
                val b = data[pos + i].toInt() and BYTE_MASK
                if (b != BYTE_MASK) allOnes = false
                value = (value shl BITS_PER_BYTE) or b.toLong()
            }
            pos += length
            if (allOnes) -1L else value
        }
    }

    private fun vintLength(
        firstByte: Int,
        maxLen: Int,
    ): Int? {
        var result: Int? = null
        if (firstByte != 0) {
            var mask = TOP_BIT_MASK
            for (len in 1..maxLen) {
                if ((firstByte and mask) != 0) {
                    result = len
                    break
                }
                mask = mask ushr 1
            }
        }
        return result
    }

    private companion object {
        const val BITS_PER_BYTE = 8
        const val BYTE_MASK = 0xFF
        const val LONG_BYTE_MASK = 0xFFL
        const val TOP_BIT_MASK = 0x80
        const val MAX_VINT_ID_LEN = 4
        const val MAX_VINT_SIZE_LEN = 8
    }
}
