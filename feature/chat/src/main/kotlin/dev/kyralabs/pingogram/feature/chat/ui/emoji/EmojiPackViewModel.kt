package dev.kyralabs.pingogram.feature.chat.ui.emoji

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.repository.MessageActionRepository
import dev.kyralabs.pingogram.core.domain.repository.StickerSetRepository
import dev.kyralabs.pingogram.core.domain.repository.StickerSettingsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * A custom emoji tapped in a message opens its pack (`REQUIREMENTS.md` FR-X29), while Settings → Stickers and emoji
 * allows it ([enabled]): the emoji's sticker names its set (`getCustomEmojiStickers`), whose name makes the set's link,
 * `t.me/addemoji/<name>`, which the app opens as the set's sheet ([EmojiPackEffect.Open]). A view model of its own
 * beside the conversation's, as listening to posts is.
 */
@HiltViewModel
class EmojiPackViewModel
    @Inject
    constructor(
        settings: StickerSettingsRepository,
        private val emoji: MessageActionRepository,
        private val sets: StickerSetRepository,
    ) : ViewModel() {
        val enabled: StateFlow<Boolean> =
            settings.settings
                .map { it.opensEmojiPacks }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

        private val effectChannel = Channel<EmojiPackEffect>(Channel.BUFFERED)

        /** The pack to open, or why it cannot be. */
        val effects: Flow<EmojiPackEffect> = effectChannel.receiveAsFlow()

        private var opening: Job? = null

        /** Opens the pack of custom emoji [customEmojiId]; a second tap while one opens is ignored. */
        fun open(customEmojiId: Long) {
            if (opening?.isActive == true || !enabled.value) return
            opening =
                viewModelScope.launch {
                    effectChannel.send(
                        when (val found = linkOf(customEmojiId)) {
                            is Outcome.Success -> EmojiPackEffect.Open(found.value)
                            is Outcome.Failure -> EmojiPackEffect.Failed(found.error)
                        },
                    )
                }
        }

        private suspend fun linkOf(customEmojiId: Long): Outcome<String> =
            when (val setId = setIdOf(customEmojiId)) {
                is Outcome.Failure -> setId
                is Outcome.Success -> linkOfSet(setId.value)
            }

        /** The set of custom emoji [customEmojiId]; `NotFound` for one outside any set (set id 0). */
        private suspend fun setIdOf(customEmojiId: Long): Outcome<Long> =
            when (val found = emoji.customEmojiStickers(listOf(customEmojiId))) {
                is Outcome.Failure -> {
                    found
                }

                is Outcome.Success -> {
                    found.value[customEmojiId]
                        ?.setId
                        ?.takeIf { it != 0L }
                        .orNotFound()
                }
            }

        /** The link of set [setId], `t.me/addemoji/<name>`; `NotFound` for a set without a name. */
        private suspend fun linkOfSet(setId: Long): Outcome<String> =
            when (val set = sets.stickerSet(setId).first()) {
                is Outcome.Failure -> {
                    set
                }

                is Outcome.Success -> {
                    set.value.set.name
                        .takeIf { it.isNotEmpty() }
                        ?.let { LINK_PREFIX + it }
                        .orNotFound()
                }
            }

        private fun <T : Any> T?.orNotFound(): Outcome<T> =
            if (this == null) Outcome.Failure(DomainError.NotFound) else Outcome.Success(this)

        private companion object {
            const val STOP_TIMEOUT_MILLIS = 5_000L
            const val LINK_PREFIX = "https://t.me/addemoji/"
        }
    }

/** What [EmojiPackViewModel] asks the screen to do. */
sealed interface EmojiPackEffect {
    /** Open the pack's [link] with the app's link handler: its sheet. */
    data class Open(
        val link: String,
    ) : EmojiPackEffect

    /** The pack could not be found: say why. */
    data class Failed(
        val error: DomainError,
    ) : EmojiPackEffect
}
