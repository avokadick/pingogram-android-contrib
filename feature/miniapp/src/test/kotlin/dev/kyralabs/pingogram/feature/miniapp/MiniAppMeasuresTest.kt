package dev.kyralabs.pingogram.feature.miniapp

import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import dev.kyralabs.pingogram.core.domain.model.MiniAppTheme
import dev.kyralabs.pingogram.feature.miniapp.bridge.HapticFeedback
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppInsets
import dev.kyralabs.pingogram.feature.miniapp.bridge.PageAnswers
import dev.kyralabs.pingogram.feature.miniapp.bridge.Requested
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What the screen answers the page about its size, colors and safe areas, and how the page's haptics feel. */
@RunWith(RobolectricTestRunner::class)
class MiniAppMeasuresTest {
    private val theme = MiniAppTheme(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15)

    @Test
    fun `the viewport is the page's height in CSS pixels, expanded and stable`() {
        val answer = measured(Requested.Viewport, pageHeightPx = 2100, density = 2.625f, theme)

        assertEquals(PageAnswers.viewportChanged(800, isStateStable = true), answer)
    }

    @Test
    fun `the theme is the app's colors, and the page has no safe areas inside the screen`() {
        val none = MiniAppInsets(0, 0, 0, 0)

        assertEquals(PageAnswers.themeChanged(theme), measured(Requested.Theme, 0, 1f, theme))
        assertEquals(PageAnswers.safeAreaChanged(none), measured(Requested.SafeArea, 0, 1f, theme))
        val content = measured(Requested.ContentSafeArea, 0, 1f, theme)
        assertEquals(PageAnswers.safeAreaChanged(none, content = true), content)
    }

    @Test
    fun `haptics follow the app's own for taps, results and selections`() {
        assertEquals(HapticFeedbackType.SegmentTick, HapticFeedback.Impact(HapticFeedback.ImpactStyle.Light).type())
        assertEquals(HapticFeedbackType.LongPress, HapticFeedback.Impact(HapticFeedback.ImpactStyle.Rigid).type())
        val success = HapticFeedback.Notification(HapticFeedback.NotificationType.Success)
        assertEquals(HapticFeedbackType.Confirm, success.type())
        val warning = HapticFeedback.Notification(HapticFeedback.NotificationType.Warning)
        assertEquals(HapticFeedbackType.Reject, warning.type())
        assertEquals(HapticFeedbackType.TextHandleMove, HapticFeedback.SelectionChange.type())
    }
}
