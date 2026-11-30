package dev.kyralabs.pingogram.feature.miniapp

import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import dev.kyralabs.pingogram.core.domain.model.MiniAppTheme
import dev.kyralabs.pingogram.feature.miniapp.bridge.HapticFeedback
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppAnswer
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppInsets
import dev.kyralabs.pingogram.feature.miniapp.bridge.PageAnswers
import dev.kyralabs.pingogram.feature.miniapp.bridge.Requested
import kotlin.math.roundToInt

/**
 * The answer to what the page asked of the screen ([what]): the height it can draw in ([pageHeightPx], Android's
 * pixels, at [density]) in CSS pixels, always expanded and stable; the app's colors ([theme]); and no safe areas, as
 * the page sits inside the screen's bars and the system's, never under them.
 */
internal fun measured(
    what: Requested,
    pageHeightPx: Int,
    density: Float,
    theme: MiniAppTheme,
): MiniAppAnswer =
    when (what) {
        Requested.Viewport -> PageAnswers.viewportChanged((pageHeightPx / density).roundToInt(), isStateStable = true)
        Requested.Theme -> PageAnswers.themeChanged(theme)
        Requested.SafeArea -> PageAnswers.safeAreaChanged(NO_INSETS)
        Requested.ContentSafeArea -> PageAnswers.safeAreaChanged(NO_INSETS, content = true)
    }

private val NO_INSETS = MiniAppInsets(top = 0, bottom = 0, left = 0, right = 0)

/** The app's haptic for what the page asks to feel (`web_app_trigger_haptic_feedback`, `docs/DESIGN_SYSTEM.md` §5). */
internal fun HapticFeedback.type(): HapticFeedbackType =
    when (this) {
        is HapticFeedback.Impact -> impactType(style)
        is HapticFeedback.Notification -> notificationType(type)
        HapticFeedback.SelectionChange -> HapticFeedbackType.TextHandleMove
    }

private fun notificationType(type: HapticFeedback.NotificationType) =
    if (type == HapticFeedback.NotificationType.Success) HapticFeedbackType.Confirm else HapticFeedbackType.Reject

private fun impactType(style: HapticFeedback.ImpactStyle) =
    when (style) {
        HapticFeedback.ImpactStyle.Light, HapticFeedback.ImpactStyle.Soft -> HapticFeedbackType.SegmentTick
        HapticFeedback.ImpactStyle.Medium -> HapticFeedbackType.KeyboardTap
        HapticFeedback.ImpactStyle.Heavy, HapticFeedback.ImpactStyle.Rigid -> HapticFeedbackType.LongPress
    }
