package dev.kyralabs.pingogram.feature.miniapp

import androidx.compose.runtime.Immutable
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.domain.model.MiniAppUrl

/** What the Mini App screen shows (`docs/adr/0044-mini-apps.md` point 4). */
@Immutable
data class MiniAppUiState(
    val page: MiniAppPage = MiniAppPage.Loading,
    val chrome: MiniAppChrome = MiniAppChrome(),
)

/** The page itself: its address being asked for, the page, or why it does not open. */
@Immutable
sealed interface MiniAppPage {
    /** Telegram is asked for the address. */
    data object Loading : MiniAppPage

    /** The page at [url] shows. */
    data class Shown(
        val url: MiniAppUrl,
    ) : MiniAppPage

    /** The address is not HTTPS: Pingogram does not load it. */
    data object Insecure : MiniAppPage

    /** Telegram gave no address: [error] (no network, a flood wait, a bot that no longer has it). */
    data class Failed(
        val error: DomainError,
    ) : MiniAppPage
}
