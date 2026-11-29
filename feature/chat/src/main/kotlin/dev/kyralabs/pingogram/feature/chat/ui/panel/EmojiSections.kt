package dev.kyralabs.pingogram.feature.chat.ui.panel

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import dev.kyralabs.pingogram.core.ui.preview.PingogramPreview
import dev.kyralabs.pingogram.core.ui.preview.PingogramPreviews
import dev.kyralabs.pingogram.core.ui.sticker.LocalCustomEmoji
import dev.kyralabs.pingogram.core.ui.theme.sizes
import dev.kyralabs.pingogram.core.ui.theme.spacing
import dev.kyralabs.pingogram.feature.chat.ui.preview.PanelPreviewData
import kotlinx.collections.immutable.ImmutableList

/**
 * The emoji tab's sections: the recent emoji, then the user's emoji packs (Telegram Premium, [PanelEmojiPacks]), each
 * loading as it comes near the screen, then Unicode's groups; the row of sections over the grid.
 */
@Composable
internal fun EmojiSections(
    tab: EmojiTab.Content,
    onEmoji: (String) -> Unit,
    onCustomEmoji: (PackEmoji) -> Unit,
    onEvent: (EmojiPanelEvent) -> Unit,
) {
    val recent = remember(tab.sections) { tab.sections.filter { it.category == null } }
    val groups = remember(tab.sections) { tab.sections.filter { it.category != null } }
    val packs = tab.packs
    val starts =
        remember(tab) {
            sectionStarts(
                recent.map { it.emoji.size } + packs.map { it.emoji.size + it.placeholders } +
                    groups.map { it.emoji.size },
            )
        }
    val gridState = rememberLazyGridState()
    val haptics = LocalHapticFeedback.current
    val emojiStyle = emojiTextStyle(MaterialTheme.sizes.panelEmoji)
    // Shared by the cells: an emoji's layout is kept, so a cell that scrolls in again lays out nothing.
    val emojiLayouts = rememberTextMeasurer(cacheSize = EMOJI_LAYOUT_CACHE)
    val renderer = LocalCustomEmoji.current
    val color = MaterialTheme.colorScheme.onSurface
    val tint = remember(color) { ColorProducer { color } }
    val onPick: (String) -> Unit = { emoji ->
        haptics.performHapticFeedback(HapticFeedbackType.KeyboardTap)
        onEmoji(emoji)
    }
    ReportVisiblePacks(gridState, packs, starts, firstPack = recent.size, onEvent)
    Column {
        EmojiSectionRow(recent, packs, groups, gridState, starts)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(MaterialTheme.sizes.panelEmoji),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = MaterialTheme.spacing.small),
        ) {
            recent.forEach { emojiSection(it, emojiStyle, emojiLayouts, onPick) }
            packs.forEach { pack ->
                emojiPack(pack, renderer, tint) { emoji ->
                    haptics.performHapticFeedback(HapticFeedbackType.KeyboardTap)
                    onCustomEmoji(emoji)
                }
            }
            groups.forEach { emojiSection(it, emojiStyle, emojiLayouts, onPick) }
        }
    }
}

/** An emoji [section] in the grid: its title over its emoji, each of which [onPick] puts into the text. */
private fun LazyGridScope.emojiSection(
    section: EmojiSection,
    style: TextStyle,
    layouts: TextMeasurer,
    onPick: (String) -> Unit,
) {
    val key = section.category?.name ?: RECENT_KEY
    item(key = "header:$key", span = { GridItemSpan(maxLineSpan) }, contentType = HEADER) {
        SectionHeader(stringResource(section.category.label))
    }
    items(count = section.emoji.size, key = { "$key:${section.emoji[it]}" }, contentType = { EMOJI }) { index ->
        val emoji = section.emoji[index]
        EmojiCell(emoji, style, layouts) { onPick(emoji) }
    }
}

/** The row of sections over the grid: the recent emoji's, each pack's by its first emoji, then each group's. */
@Composable
private fun EmojiSectionRow(
    recent: List<EmojiSection>,
    packs: ImmutableList<EmojiPackSection>,
    groups: List<EmojiSection>,
    gridState: LazyGridState,
    starts: IntArray,
) {
    // Section index: the recent emoji, then the packs, then the groups.
    fun emojiSection(index: Int) = (recent + groups)[if (index < recent.size) index else index - packs.size]
    SectionRow(
        count = recent.size + packs.size + groups.size,
        gridState = gridState,
        starts = starts,
        description = { index ->
            packs.getOrNull(index - recent.size)?.title ?: stringResource(emojiSection(index).category.label)
        },
    ) { index ->
        val pack = packs.getOrNull(index - recent.size)
        if (pack != null) PackIcon(pack) else PanelIcon(emojiSection(index).category.icon)
    }
}

@PingogramPreviews
@Composable
private fun EmojiPacksPreview() {
    PingogramPreview {
        EmojiPanel(
            PanelPreviewData.emojiPacks,
            onEmoji = {},
            onBackspace = {},
            onSticker = {},
            onEvent = {},
            modifier = Modifier.fillMaxWidth().height(MaterialTheme.sizes.inputPanelHeight),
        )
    }
}
