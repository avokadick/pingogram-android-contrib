package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.domain.model.LinkTarget
import dev.kyralabs.pingogram.core.navigation.PreparedMessageRoute
import dev.kyralabs.pingogram.core.navigation.SwitchInlineRoute
import dev.kyralabs.pingogram.feature.miniapp.bridge.HapticFeedback
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppAnswer
import dev.kyralabs.pingogram.feature.miniapp.bridge.Requested

/** One-off side effects of [MiniAppViewModel], handled once by its route. */
sealed interface MiniAppEffect {
    /** The Mini App closed: its screen leaves. */
    data object Close : MiniAppEffect

    /** Send [answer] to the page. */
    data class Answer(
        val answer: MiniAppAnswer,
    ) : MiniAppEffect

    /** The page asked for what only the screen knows: its size, safe areas or theme; the screen answers. */
    data class Measure(
        val what: Requested,
    ) : MiniAppEffect

    /** Play [feedback]. */
    data class Haptic(
        val feedback: HapticFeedback,
    ) : MiniAppEffect

    /** The page tried to take a payment: a snackbar says Pingogram offers none (`REQUIREMENTS.md` §1.2). */
    data object NoPayments : MiniAppEffect

    /** Open [url] (`https`, `http`) in the browser, only if the user just tapped in the page (`web_app_open_link`). */
    data class OpenLink(
        val url: String,
    ) : MiniAppEffect {
        override fun toString() = "OpenLink(…)"
    }

    /** A Telegram link the page opened leads to [target]: the app opens it above the Mini App, which stays open. */
    data class OpenTarget(
        val target: LinkTarget,
    ) : MiniAppEffect

    /**
     * A Telegram link the page opened leads nowhere Pingogram goes (an invoice or Stars purchase, a kind it does not
     * open, nothing), or could not be read: a snackbar, never a browser.
     */
    data object LinkUnavailable : MiniAppEffect

    /**
     * The page switched to its bot's inline mode: the Mini App has ended and leaves, and [route]'s "@bot query" goes
     * into the composer of chat [chatId], the one it was opened from, or of the chat the user picks where it is null.
     */
    data class SwitchInline(
        val route: SwitchInlineRoute,
        val chatId: Long?,
    ) : MiniAppEffect

    /** The page asked for an inline query switch, but its bot has no inline mode: a snackbar; the Mini App stays. */
    data object NoInlineMode : MiniAppEffect

    /** The page asked to share the message its bot prepared: the sheet [route] opens above the Mini App. */
    data class OpenPreparedMessage(
        val route: PreparedMessageRoute,
    ) : MiniAppEffect

    /** The prepared message is of a kind Pingogram cannot show yet, so nothing was sent: a snackbar says so. */
    data object PreparedMessageUnsupported : MiniAppEffect

    /** Reading or sending the prepared message failed: a snackbar with [notice], the reason in words. */
    data class PreparedMessageFailed(
        val notice: String,
    ) : MiniAppEffect

    /** The page asked for the location with the device's location turned off: a snackbar saying so. */
    data object LocationOff : MiniAppEffect

    /** No location was found in time for the page: a snackbar saying so. */
    data object NoLocationFix : MiniAppEffect

    /** What the page asked of Telegram failed ([error]): a snackbar, and the Mini App stays open. */
    data class Failed(
        val error: DomainError,
    ) : MiniAppEffect
}
