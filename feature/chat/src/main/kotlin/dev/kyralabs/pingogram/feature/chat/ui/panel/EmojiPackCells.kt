package dev.kyralabs.pingogram.feature.chat.ui.panel

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorProducer
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import dev.kyralabs.pingogram.core.ui.sticker.CustomEmojiImage
import dev.kyralabs.pingogram.core.ui.sticker.CustomEmojiRenderer
import dev.kyralabs.pingogram.core.ui.sticker.LocalCustomEmoji
import dev.kyralabs.pingogram.core.ui.theme.spacing
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.flow.distinctUntilChanged
import dev.kyralabs.pingogram.core.ui.R as UiR

// The user's emoji packs in the emoji tab (REQUIREMENTS.md FR-X29, PanelEmojiPacks): a section each.

/**
 * Pack [pack] in the emoji tab's grid: its title over its custom emoji, each a button that [onCustomEmoji] puts into
 * the text, screen readers reading the emoji it stands for; tonal placeholders until it loads, and in each cell until
 * its emoji's picture is there. Without a [renderer] (previews), the cells show the placeholders' tone.
 */
internal fun LazyGridScope.emojiPack(
    pack: EmojiPackSection,
    renderer: CustomEmojiRenderer?,
    tint: ColorProducer,
    onCustomEmoji: (PackEmoji) -> Unit,
) {
    val key = "pack:${pack.id}"
    item(key = "header:$key", span = { GridItemSpan(maxLineSpan) }, contentType = HEADER) { SectionHeader(pack.title) }
    items(count = pack.emoji.size, key = { "$key:${pack.emoji[it].customEmojiId}" }, contentType = { PACK_EMOJI }) {
        val emoji = pack.emoji[it]
        Box(
            Modifier
                .aspectRatio(1f)
                .clip(CircleShape)
                .clickable(role = Role.Button) { onCustomEmoji(emoji) }
                .semantics { text = AnnotatedString(emoji.emoji) },
        ) {
            PackEmojiImage(renderer, emoji.customEmojiId, tint)
        }
    }
    items(count = pack.placeholders, key = { "$key:placeholder:$it" }, contentType = { PLACEHOLDER }) {
        StickerPlaceholder(Modifier.aspectRatio(1f))
    }
}

/** A pack's picture in the row of sections: its first emoji, or the mood symbol before it loads. */
@Composable
internal fun PackIcon(pack: EmojiPackSection) {
    val first = pack.emoji.firstOrNull()
    val renderer = LocalCustomEmoji.current
    if (first == null || renderer == null) {
        PanelIcon(UiR.drawable.ic_mood)
    } else {
        val color = MaterialTheme.colorScheme.onSurfaceVariant
        PackEmojiImage(renderer, first.customEmojiId, remember(color) { ColorProducer { color } })
    }
}

@Composable
private fun PackEmojiImage(
    renderer: CustomEmojiRenderer?,
    customEmojiId: Long,
    tint: ColorProducer,
) {
    val modifier = Modifier.fillMaxSize().padding(MaterialTheme.spacing.extraSmall)
    if (renderer == null) {
        StickerPlaceholder(modifier)
    } else {
        CustomEmojiImage(renderer, customEmojiId, tint, modifier, placeholder = rememberStickerPlaceholder())
    }
}

/**
 * [StickerPlaceholder] drawn in the draw phase, for a custom emoji whose picture is not there yet: the same tone and
 * shape, inset to the same size within the cell, so a newly loaded emoji replaces it without composing.
 */
@Composable
private fun rememberStickerPlaceholder(): DrawScope.() -> Unit {
    val color = MaterialTheme.colorScheme.surfaceContainerHigh
    val shape = MaterialTheme.shapes.large
    // StickerPlaceholder pads by `small` inside the cell; the image is already padded by `extraSmall`.
    val inset = MaterialTheme.spacing.small - MaterialTheme.spacing.extraSmall
    return remember(color, shape, inset) {
        {
            inset(inset.toPx()) { drawOutline(shape.createOutline(size, layoutDirection, this), color) }
        }
    }
}

/**
 * Asks for the emoji of the packs whose sections are on screen or the next one down ([EmojiPanelEvent.PacksVisible]),
 * from where [gridState] is: grid section `index` of [starts] is pack `index - firstPack` of [packs].
 */
@Composable
internal fun ReportVisiblePacks(
    gridState: LazyGridState,
    packs: ImmutableList<EmojiPackSection>,
    starts: IntArray,
    firstPack: Int,
    onEvent: (EmojiPanelEvent) -> Unit,
) {
    LaunchedEffect(gridState, packs, starts, firstPack) {
        snapshotFlow {
            val visible = gridState.layoutInfo.visibleItemsInfo
            val first = sectionAt(starts, visible.firstOrNull()?.index ?: 0)
            val last = sectionAt(starts, visible.lastOrNull()?.index ?: 0) + 1
            (first..last).mapNotNull { index ->
                packs.getOrNull(index - firstPack)?.takeIf { it.placeholders > 0 }?.id
            }
        }.distinctUntilChanged().collect { setIds ->
            if (setIds.isNotEmpty()) onEvent(EmojiPanelEvent.PacksVisible(setIds))
        }
    }
}

private const val PACK_EMOJI = "pack-emoji"
