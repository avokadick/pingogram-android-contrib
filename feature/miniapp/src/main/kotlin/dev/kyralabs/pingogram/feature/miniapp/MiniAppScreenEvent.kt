package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.core.domain.model.MiniAppTheme
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppEvent
import dev.kyralabs.pingogram.feature.miniapp.bridge.PageButton

/** What the user and the screen tell [MiniAppViewModel.onEvent]. */
sealed interface MiniAppScreenEvent {
    /** The screen shows, with the colors of the app's [theme]: the address is asked for once. */
    data class Start(
        val theme: MiniAppTheme,
    ) : MiniAppScreenEvent

    /** "Open" where the user was asked first: the Mini App opens, its bot allowed to write if [allowWriteAccess]. */
    data class Agree(
        val allowWriteAccess: Boolean,
    ) : MiniAppScreenEvent

    /** "Try again" after the page did not open: a new address. */
    data object Retry : MiniAppScreenEvent

    /** The user closes the Mini App: asks first where the page asked for that. */
    data object Close : MiniAppScreenEvent

    /** "Close" in the question whether to close. */
    data object ConfirmClose : MiniAppScreenEvent

    /** The system back press. */
    data object Back : MiniAppScreenEvent

    /** The page posted [event]. */
    data class Page(
        val event: MiniAppEvent,
    ) : MiniAppScreenEvent

    /** One of the buttons the screen draws for the page pressed. */
    data class Press(
        val button: PageButton,
    ) : MiniAppScreenEvent

    /** The user's answer to [MiniAppUiState.question]: [yes] for "Allow", false for "Cancel" or a dismissal. */
    data class Answer(
        val yes: Boolean,
    ) : MiniAppScreenEvent

    /** The page's popup closed by its button [buttonId], or dismissed (null). */
    data class PopupClosed(
        val buttonId: String?,
    ) : MiniAppScreenEvent
}
