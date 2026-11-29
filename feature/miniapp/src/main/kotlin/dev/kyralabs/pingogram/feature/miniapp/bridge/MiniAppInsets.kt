package dev.kyralabs.pingogram.feature.miniapp.bridge

/** The insets a Mini App keeps clear, in CSS pixels (`safe_area_changed`, `content_safe_area_changed`). */
data class MiniAppInsets(
    val top: Int,
    val bottom: Int,
    val left: Int,
    val right: Int,
)
