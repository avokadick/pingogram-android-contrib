package dev.kyralabs.pingogram.feature.media.ui

import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import dev.kyralabs.pingogram.core.domain.model.ThemeMode
import dev.kyralabs.pingogram.core.ui.theme.PingogramTheme
import dev.kyralabs.pingogram.core.ui.transition.ProvideNavAnimatedVisibilityScope
import dev.kyralabs.pingogram.feature.media.ui.preview.MediaPreviewData
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * What the viewer leaves until its way in has settled (`docs/audit/smoothness-audit-2026-12.md`, F8 and F10): the
 * player's surface, and the pages beside the shown one.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = COMPACT)
class ViewerEnterTest {
    @get:Rule(order = 0)
    val componentActivity = ComponentActivityRegistration()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    /** Shows the viewer on [state] as a destination coming in, its first frame drawn and the clock held there. */
    private fun comeIn(state: MediaViewerUiState) {
        composeRule.mainClock.autoAdvance = false
        val enter = MutableTransitionState(false).apply { targetState = true }
        composeRule.setContent {
            PingogramTheme(themeMode = ThemeMode.Dark, dynamicColor = false) {
                AnimatedVisibility(visibleState = enter) {
                    ProvideNavAnimatedVisibilityScope(this) {
                        MediaViewerScreen(
                            state = state,
                            onEvent = {},
                            onBack = {},
                            videoSurface = { modifier -> Box(modifier.testTag(SURFACE)) },
                        )
                    }
                }
            }
        }
        composeRule.mainClock.advanceTimeByFrame()
    }

    private fun settle() {
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }

    @Test
    fun `the player's surface comes once the way in has settled`() {
        comeIn(MediaPreviewData.video)

        composeRule.onNodeWithTag(SURFACE, useUnmergedTree = true).assertDoesNotExist()

        settle()
        composeRule.onNodeWithTag(SURFACE, useUnmergedTree = true).assertExists()
    }

    @Test
    fun `the page beside the shown one is composed once the way in has settled`() {
        comeIn(MediaPreviewData.photo)

        nextPage().assertDoesNotExist()

        settle()
        nextPage().assertExists()
    }

    /** The page after the photo's, by its description, which starts with its kind and position. */
    private fun nextPage() =
        composeRule.onNode(hasContentDescription("4 of 120", substring = true), useUnmergedTree = true)

    private companion object {
        const val SURFACE = "video_surface"
    }
}
