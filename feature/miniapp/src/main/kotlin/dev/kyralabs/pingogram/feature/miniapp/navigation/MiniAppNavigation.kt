package dev.kyralabs.pingogram.feature.miniapp.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.kyralabs.pingogram.core.domain.model.LinkTarget
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.core.navigation.SwitchInlineRoute
import dev.kyralabs.pingogram.feature.miniapp.MiniAppScreenRoute

/**
 * Adds a bot's Mini App, [MiniAppRoute] (`docs/adr/0044-mini-apps.md`), to the graph: full screen above the screen it
 * is opened from. [onClose] leaves it once the Mini App closed; [onOpenLinkTarget] opens the target of a Telegram link
 * its page opened, above it (`LinkDispatcher.show`). [onSwitchInline] leaves it for its page's inline query switch,
 * whose "@bot query" goes into the composer of chat `chatId`, the one it was opened from, or of the chat the user picks
 * in the [SwitchInlineRoute] picker where it is null; never sent.
 */
fun NavGraphBuilder.miniAppScreen(
    onClose: () -> Unit,
    onOpenLinkTarget: (LinkTarget) -> Unit,
    onSwitchInline: (route: SwitchInlineRoute, chatId: Long?) -> Unit,
) {
    composable<MiniAppRoute> {
        MiniAppScreenRoute(onClose = onClose, onOpenLinkTarget = onOpenLinkTarget, onSwitchInline = onSwitchInline)
    }
}

/** Opens the Mini App [route] names, unless it shows already. */
fun NavController.navigateToMiniApp(route: MiniAppRoute) = navigate(route) { launchSingleTop = true }
