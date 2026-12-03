package dev.kyralabs.pingogram.feature.miniapp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import dev.kyralabs.pingogram.core.ui.theme.opaqueColor
import dev.kyralabs.pingogram.core.ui.theme.spacing
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppButton
import dev.kyralabs.pingogram.feature.miniapp.bridge.PageButton
import dev.kyralabs.pingogram.feature.miniapp.bridge.SecondaryButtonPosition
import dev.kyralabs.pingogram.core.ui.R as UiR

/**
 * "More options" (⋮) and its menu: "Reload", the bot's "Settings" while the page has them, and "Location" once the bot
 * asked for it ([showsLocation]), to change the user's answer.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MiniAppMenu(
    showsSettings: Boolean,
    showsLocation: Boolean,
    onReload: () -> Unit,
    onSettings: () -> Unit,
    onLocation: () -> Unit,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val items =
        listOfNotNull(
            Triple(R.string.miniapp_reload, UiR.drawable.ic_refresh, onReload),
            Triple(R.string.miniapp_settings, UiR.drawable.ic_settings, onSettings).takeIf { showsSettings },
            Triple(R.string.miniapp_location, UiR.drawable.ic_location_on, onLocation).takeIf { showsLocation },
        )
    Box {
        IconButton(onClick = { open = true }, shapes = IconButtonDefaults.shapes()) {
            Icon(painterResource(UiR.drawable.ic_more_vert), stringResource(R.string.miniapp_more_options))
        }
        DropdownMenuPopup(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(index = 0, count = 1)) {
                items.forEachIndexed { index, (label, icon, action) ->
                    DropdownMenuItem(
                        onClick = {
                            open = false
                            action()
                        },
                        text = { Text(stringResource(label)) },
                        leadingIcon = { Icon(painterResource(icon), contentDescription = null) },
                        shape = MenuDefaults.itemShape(index, items.size).shape,
                    )
                }
            }
        }
    }
}

/**
 * The page's main and secondary buttons (`web_app_setup_main_button`, `…_secondary_button`) on the bottom bar's
 * color, side by side or one above the other as the page places the secondary one; nothing while neither shows.
 */
@Composable
internal fun MiniAppBottomBar(
    chrome: MiniAppChrome,
    onPress: (PageButton) -> Unit,
) {
    val main = chrome.mainButton
    val secondary = chrome.secondaryButton
    if (main == null && secondary == null) return
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.pageColor(chrome.bottomBarColor, colors.surfaceContainer)) {
        val gap = Arrangement.spacedBy(MaterialTheme.spacing.small)
        val padding = Modifier.navigationBarsPadding().padding(MaterialTheme.spacing.medium)
        val first = chrome.secondaryPosition in listOf(SecondaryButtonPosition.Left, SecondaryButtonPosition.Top)
        val buttons = if (first) listOfNotNull(secondary, main) else listOfNotNull(main, secondary)
        val stacked = chrome.secondaryPosition in listOf(SecondaryButtonPosition.Top, SecondaryButtonPosition.Bottom)
        if (stacked) {
            Column(padding.fillMaxWidth(), verticalArrangement = gap) {
                buttons.forEach { PageActionButton(it, it === main, Modifier.fillMaxWidth(), onPress) }
            }
        } else {
            Row(padding.fillMaxWidth(), horizontalArrangement = gap) {
                buttons.forEach { PageActionButton(it, it === main, Modifier.weight(1f), onPress) }
            }
        }
    }
}

/**
 * One of the page's buttons: the main one filled, the secondary one tonal, in the page's colors where it set them;
 * disabled while not active, a `LoadingIndicator` in its label's place while the page shows progress.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PageActionButton(
    button: MiniAppButton,
    isMain: Boolean,
    modifier: Modifier,
    onPress: (PageButton) -> Unit,
) {
    val onClick = { onPress(if (isMain) PageButton.Main else PageButton.Secondary) }
    val label: @Composable () -> Unit = {
        if (button.isProgressVisible) {
            val size = ButtonDefaults.iconSizeFor(ButtonDefaults.MinHeight)
            LoadingIndicator(Modifier.size(size), color = LocalContentColor.current)
        } else {
            Text(button.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
    val pageColor = button.color?.let(::opaqueColor)
    val pageText = button.textColor?.let(::opaqueColor)
    if (isMain) {
        val defaults = ButtonDefaults.buttonColors()
        val colors = defaults.copy(pageColor ?: defaults.containerColor, pageText ?: defaults.contentColor)
        val shapes = ButtonDefaults.shapes()
        Button(onClick, shapes, modifier, enabled = button.isActive, colors = colors) { label() }
    } else {
        val defaults = ButtonDefaults.filledTonalButtonColors()
        val colors = defaults.copy(pageColor ?: defaults.containerColor, pageText ?: defaults.contentColor)
        val shapes = ButtonDefaults.shapes()
        FilledTonalButton(onClick, shapes, modifier, enabled = button.isActive, colors = colors) { label() }
    }
}
