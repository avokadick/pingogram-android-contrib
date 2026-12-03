package dev.kyralabs.pingogram.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.navigation.NavController
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import dev.kyralabs.pingogram.core.navigation.ChatRoute
import dev.kyralabs.pingogram.core.navigation.ChatsRoute
import dev.kyralabs.pingogram.core.ui.trace.CloseChatTrace

/**
 * Begins [CloseChatTrace] ([onClose]) each time Back leaves a conversation for the chat list: [navController]'s
 * destination goes from a chat to the Chats tab, which it does once the back press or gesture is committed. A chat
 * left for anything else (another chat, Archive, a profile) begins nothing, nor does a conversation beside the list,
 * which is a pane of the Chats tab rather than a destination.
 */
@Composable
internal fun CloseChatTraceStart(
    navController: NavController,
    onClose: () -> Unit = CloseChatTrace::begin,
) {
    val currentOnClose = rememberUpdatedState(onClose)
    DisposableEffect(navController) {
        var shown: NavDestination? = navController.currentDestination
        val listener =
            NavController.OnDestinationChangedListener { _, destination, _ ->
                if (shown?.hasRoute<ChatRoute>() == true && destination.hasRoute<ChatsRoute>()) {
                    currentOnClose.value()
                }
                shown = destination
            }
        navController.addOnDestinationChangedListener(listener)
        onDispose { navController.removeOnDestinationChangedListener(listener) }
    }
}
