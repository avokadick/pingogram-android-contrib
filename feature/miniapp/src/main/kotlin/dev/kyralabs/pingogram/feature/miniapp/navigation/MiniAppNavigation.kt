package dev.kyralabs.pingogram.feature.miniapp.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.feature.miniapp.MiniAppScreenRoute

/**
 * Adds a bot's Mini App, [MiniAppRoute] (`docs/adr/0044-mini-apps.md`), to the graph: full screen above the screen it
 * is opened from. [onClose] leaves it once the Mini App closed.
 */
fun NavGraphBuilder.miniAppScreen(onClose: () -> Unit) {
    composable<MiniAppRoute> { MiniAppScreenRoute(onClose = onClose) }
}

/** Opens the Mini App [route] names, unless it shows already. */
fun NavController.navigateToMiniApp(route: MiniAppRoute) = navigate(route) { launchSingleTop = true }
