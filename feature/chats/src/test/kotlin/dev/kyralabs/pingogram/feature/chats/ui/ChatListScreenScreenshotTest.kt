package dev.kyralabs.pingogram.feature.chats.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import com.github.takahirom.roborazzi.ExperimentalRoborazziApi
import com.github.takahirom.roborazzi.captureScreenRoboImage
import dev.kyralabs.pingogram.core.domain.repository.FolderTabStyle
import dev.kyralabs.pingogram.core.ui.component.LoadingIndicatorDelay
import dev.kyralabs.pingogram.feature.chats.ui.preview.ChatListPreviewData
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Goldens of every chat list state on a compact phone (`docs/TESTING.md`), light and dark: chats with and without
 * folder tabs, rows in all their looks, the archive row, selection mode with its toolbar, the connection pill, loading,
 * empty and error; the archive with chats and empty; the delete dialogs (`docs/DESIGN_SYSTEM.md` §13.3). Brand
 * colors, so goldens do not depend on a wallpaper.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(qualifiers = COMPACT)
class ChatListScreenScreenshotTest(
    private val stateName: String,
) {
    @get:Rule(order = 0)
    val componentActivity = ComponentActivityRegistration()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun light() = capture(ScreenshotVariant.Light)

    @Test
    fun dark() = capture(ScreenshotVariant.Dark)

    @Test
    fun amoled() = captureAudit(ScreenshotVariant.Amoled)

    @Test
    fun highContrast() = captureAudit(ScreenshotVariant.HighContrast)

    @Test
    fun rtl() = captureAudit(ScreenshotVariant.Rtl)

    @Test
    @Config(qualifiers = MEDIUM)
    fun medium() = captureAudit(ScreenshotVariant.Medium)

    /**
     * At 200% font scale (`REQUIREMENTS.md` §6.3): the selection's bars, the connection pill, the folder tabs and the
     * archive row grow, never clip.
     */
    @Test
    @Config(fontScale = FONT_SCALE_200)
    fun fontScale200() {
        assumeTrue(
            stateName in
                setOf("selecting", "connecting", "contentWithFolders", "archiveRow", "communities", "keywordAlerts"),
        )
        capture(ScreenshotVariant.Light, "fontScale200")
    }

    /** At 200% font scale in the dark theme: the header's buttons keep their badges whole, over their top end. */
    @Test
    @Config(fontScale = FONT_SCALE_200)
    fun fontScale200Dark() {
        assumeTrue(stateName == "contentWithFolders")
        capture(ScreenshotVariant.Dark, "fontScale200Dark")
    }

    /** With Appearance → Chat list → "Edit folders button" off, the folder row ends at the tabs (owner, 2026-11-07). */
    @Test
    fun withoutEditFoldersButton() {
        assumeTrue(stateName == "contentWithFolders")
        capture(ScreenshotVariant.Light, "withoutEditFoldersButton", ChatSwipes(editFoldersButton = false))
    }

    /** With Appearance → Chat list → "Chat type icons" off, the rows show no group or channel symbol. */
    @Test
    fun withoutChatTypeIcons() {
        assumeTrue(stateName == "content")
        capture(ScreenshotVariant.Light, "withoutChatTypeIcons", ChatSwipes(chatTypeIcons = false))
    }

    /** The folder bar with Appearance → Chat list → "Folder tabs" at "Icons and names". */
    @Test
    fun folderTabsWithIcons() {
        assumeTrue(stateName == "contentWithFolders")
        capture(ScreenshotVariant.Light, "folderTabsWithIcons", ChatSwipes(folderTabStyle = FolderTabStyle.IconAndText))
    }

    /** The folder bar with "Folder tabs" at "Icons": the selected tab keeps its name, the others their count. */
    @Test
    fun folderTabsIconsOnly() {
        assumeTrue(stateName == "contentWithFolders")
        capture(ScreenshotVariant.Dark, "folderTabsIconsOnly", ChatSwipes(folderTabStyle = FolderTabStyle.Icon))
    }

    /** The folder bar with "Unread counters" off (REQUIREMENTS.md FR-X10): names only, light and dark. */
    @Test
    fun folderTabsWithoutCountersLight() {
        assumeTrue(stateName == "contentWithFolders")
        capture(ScreenshotVariant.Light, "folderTabsWithoutCountersLight", ChatSwipes(folderCounters = false))
    }

    @Test
    fun folderTabsWithoutCountersDark() {
        assumeTrue(stateName == "contentWithFolders")
        capture(ScreenshotVariant.Dark, "folderTabsWithoutCountersDark", ChatSwipes(folderCounters = false))
    }

    /** The folder bar with "Folder tabs" at "Icons" and no counters: no badges on the icons. */
    @Test
    fun folderTabsIconsOnlyWithoutCounters() {
        assumeTrue(stateName == "contentWithFolders")
        capture(
            ScreenshotVariant.Light,
            "folderTabsIconsOnlyWithoutCounters",
            ChatSwipes(folderTabStyle = FolderTabStyle.Icon, folderCounters = false),
        )
    }

    /**
     * "Compact chat list" on (`REQUIREMENTS.md` FR-X19): smaller avatars on one-line rows, the preview after the name;
     * the other goldens show it off, its default.
     */
    @Test
    fun compactLight() {
        assumeTrue(stateName == "content")
        capture(ScreenshotVariant.Light, "compactLight", ChatSwipes(compact = true))
    }

    @Test
    fun compactDark() {
        assumeTrue(stateName == "content")
        capture(ScreenshotVariant.Dark, "compactDark", ChatSwipes(compact = true))
    }

    @Test
    @Config(fontScale = FONT_SCALE_200)
    fun compactFontScale200() {
        assumeTrue(stateName == "content")
        capture(ScreenshotVariant.Light, "compactFontScale200", ChatSwipes(compact = true))
    }

    /** The header's Catch-up chip after the status line, from five chats to catch up on (owner decision 2026-11-15). */
    @Test
    fun catchUpChip() {
        assumeTrue(stateName == "contentWithFolders")
        capture(ScreenshotVariant.Light, "catchUpChip", summary = ChatListPreviewData.summary.copy(catchUpChats = 12))
    }

    /** The chip in dark theme and at twice the font size, where the counts give way to it. */
    @Test
    @Config(fontScale = FONT_SCALE_200)
    fun catchUpChipFontScale200() {
        assumeTrue(stateName == "contentWithFolders")
        capture(
            ScreenshotVariant.Dark,
            "catchUpChipFontScale200",
            summary = ChatListPreviewData.summary.copy(catchUpChats = 12),
        )
    }

    /**
     * The audit's other looks (`docs/DESIGN_SYSTEM.md` §12) for the representative state, the folder bar over the
     * list (owner decision 2026-11-13) and the communities' entries (the owner's board 19b).
     */
    private fun captureAudit(variant: ScreenshotVariant) {
        assumeTrue(stateName in setOf("content", "contentWithFolders", "communities"))
        capture(variant)
    }

    @OptIn(ExperimentalRoborazziApi::class)
    private fun capture(
        variant: ScreenshotVariant,
        name: String = variant.goldenName,
        swipes: ChatSwipes = ChatSwipes(),
        summary: ChatListSummary = ChatListPreviewData.summary,
    ) {
        val state = STATES.getValue(stateName)
        composeRule.setContent {
            ScreenshotTheme(variant) {
                CompositionLocalProvider(LocalChatSwipes provides swipes) {
                    ChatListScreen(
                        state = state,
                        onEvent = {},
                        summary = { summary },
                        onEditFolder = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        // A state that is still loading shows its indicator once loading takes a moment; the golden shows it then.
        composeRule.mainClock.advanceTimeBy(LoadingIndicatorDelay.inWholeMilliseconds)
        composeRule.waitForIdle()
        captureScreenRoboImage(goldenPath(javaClass, "$stateName.$name"))
    }

    companion object {
        val STATES =
            mapOf(
                "contentWithFolders" to ChatListPreviewData.contentWithFolders,
                "content" to ChatListPreviewData.content,
                "communities" to ChatListPreviewData.withCommunities,
                "keywordAlerts" to ChatListPreviewData.keywordAlerts,
                "archiveRow" to ChatListPreviewData.contentWithArchive,
                "selecting" to ChatListPreviewData.selecting,
                "connecting" to ChatListPreviewData.connecting,
                "loading" to ChatListPreviewData.loading,
                "empty" to ChatListPreviewData.empty,
                "emptyFolder" to ChatListPreviewData.emptyFolder,
                "error" to ChatListPreviewData.error,
                "archive" to ChatListPreviewData.archived,
                "archiveEmpty" to ChatListPreviewData.archivedEmpty,
                "deletePrivateChat" to ChatListPreviewData.deletePrivateChatDialog,
                "leaveGroup" to ChatListPreviewData.leaveGroupDialog,
            )

        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun states(): List<Array<Any>> = STATES.keys.map { arrayOf(it) }
    }
}
