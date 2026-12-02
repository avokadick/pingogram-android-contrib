package dev.kyralabs.pingogram.feature.chat.navigation

import androidx.compose.ui.platform.LocalResources
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.dialog
import dev.kyralabs.pingogram.core.navigation.PreparedMessageResult
import dev.kyralabs.pingogram.core.navigation.PreparedMessageRoute
import dev.kyralabs.pingogram.core.ui.component.NoDialogWindowDim
import dev.kyralabs.pingogram.core.ui.component.SheetDialogProperties
import dev.kyralabs.pingogram.core.ui.text.errorMessage
import dev.kyralabs.pingogram.core.ui.text.isDebuggable
import dev.kyralabs.pingogram.feature.chat.ui.bots.PreparedMessageSheetRoute
import dev.kyralabs.pingogram.feature.chat.ui.bots.toResult

/**
 * Adds the sheet of a Mini App's prepared message, [PreparedMessageRoute], to the graph (`docs/adr/0044-mini-apps.md`
 * point 6): a dialog destination like the share sheet ([shareSheet]), above the Mini App, with only the sheet's own
 * scrim. Once it ended, [onClose] gets how, a failure's reason already put into words for the Mini App's snackbar.
 */
fun NavGraphBuilder.preparedMessageSheet(onClose: (PreparedMessageResult) -> Unit) {
    dialog<PreparedMessageRoute>(dialogProperties = SheetDialogProperties) {
        NoDialogWindowDim()
        val resources = LocalResources.current
        val showDetails = isDebuggable()
        PreparedMessageSheetRoute(onClose = { close ->
            onClose(close.toResult { errorMessage(resources, it, showDetails) })
        })
    }
}
