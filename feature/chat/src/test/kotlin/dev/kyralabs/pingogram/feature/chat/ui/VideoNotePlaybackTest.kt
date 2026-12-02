package dev.kyralabs.pingogram.feature.chat.ui

import android.view.TextureView
import android.view.View
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.unit.IntSize
import dev.kyralabs.pingogram.core.ui.theme.PingogramTheme
import dev.kyralabs.pingogram.feature.chat.ui.content.ContentPreviewData
import dev.kyralabs.pingogram.feature.chat.ui.content.LocalVideoNoteSurface
import dev.kyralabs.pingogram.feature.chat.ui.content.Playback
import dev.kyralabs.pingogram.feature.chat.ui.preview.ChatPreviewData
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * A round video message in the conversation plays as the player says: in the player, it shows the player's picture on
 * a surface of its own and grows to the bubble's width, and screen readers hear that it plays. Round videos have no
 * bubble, so this goes through the conversation's list, as on a phone, not the round video alone.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = COMPACT)
class VideoNotePlaybackTest {
    @get:Rule(order = 0)
    val componentActivity = ComponentActivityRegistration()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var playback by mutableStateOf<MessagePlayback?>(null)

    @Test
    fun `a playing round video in the conversation shows its surface and grows`() {
        composeRule.setContent {
            PingogramTheme(dynamicColor = false) {
                CompositionLocalProvider(LocalVideoNoteSurface provides {}) {
                    ChatScreen(state = conversation(playback), onEvent = {}, onBack = {})
                }
            }
        }
        composeRule.waitForIdle()
        val atRest = noteSize()
        assertEquals(0, textureViews())

        playback = MessagePlayback(NOTE_ID, Playback(isPlaying = true, progress = { 0f }))
        composeRule.waitForIdle()

        assertEquals("Playing", noteState())
        assertEquals("The player's surface", 1, textureViews())
        val grown = noteSize()
        assertTrue("Grown from $atRest to $grown", grown.width > atRest.width && grown.height > atRest.height)
    }

    private fun note() =
        composeRule
            .onNode(hasContentDescription(NOTE_DESCRIPTION, substring = true), useUnmergedTree = true)
            .fetchSemanticsNode()

    private fun noteSize(): IntSize = note().size

    private fun noteState(): String? = note().config.getOrNull(SemanticsProperties.StateDescription)

    /** How many `TextureView`s the window has: the round video's surface is one. */
    private fun textureViews(): Int = countTextureViews(composeRule.activity.window.decorView)

    private fun countTextureViews(view: View): Int =
        when (view) {
            is TextureView -> 1
            is ViewGroup -> (0 until view.childCount).sumOf { countTextureViews(view.getChildAt(it)) }
            else -> 0
        }

    /** A round video message received, with a reply below it, in the player as [playback] says. */
    private fun conversation(playback: MessagePlayback?): ChatUiState {
        val note =
            ChatPreviewData.bubble(
                id = NOTE_ID,
                text = "",
                time = "9:41 AM",
                content = ContentPreviewData.videoNote(minithumbnail = null, isViewed = true),
            )
        val reply = ChatPreviewData.bubble(id = NOTE_ID + 1, text = "On my way", time = "9:42 AM", isOutgoing = true)
        return ChatUiState(
            header = ChatPreviewData.privateChat.header,
            content =
                ChatContent.Content(
                    persistentListOf(reply, note),
                    reachedStart = true,
                    isLoadingOlder = false,
                    null,
                ),
            composer = ChatPreviewData.canWrite,
            playback = playback,
        )
    }

    private companion object {
        const val NOTE_ID = 1L
        const val NOTE_DESCRIPTION = "Round video message"
    }
}
