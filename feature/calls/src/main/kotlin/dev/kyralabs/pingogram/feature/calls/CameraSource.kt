package dev.kyralabs.pingogram.feature.calls

import dev.kyralabs.pingogram.feature.calls.engine.CallCamera
import dev.kyralabs.pingogram.feature.calls.engine.VideoQuality

/** The camera a call (or a voice chat) sends and the most it sends. */
internal data class CameraSource(
    val camera: CallCamera,
    val quality: VideoQuality,
)
