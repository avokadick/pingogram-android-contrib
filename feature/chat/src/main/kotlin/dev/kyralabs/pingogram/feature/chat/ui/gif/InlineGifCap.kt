package dev.kyralabs.pingogram.feature.chat.ui.gif

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.os.Build

/**
 * How many GIFs play in their bubbles at once (`docs/adr/0048-animated-content-plays-in-the-chat.md`): at most [MAX],
 * and [KEPT_FOR_OTHERS] fewer than the device's concurrent hardware H.264 decoders, so a phone with few keeps two for
 * the media viewer, video messages and calls. A device without a hardware H.264 decoder plays none: GIFs never fall
 * back to a software decoder.
 */
internal object InlineGifCap {
    const val MAX = 4
    const val KEPT_FOR_OTHERS = 2

    /** The cap for a device that decodes [hardwareDecoders] H.264 videos at once in hardware. */
    fun of(hardwareDecoders: Int): Int = (hardwareDecoders - KEPT_FOR_OTHERS).coerceIn(0, MAX)

    /** The device's hardware H.264 decoder playing the most videos at once, or null without one. */
    fun hardwareDecoder(): HardwareDecoder? =
        MediaCodecList(MediaCodecList.REGULAR_CODECS)
            .codecInfos
            .filter { !it.isEncoder && it.isHardware && MediaFormat.MIMETYPE_VIDEO_AVC in it.supportedTypes }
            .map { info ->
                val capabilities = info.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC)
                HardwareDecoder(info.name, capabilities.maxSupportedInstances)
            }.maxByOrNull { it.instances }
}

/** A hardware decoder by its [name], and how many videos it decodes at once. */
internal data class HardwareDecoder(
    val name: String,
    val instances: Int,
)

// Before Android 10 the platform does not say; its own software decoders are named apart, and secure ones decode
// only protected content.
private val MediaCodecInfo.isHardware: Boolean
    get() =
        !name.endsWith(SECURE) &&
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                isHardwareAccelerated && !isSoftwareOnly
            } else {
                SOFTWARE_PREFIXES.none { name.startsWith(it, ignoreCase = true) }
            }

private const val SECURE = ".secure"
private val SOFTWARE_PREFIXES = listOf("OMX.google.", "c2.android.", "c2.google.")
