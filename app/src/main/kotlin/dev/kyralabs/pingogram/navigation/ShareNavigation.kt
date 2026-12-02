package dev.kyralabs.pingogram.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.toRoute
import dev.kyralabs.pingogram.MainActivityUiState
import dev.kyralabs.pingogram.core.domain.model.FormattedText
import dev.kyralabs.pingogram.core.domain.model.SharedContent
import dev.kyralabs.pingogram.core.navigation.ChatRoute
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.core.navigation.PreparedMessageResult
import dev.kyralabs.pingogram.core.navigation.PreparedMessageRoute
import dev.kyralabs.pingogram.core.navigation.ShareRoute
import dev.kyralabs.pingogram.core.navigation.SwitchInlineRoute
import dev.kyralabs.pingogram.feature.chat.navigation.preparedMessageSheet
import dev.kyralabs.pingogram.feature.chat.navigation.shareSheet
import dev.kyralabs.pingogram.feature.chat.navigation.switchInlineSheet
import dev.kyralabs.pingogram.feature.chat.ui.share.ShareInbox
import dev.kyralabs.pingogram.share.IncomingShare
import kotlinx.collections.immutable.persistentListOf

/**
 * The share sheet (`REQUIREMENTS.md` FR-N2, direct share), a dialog destination of `feature:chat` above whatever
 * screen shows: it leaves once closed, and the one chat picked in it opens above that screen, the share waiting in its
 * composer. The chat picker of a Mini App's inline query switch ([SwitchInlineRoute], `docs/adr/0044-mini-apps.md`)
 * leaves and opens the chat picked the same way, the query waiting in its composer. The sheet of a Mini App's prepared
 * message ([PreparedMessageRoute]) leaves, and how it ended goes to that Mini App, for its answer to the page.
 */
internal fun NavGraphBuilder.share(navController: NavHostController) {
    shareSheet(
        onClose = { navController.popBackStack<ShareRoute>(inclusive = true) },
        onOpenChat = { chatId ->
            navController.popBackStack<ShareRoute>(inclusive = true)
            navController.openSharedChat(chatId, fromOutside = false)
        },
    )
    switchInlineSheet(
        onClose = { navController.popBackStack<SwitchInlineRoute>(inclusive = true) },
        onOpenChat = { chatId ->
            navController.popBackStack<SwitchInlineRoute>(inclusive = true)
            navController.openSharedChat(chatId, fromOutside = false)
        },
    )
    preparedMessageSheet { result ->
        navController.popBackStack<PreparedMessageRoute>(inclusive = true)
        navController.handToMiniApp(result)
    }
}

/**
 * Hands [result] to the Mini App beneath the prepared message's sheet, on top again, in its destination's saved state
 * ([PreparedMessageResult.KEY]); nothing where it is gone.
 */
private fun NavHostController.handToMiniApp(result: PreparedMessageResult) {
    val miniApp = currentBackStackEntry?.takeIf { it.destination.hasRoute<MiniAppRoute>() } ?: return
    miniApp.savedStateHandle[PreparedMessageResult.KEY] = result.toSaved()
}

/**
 * A Mini App's inline query switch (`docs/adr/0044-mini-apps.md` point 6): the Mini App leaves, and [route]'s
 * "@bot query" goes into the composer of chat [chatId], the one it was opened from, shown again beneath it ([shares]),
 * or, where it is null, of the chat the user picks in the [SwitchInlineRoute] picker. Nothing is sent.
 */
internal fun NavHostController.switchInline(
    route: SwitchInlineRoute,
    chatId: Long?,
    shares: ShareInbox?,
) {
    popBackStack<MiniAppRoute>(inclusive = true)
    if (chatId == null) {
        navigate(route)
    } else {
        shares?.deliver(chatId, SharedContent(text = FormattedText(route.text, persistentListOf())))
    }
}

/**
 * Hands [share], what another app shared with Pingogram, to [onOpen] once the main graph shows, and reports it handled
 * ([onHandled]): like a Telegram link (`OpenLinkEffect`), signed out it waits for the login, and the passcode lock
 * holds it, as this effect is not composed while locked.
 */
@Composable
internal fun OpenShareEffect(
    navController: NavHostController,
    uiState: MainActivityUiState,
    share: IncomingShare?,
    onOpen: (IncomingShare) -> Unit,
    onHandled: () -> Unit,
) {
    val currentEntry by navController.currentBackStackEntryAsState()
    val inMainGraph = currentEntry?.destination.isInMainGraph()
    val currentOnOpen by rememberUpdatedState(onOpen)
    val currentOnHandled by rememberUpdatedState(onHandled)
    LaunchedEffect(share, uiState, inMainGraph) {
        if (share == null || uiState != MainActivityUiState.SignedIn || !inMainGraph) return@LaunchedEffect
        currentOnOpen(share)
        currentOnHandled()
    }
}

/**
 * Opens what was shared ([content]) through [inbox]: for chat [chatId] (a Direct Share target), that chat with the
 * share in its composer, above the chat list when it came from another app ([fromOutside]), as from a notification;
 * otherwise the share sheet, in place of one already open, to pick the chats it goes to.
 */
internal fun NavHostController.openShare(
    content: SharedContent,
    chatId: Long?,
    inbox: ShareInbox,
    fromOutside: Boolean,
) {
    if (chatId != null) {
        inbox.deliver(chatId, content)
        openSharedChat(chatId, fromOutside)
    } else {
        navigate(ShareRoute(inbox.offer(content))) { popUpTo<ShareRoute> { inclusive = true } }
    }
}

/**
 * Shows the conversation of chat [chatId], which takes the share delivered to it: nothing new when it shows already,
 * else pushed, [fromOutside] above the chat list.
 */
private fun NavHostController.openSharedChat(
    chatId: Long,
    fromOutside: Boolean,
) {
    val current = currentBackStackEntry
    val openChat = current?.takeIf { it.destination.hasRoute<ChatRoute>() }?.toRoute<ChatRoute>()
    when {
        openChat?.chatId == chatId -> Unit
        fromOutside -> navigateToChatAboveList(chatId)
        else -> navigate(ChatRoute(chatId)) { launchSingleTop = true }
    }
}
