package dev.kyralabs.pingogram.feature.chat.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.dialog
import dev.kyralabs.pingogram.core.navigation.SwitchInlineRoute
import dev.kyralabs.pingogram.core.ui.component.NoDialogWindowDim
import dev.kyralabs.pingogram.core.ui.component.SheetDialogProperties
import dev.kyralabs.pingogram.feature.chat.ui.bots.SwitchInlineSheetRoute

/**
 * Adds the chat picker of a Mini App's inline query switch, [SwitchInlineRoute], to the graph
 * (`docs/adr/0044-mini-apps.md` point 6): a dialog destination like the share sheet ([shareSheet]), above whatever
 * screen shows, with only the sheet's own scrim. [onClose] leaves it once dismissed; [onOpenChat] opens the chat
 * picked, whose composer then holds the query, nothing sent.
 */
fun NavGraphBuilder.switchInlineSheet(
    onClose: () -> Unit,
    onOpenChat: (chatId: Long) -> Unit,
) {
    dialog<SwitchInlineRoute>(dialogProperties = SheetDialogProperties) {
        NoDialogWindowDim()
        SwitchInlineSheetRoute(onClose = onClose, onOpenChat = onOpenChat)
    }
}
