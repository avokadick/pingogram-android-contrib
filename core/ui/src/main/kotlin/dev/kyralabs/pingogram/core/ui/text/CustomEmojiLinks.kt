package dev.kyralabs.pingogram.core.ui.text

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import dev.kyralabs.pingogram.core.domain.model.TextEntityType

// A tapped custom emoji opens its pack (`REQUIREMENTS.md` FR-X29): a link over it, whose tag names it.

/**
 * A [LinkAnnotation.Clickable] over the custom emoji of [type] from [start] until [end], calling [listener], which
 * reads the custom emoji's id back with [customEmojiIdOf]; nothing for other entities or without a [listener]. It has
 * no style of its own: the emoji's picture covers it.
 */
internal fun AnnotatedString.Builder.addCustomEmojiLink(
    type: TextEntityType,
    start: Int,
    end: Int,
    listener: LinkInteractionListener?,
) {
    val emoji = type as? TextEntityType.CustomEmoji ?: return
    if (listener == null) return
    addLink(LinkAnnotation.Clickable(CUSTOM_EMOJI_LINK_TAG + emoji.customEmojiId, null, listener), start, end)
}

/** The id of the custom emoji [link] (one [addCustomEmojiLink] made) is over; null for any other link. */
fun customEmojiIdOf(link: LinkAnnotation): Long? =
    (link as? LinkAnnotation.Clickable)
        ?.tag
        ?.takeIf { it.startsWith(CUSTOM_EMOJI_LINK_TAG) }
        ?.removePrefix(CUSTOM_EMOJI_LINK_TAG)
        ?.toLongOrNull()

private const val CUSTOM_EMOJI_LINK_TAG = "custom-emoji:"
