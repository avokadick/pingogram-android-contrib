package dev.kyralabs.pingogram.feature.chat.ui.panel

import androidx.compose.runtime.Immutable
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.StickerSetKind
import dev.kyralabs.pingogram.core.domain.model.StickerSetSummary
import dev.kyralabs.pingogram.core.domain.repository.CustomEmojiRepository
import dev.kyralabs.pingogram.core.domain.repository.StickerSetRepository
import dev.kyralabs.pingogram.core.domain.repository.UserRepository
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The user's emoji packs in the emoji tab (`REQUIREMENTS.md` FR-X29), for a Telegram Premium subscriber only: Telegram
 * lets only them send custom emoji, and `TdApi` says of no pack that its emoji are free, so others see none. The
 * installed custom emoji sets in the account's order ([sections]); a pack's emoji load when its section comes near the
 * screen ([load]), placeholders before, and one that fails is asked for again the next time. Its custom emoji then go
 * to the account's [customEmoji], which the conversation's renderer draws from, so they show without first being put
 * in the text; each cell keeps its placeholder until its emoji is there.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal class PanelEmojiPacks(
    private val scope: CoroutineScope,
    private val sets: StickerSetRepository,
    users: UserRepository,
    private val customEmoji: CustomEmojiRepository,
) {
    private val isPremium: Flow<Boolean> =
        users.myUserId
            .flatMapLatest { id -> if (id == null) flowOf(null) else users.user(id) }
            .map { it?.isPremium == true }
            .distinctUntilChanged()

    private val loaded = MutableStateFlow<PersistentMap<Long, ImmutableList<PackEmoji>>>(persistentMapOf())

    /** Packs loaded or loading: asked for once each, unless the request failed. */
    private val requested = mutableSetOf<Long>()

    /** The packs, none without Telegram Premium or when they cannot be read. */
    val sections: Flow<ImmutableList<EmojiPackSection>> =
        isPremium.flatMapLatest { premium ->
            if (!premium) {
                flowOf(persistentListOf())
            } else {
                combine(sets.installedSets(StickerSetKind.Emoji), loaded) { found, emoji ->
                    (found as? Outcome.Success)
                        ?.value
                        .orEmpty()
                        .map { it.section(emoji[it.id]) }
                        .toImmutableList()
                }
            }
        }

    /** Loads the emoji of packs [setIds], whose sections are on screen or about to be. */
    fun load(setIds: List<Long>) = setIds.forEach(::load)

    private fun load(setId: Long) {
        if (!requested.add(setId)) return
        scope.launch {
            when (val set = sets.stickerSet(setId).first()) {
                is Outcome.Success -> {
                    val emoji =
                        set.value.stickers
                            .filter { it.customEmojiId != 0L }
                            .map { PackEmoji(it.customEmojiId, it.emoji) }
                            .toImmutableList()
                    loaded.update { it.putting(setId, emoji) }
                    // A failure leaves the placeholders, as a failed custom emoji leaves its fallback in texts.
                    customEmoji.load(emoji.map { it.customEmojiId })
                }

                is Outcome.Failure -> {
                    requested.remove(setId)
                }
            }
        }
    }

    private fun StickerSetSummary.section(emoji: ImmutableList<PackEmoji>?) =
        EmojiPackSection(id, title, emoji ?: persistentListOf(), placeholders = if (emoji == null) size else 0)
}

/** One of the user's emoji packs in the emoji tab: its [emoji] once loaded, [placeholders] cells before. */
@Immutable
data class EmojiPackSection(
    val id: Long,
    val title: String,
    val emoji: ImmutableList<PackEmoji>,
    val placeholders: Int = 0,
)

/** A custom emoji of a pack: its id, and the regular [emoji] it stands for, which the text holds. */
@Immutable
data class PackEmoji(
    val customEmojiId: Long,
    val emoji: String,
)
