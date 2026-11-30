package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.core.domain.model.MiniAppTheme

/** What the user and the screen tell [MiniAppViewModel.onEvent]. */
sealed interface MiniAppScreenEvent {
    /** The screen shows, with the colors of the app's [theme]: the address is asked for once. */
    data class Start(
        val theme: MiniAppTheme,
    ) : MiniAppScreenEvent

    /** "Try again" after the page did not open: a new address. */
    data object Retry : MiniAppScreenEvent

    /** The user closes the Mini App. */
    data object Close : MiniAppScreenEvent
}
