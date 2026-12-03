package dev.kyralabs.pingogram.feature.miniapp

import androidx.compose.runtime.Immutable
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.domain.model.MiniAppUrl

/** What the Mini App screen shows (`docs/adr/0044-mini-apps.md` point 4). */
@Immutable
data class MiniAppUiState(
    val page: MiniAppPage = MiniAppPage.Loading,
    val chrome: MiniAppChrome = MiniAppChrome(),
    val question: MiniAppQuestion? = null,
    /** Whether Android's location permission is to be asked for, after the user allowed a bot the location. */
    val asksLocationPermission: Boolean = false,
    /** Whether the bot asked for the location, now or before: the ⋮ menu then has "Location". */
    val showsLocationItem: Boolean = false,
)

/** What the page asked to do for the user, which waits for the user's answer in Pingogram's own dialog. */
@Immutable
sealed interface MiniAppQuestion {
    /** Whether the bot may send the user messages (`web_app_request_write_access`). */
    data object WriteAccess : MiniAppQuestion

    /** Whether to send the bot the user's phone number, as their contact in its chat (`web_app_request_phone`). */
    data object Phone : MiniAppQuestion

    /** Whether the bot's Mini App may know the user's location, each time it asks (`web_app_request_location`). */
    data object Location : MiniAppQuestion
}

/** The page itself: its address being asked for, the page, or why it does not open. */
@Immutable
sealed interface MiniAppPage {
    /** Telegram is asked for the address. */
    data object Loading : MiniAppPage

    /** The page at [url] shows. */
    data class Shown(
        val url: MiniAppUrl,
    ) : MiniAppPage

    /** Before the first open of this bot's Mini App on this account: the user is asked first ([consent]). */
    data class Asking(
        val consent: MiniAppConsent,
    ) : MiniAppPage

    /** The address is not HTTPS: Pingogram does not load it. */
    data object Insecure : MiniAppPage

    /** Telegram gave no address: [error] (no network, a flood wait, a bot that no longer has it). */
    data class Failed(
        val error: DomainError,
    ) : MiniAppPage
}

/**
 * What the user is asked before a bot's Mini App opens (`docs/adr/0044-mini-apps.md` point 3): the site it loads
 * ([host]), the bot's [privacyPolicyUrl] (null: sending `/privacy` to the bot), and whether the bot asks to send them
 * messages ([asksWriteAccess], a link's checkbox), and whether opening adds the bot to the account's attachment menu
 * ([addsToAttachmentMenu]).
 */
@Immutable
data class MiniAppConsent(
    val host: String,
    val privacyPolicyUrl: String?,
    val asksWriteAccess: Boolean,
    val addsToAttachmentMenu: Boolean = false,
)
