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

    /**
     * The user's answer to [MiniAppUiState.question]: [yes] true for "Allow", false for "Cancel" or "Don't allow", null
     * for a dismissal.
     */
    data class Answer(
        val yes: Boolean?,
    ) : MiniAppScreenEvent

    /** What the screen tells the page's location handler ([MiniAppLocation]). */
    sealed interface ForLocation : MiniAppScreenEvent

    /** The user tapped the page: for 10 seconds, the page may open the location settings, or ask again. */
    data object Tapped : ForLocation

    /** The ⋮ menu's "Location" ([MiniAppUiState.showsLocationItem]): the user changes the bot's answer. */
    data object LocationSettings : ForLocation

    /** Android answered the location permission request ([MiniAppUiState.asksLocationPermission]). */
    data object LocationPermissionAnswered : ForLocation

    /**
     * The Mini App left the front: closed, or the app in the background, but not its activity recreated for a
     * configuration change. The location is no longer looked for.
     */
    data object Background : ForLocation

    /** The page's popup closed by its button [buttonId], or dismissed (null). */
    data class PopupClosed(
        val buttonId: String?,
    ) : MiniAppScreenEvent
}
