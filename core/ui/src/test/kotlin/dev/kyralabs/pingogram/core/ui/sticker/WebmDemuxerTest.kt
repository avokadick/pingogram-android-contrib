package dev.kyralabs.pingogram.core.ui.sticker

import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.ByteArrayOutputStream

class WebmDemuxerTest {
    @Test
    fun `parses a VP9 WebM track with Matroska BlockAdditions alpha frames`() {
        val color0 = byteArrayOf(0x01, 0x02, 0x03)
        val alpha0 = byteArrayOf(0x0A, 0x0B)
        val color1 = byteArrayOf(0x04, 0x05)
        val webm =
            buildWebm(
                width = 512,
                height = 512,
                alphaMode = true,
                cluster =
                    concat(
                        ebmlElement(0xE7, uintBytes(0L)),
                        ebmlElement(
                            0xA0,
                            concat(
                                ebmlElement(0xA1, blockBytes(track = 1, relTime = 0, keyFrame = true, color0)),
                                ebmlElement(
                                    0x75A1,
                                    ebmlElement(
                                        0xA6,
                                        concat(
                                            ebmlElement(0xEE, uintBytes(1L)),
                                            ebmlElement(0xA5, alpha0),
                                        ),
                                    ),
                                ),
                            ),
                        ),
                        ebmlElement(0xA3, blockBytes(track = 1, relTime = 33, keyFrame = false, color1)),
                    ),
            )

        val track = WebmDemuxer.parse(webm)

        assertNotNull(track)
        checkNotNull(track)
        assertEquals(512, track.width)
        assertEquals(512, track.height)
        assertEquals("video/x-vnd.on2.vp9", track.mimeType)
        assertTrue(track.hasAlpha)
        assertEquals(30f, track.frameRate, 0.5f)
        assertEquals(2, track.frames.size)
        assertEquals(0L, track.frames[0].ptsUs)
        assertTrue(track.frames[0].isKeyFrame)
        assertArrayEquals(color0, track.frames[0].color)
        assertArrayEquals(alpha0, track.frames[0].alpha)
        assertEquals(33_000L, track.frames[1].ptsUs)
        assertFalse(track.frames[1].isKeyFrame)
        assertArrayEquals(color1, track.frames[1].color)
        assertNull(track.frames[1].alpha)
    }

    @Test
    fun `rejects non-WebM bytes and truncated headers safely`() {
        assertNull(WebmDemuxer.parse(byteArrayOf()))
        assertNull(WebmDemuxer.parse(byteArrayOf(0x1F, 0x8B.toByte(), 0x08, 0x00)))
        assertNull(WebmDemuxer.parse(byteArrayOf(0x1A, 0x45, 0xDF.toByte(), 0xA3.toByte())))
    }

    private fun buildWebm(
        width: Int,
        height: Int,
        alphaMode: Boolean,
        cluster: ByteArray,
    ): ByteArray {
        val ebmlHeader = ebmlElement(0x1A45DFA3, byteArrayOf())
        val info = ebmlElement(0x1549A966, ebmlElement(0x2AD7B1, uintBytes(1_000_000L)))
        val video =
            ebmlElement(
                0xE0,
                concat(
                    ebmlElement(0xB0, uintBytes(width.toLong())),
                    ebmlElement(0xBA, uintBytes(height.toLong())),
                    if (alphaMode) ebmlElement(0x53C0, uintBytes(1L)) else byteArrayOf(),
                ),
            )
        val trackEntry =
            ebmlElement(
                0xAE,
                concat(
                    ebmlElement(0xD7, uintBytes(1L)),
                    ebmlElement(0x83, uintBytes(1L)),
                    ebmlElement(0x86, "V_VP9".toByteArray(Charsets.US_ASCII)),
                    ebmlElement(0x23E383, uintBytes(33_333_333L)),
                    video,
                ),
            )
        val tracks = ebmlElement(0x1654AE6B, trackEntry)
        val segment = ebmlElement(0x18538067, concat(info, tracks, ebmlElement(0x1F43B675, cluster)))
        return concat(ebmlHeader, segment)
    }

    private fun blockBytes(
        track: Int,
        relTime: Int,
        keyFrame: Boolean,
        payload: ByteArray,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        out.write(0x80 or track)
        out.write((relTime shr 8) and 0xFF)
        out.write(relTime and 0xFF)
        out.write(if (keyFrame) 0x80 else 0x00)
        out.write(payload)
        return out.toByteArray()
    }

    private fun ebmlElement(
        id: Int,
        body: ByteArray,
    ): ByteArray {
        val out = ByteArrayOutputStream()
        writeId(out, id)
        writeSize(out, body.size)
        out.write(body)
        return out.toByteArray()
    }

    private fun writeId(
        out: ByteArrayOutputStream,
        id: Int,
    ) {
        when {
            id > 0xFFFFFF -> {
                out.write((id ushr 24) and 0xFF)
                out.write((id ushr 16) and 0xFF)
                out.write((id ushr 8) and 0xFF)
                out.write(id and 0xFF)
            }

            id > 0xFFFF -> {
                out.write((id ushr 16) and 0xFF)
                out.write((id ushr 8) and 0xFF)
                out.write(id and 0xFF)
            }

            id > 0xFF -> {
                out.write((id ushr 8) and 0xFF)
                out.write(id and 0xFF)
            }

            else -> {
                out.write(id and 0xFF)
            }
        }
    }

    private fun writeSize(
        out: ByteArrayOutputStream,
        size: Int,
    ) {
        if (size < 0x7F) {
            out.write(0x80 or size)
        } else {
            out.write(0x40 or ((size ushr 8) and 0x3F))
            out.write(size and 0xFF)
        }
    }

    private fun uintBytes(value: Long): ByteArray {
        val b3 = (value ushr 24).toByte()
        val b2 = (value ushr 16).toByte()
        val b1 = (value ushr 8).toByte()
        val b0 = value.toByte()
        return when {
            value <= 0xFFL -> byteArrayOf(b0)
            value <= 0xFFFFL -> byteArrayOf(b1, b0)
            value <= 0xFFFFFFL -> byteArrayOf(b2, b1, b0)
            else -> byteArrayOf(b3, b2, b1, b0)
        }
    }

    private fun concat(vararg parts: ByteArray): ByteArray {
        val out = ByteArrayOutputStream()
        parts.forEach(out::write)
        return out.toByteArray()
    }
}
