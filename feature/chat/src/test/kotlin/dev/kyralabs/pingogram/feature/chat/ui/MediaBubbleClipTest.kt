package dev.kyralabs.pingogram.feature.chat.ui

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSimple
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.LayoutInfo
import androidx.compose.ui.platform.InspectableValue
import androidx.compose.ui.platform.isDebugInspectorInfoEnabled
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import dev.kyralabs.pingogram.core.domain.model.FormattedText
import dev.kyralabs.pingogram.core.ui.text.UiText
import dev.kyralabs.pingogram.core.ui.theme.PingogramTheme
import dev.kyralabs.pingogram.feature.chat.ui.content.ContentPreviewData
import dev.kyralabs.pingogram.feature.chat.ui.preview.ChatPreviewData
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Media bubbles clip without a path (`docs/PERFORMANCE.md`, "No path clips on scrolling content"): every clip their
 * layers set is a rect or a round rect with one radius all round, which Android clips analytically. Compose hands
 * Android any other outline as a path, which the GPU turns into a mask on every draw. The conversation shows media
 * bubbles in every grouped position on both sides, under a header and above a caption, an album and a video.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = COMPACT)
class MediaBubbleClipTest {
    @get:Rule(order = 0)
    val componentActivity = ComponentActivityRegistration()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Before
    fun inspect() {
        isDebugInspectorInfoEnabled = true
    }

    @After
    fun stopInspecting() {
        isDebugInspectorInfoEnabled = false
    }

    @Test
    fun `media bubbles clip only to rects and round rects with one radius`() {
        composeRule.setContent {
            PingogramTheme(dynamicColor = false) { ChatScreen(state = conversation(), onEvent = {}, onBack = {}) }
        }
        composeRule.waitForIdle()

        val clips = clipOutlines()

        val paths = clips.filterNot { it.isAnalytic() }
        assertEquals("Clips Android gets as a path: $paths", emptyList<Outline>(), paths)
        // The media's round corners are clipped, so this checks something.
        assertTrue(clips.count { it is Outline.Rounded } >= ROUNDED_AT_LEAST)
    }

    /** The outline of every clipping layer on screen, at its node's size. */
    private fun clipOutlines(): List<Outline> {
        val root = composeRule.onRoot(useUnmergedTree = true).fetchSemanticsNode()
        val density = root.layoutInfo.density
        val direction = root.layoutInfo.layoutDirection
        return layoutNodes(root).flatMap { node ->
            node.getModifierInfo().mapNotNull { info ->
                val layer = (info.modifier as? InspectableValue)?.takeIf { it.nameFallback == "graphicsLayer" }
                val properties = layer?.inspectableElements?.associate { it.name to it.value }.orEmpty()
                val shape = properties["shape"] as? Shape
                if (properties["clip"] == true && shape != null) {
                    shape.createOutline(Size(node.width.toFloat(), node.height.toFloat()), direction, density)
                } else {
                    null
                }
            }
        }
    }

    /** Every layout node from [root]'s semantics nodes up to the root, each once. */
    private fun layoutNodes(root: SemanticsNode): Collection<LayoutInfo> {
        val nodes = LinkedHashMap<LayoutInfo, Unit>()

        fun visit(node: SemanticsNode) {
            var info: LayoutInfo? = node.layoutInfo
            while (info != null && info !in nodes) {
                nodes[info] = Unit
                info = info.parentInfo
            }
            node.children.forEach(::visit)
        }
        visit(root)
        return nodes.keys
    }

    private fun Outline.isAnalytic(): Boolean =
        when (this) {
            is Outline.Rectangle -> true
            is Outline.Rounded -> roundRect.isSimple
            is Outline.Generic -> false
        }

    /**
     * Media bubbles on both sides, first, middle and last of a group, with a sender's name above (a header) and a
     * caption below, an album and a video.
     */
    private fun conversation(): ChatUiState {
        val photo = ContentPreviewData.photo(minithumbnail = null)
        val captioned = photo.copy(caption = FormattedText(CAPTION, persistentListOf()))
        val album = ContentPreviewData.album(count = 3, minithumbnail = null)

        fun bubble(
            id: Long,
            isOutgoing: Boolean,
            position: GroupPosition,
            caption: Boolean = false,
        ) = ChatPreviewData.bubble(
            id = id,
            text = if (caption) CAPTION else "",
            time = "9:41 AM",
            isOutgoing = isOutgoing,
            sender = UiText.Plain("Ada"),
            senderId = 2,
            groupChat = true,
            position = position,
            content = if (caption) captioned else photo,
        )
        val bubbles =
            listOf(
                bubble(1, isOutgoing = false, GroupPosition.First),
                bubble(2, isOutgoing = false, GroupPosition.Middle, caption = true),
                bubble(3, isOutgoing = false, GroupPosition.Last),
                bubble(4, isOutgoing = true, GroupPosition.First, caption = true),
                bubble(5, isOutgoing = true, GroupPosition.Middle),
                bubble(6, isOutgoing = true, GroupPosition.Last),
                ChatPreviewData.bubble(
                    7,
                    "",
                    time = "9:42 AM",
                    isOutgoing = true,
                    content = album.first(),
                    album = MessageAlbum(id = 9, messageIds = persistentListOf(7L, 8L, 9L), album),
                ),
                ChatPreviewData.bubble(
                    10,
                    "",
                    time = "9:43 AM",
                    content = ContentPreviewData.video(minithumbnail = null),
                ),
            )
        return ChatUiState(
            header = ChatPreviewData.privateChat.header,
            content =
                ChatContent.Content(
                    bubbles.reversed().toImmutableList(),
                    reachedStart = true,
                    isLoadingOlder = false,
                    null,
                ),
            composer = ChatPreviewData.canWrite,
        )
    }

    private companion object {
        const val CAPTION = "From the ferry"

        /** A few media corners at least: the first bubbles on screen alone have a dozen. */
        const val ROUNDED_AT_LEAST = 4
    }
}
