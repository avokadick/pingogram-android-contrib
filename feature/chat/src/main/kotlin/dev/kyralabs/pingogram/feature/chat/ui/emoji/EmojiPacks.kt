package dev.kyralabs.pingogram.feature.chat.ui.emoji

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.text.LinkInteractionListener
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kyralabs.pingogram.core.ui.text.customEmojiIdOf
import dev.kyralabs.pingogram.core.ui.text.errorMessage
import dev.kyralabs.pingogram.core.ui.text.isDebuggable
import dev.kyralabs.pingogram.feature.chat.ui.rememberUriOpener

// A tapped custom emoji opens its pack (REQUIREMENTS.md FR-X29, EmojiPackViewModel).

/**
 * What opens the pack of a tapped custom emoji, by its id, in the conversation; null while Settings turns it off, and
 * then custom emoji are no links at all.
 */
internal val LocalEmojiPackOpener = staticCompositionLocalOf<((customEmojiId: Long) -> Unit)?> { null }

/**
 * The listener that makes custom emoji links ([dev.kyralabs.pingogram.core.ui.text.customEmojiIdOf]) to their
 * packs, through [LocalEmojiPackOpener]; null while there is none. One listener while there is, which calls the
 * latest opener, as kept texts keep it.
 */
@Composable
internal fun rememberEmojiPackLinks(): LinkInteractionListener? {
    val opener = LocalEmojiPackOpener.current
    val currentOpener by rememberUpdatedState(opener)
    val listener =
        remember {
            LinkInteractionListener { link -> customEmojiIdOf(link)?.let { currentOpener?.invoke(it) } }
        }
    return listener.takeIf { opener != null }
}

/**
 * What [LocalEmojiPackOpener] provides: [viewModel]'s opener while its setting is on, else null. Kept: a new opener in
 * the static local would recompose the whole conversation.
 */
@Composable
internal fun rememberEmojiPackOpener(viewModel: EmojiPackViewModel): ((customEmojiId: Long) -> Unit)? {
    val enabled by viewModel.enabled.collectAsStateWithLifecycle()
    return remember(viewModel, enabled) { if (enabled) viewModel::open else null }
}

/** Opens the packs [viewModel] finds with the app's link handler, and says in a snackbar why one cannot open. */
@Composable
internal fun EmojiPackEffects(
    viewModel: EmojiPackViewModel,
    snackbarHostState: SnackbarHostState,
) {
    val resources = LocalResources.current
    val showDetails = isDebuggable()
    val openUri by rememberUpdatedState(rememberUriOpener())
    LaunchedEffect(viewModel, snackbarHostState) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is EmojiPackEffect.Open -> {
                    openUri(effect.link)
                }

                is EmojiPackEffect.Failed -> {
                    snackbarHostState.showSnackbar(
                        errorMessage(resources, effect.error, showDetails),
                    )
                }
            }
        }
    }
}
