package dev.kyralabs.pingogram.feature.profile.ui

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.text.TextLayoutResult
import dev.kyralabs.pingogram.core.ui.component.windowMargin
import dev.kyralabs.pingogram.core.ui.theme.PingogramTheme
import dev.kyralabs.pingogram.feature.profile.ui.preview.ProfilePreviewData
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import dev.kyralabs.pingogram.core.ui.R as UiR

/**
 * A bot's four action pills (Message, Open app, Mute, Share; owner decision 2026-12-01) never with a label cut off or
 * broken: on a 360 dp phone they stack, as "Message" needs about 63 dp and a quarter of the row leaves 60 dp for a
 * label; on a 411 dp one they share the row; from 150% font they stack; in German, whose labels run long, they stack.
 * Pingogram has no German translation yet, so the German row is built from the pills themselves.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = NARROW)
class ProfileActionPillsTest {
    @get:Rule(order = 0)
    val componentActivity = ComponentActivityRegistration()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun `at 360 dp the four pills stack, as Message needs more than a quarter of the row`() {
        showBot()

        assertWhole(ENGLISH)
        assertTrue(stacked(ENGLISH))
    }

    @Test
    @Config(qualifiers = COMPACT)
    fun `at 411 dp the four pills share one row, every label whole`() {
        showBot()

        assertWhole(ENGLISH)
        assertTrue(inOneRow(ENGLISH))
    }

    @Test
    @Config(fontScale = 1.5f)
    fun `from one and a half times the font size the pills stack, every label whole`() {
        showBot()

        assertWhole(ENGLISH)
        assertTrue(stacked(ENGLISH))
    }

    @Test
    @Config(fontScale = 2f)
    fun `at twice the font size the pills stack, every label whole`() {
        showBot()

        assertWhole(ENGLISH)
        assertTrue(stacked(ENGLISH))
    }

    @Test
    fun `German labels stay whole at 360 dp, the pills stacking rather than cutting one`() {
        showGerman()

        assertWhole(GERMAN)
        assertTrue(stacked(GERMAN))
    }

    @Test
    @Config(fontScale = 1.5f)
    fun `German labels stay whole at one and a half times the font size`() {
        showGerman()

        assertWhole(GERMAN)
        assertTrue(stacked(GERMAN))
    }

    @Test
    @Config(fontScale = 2f)
    fun `German labels stay whole at twice the font size`() {
        showGerman()

        assertWhole(GERMAN)
        assertTrue(stacked(GERMAN))
    }

    @Test
    fun `screen readers hear Open app with the bot's name`() {
        showBot()

        val node = composeRule.onNode(hasClickAction() and hasContentDescription("Open app", substring = true))
        val description = node.fetchSemanticsNode().config[SemanticsProperties.ContentDescription].single()
        assertEquals("Open app, Sticker Finder", description.filterNot { it in BIDI_ISOLATES })
    }

    private fun showBot() {
        val bot = ProfilePreviewData.bot
        val state = bot.copy(actions = bot.actions.copy(miniAppBotName = "Sticker Finder"))
        composeRule.setContent {
            PingogramTheme(dynamicColor = false) {
                ProfileScreen(
                    gridState = rememberLazyGridState(),
                    state = state,
                    media = ProfilePreviewData.media,
                    onEvent = {},
                    onMediaEvent = {},
                    onBack = {},
                    mediaActions = SharedMediaActions({ _, _ -> }, { _, _ -> }, {}),
                )
            }
        }
    }

    /** The German pills as the profile lays them out: the window's margin on each side, Message the primary. */
    private fun showGerman() {
        composeRule.setContent {
            PingogramTheme(dynamicColor = false) {
                Box(Modifier.padding(horizontal = windowMargin())) {
                    ActionPillRow {
                        GERMAN.forEachIndexed { index, label ->
                            ActionPill(
                                icon = UiR.drawable.ic_bot_app,
                                label = label,
                                onClick = {},
                                primary = index == 0,
                            )
                        }
                    }
                }
            }
        }
    }

    /**
     * Each of [labels] drawn whole on one line: its node at least as wide as its text on one line, and no taller than
     * that line. (The text's own layout is measured at the row's full width, so its overflow flags say nothing here.)
     */
    private fun assertWhole(labels: List<String>) {
        labels.forEach { label ->
            val layouts = mutableListOf<TextLayoutResult>()
            val node = composeRule.onNodeWithText(label, useUnmergedTree = true).fetchSemanticsNode()
            node.config[SemanticsActions.GetTextLayoutResult].action?.invoke(layouts)
            val line = layouts.single()
            val textWidth = line.getLineRight(0) - line.getLineLeft(0)
            val lineHeight = line.getLineBottom(0) - line.getLineTop(0)
            // A pixel for rounding the text's width to whole pixels; a label cut short lacks a letter or more.
            assertTrue("$label cut: ${node.size.width} < $textWidth", node.size.width + 1 >= textWidth)
            assertTrue("$label on two lines: ${node.size.height} > $lineHeight", node.size.height <= lineHeight + 1)
        }
    }

    private fun boundsOf(label: String) = composeRule.onNodeWithText(label).fetchSemanticsNode().boundsInRoot

    /** The pills of [labels] side by side, one after the other on the same line. */
    private fun inOneRow(labels: List<String>): Boolean {
        val bounds = labels.map(::boundsOf)
        return bounds.all { it.top == bounds.first().top } && bounds.zipWithNext().all { (a, b) -> a.right < b.left }
    }

    /** The pills of [labels] one under the other, each as wide as the row. */
    private fun stacked(labels: List<String>): Boolean {
        val bounds = labels.map(::boundsOf)
        return bounds.all { it.width == bounds.first().width } &&
            bounds.zipWithNext().all { (a, b) -> a.bottom < b.top }
    }

    private companion object {
        val ENGLISH = listOf("Message", "Open app", "Unmute", "Share")
        val GERMAN = listOf("Nachricht", "App öffnen", "Stummschalten", "Teilen")
        const val BIDI_ISOLATES = "⁨⁩"
    }
}
