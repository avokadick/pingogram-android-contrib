package dev.kyralabs.pingogram.feature.settings.ui.unifiedpush

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import dev.kyralabs.pingogram.feature.settings.R
import dev.kyralabs.pingogram.feature.settings.ui.RadioItem
import dev.kyralabs.pingogram.feature.settings.ui.SettingsGroupScope
import dev.kyralabs.pingogram.feature.settings.ui.SettingsListItem
import dev.kyralabs.pingogram.feature.settings.ui.SwitchItem

/**
 * Whether the build offers "Push through UnifiedPush" (`foss`, `docs/adr/0043-unifiedpush-for-foss.md`): settings
 * search finds it only then. The app provides it.
 */
val LocalOffersUnifiedPush = staticCompositionLocalOf { false }

/**
 * The UnifiedPush rows of the "Background" group: the switch, saying which push app it goes through; without one,
 * why it stays off and a link to ntfy on F-Droid; and on ntfy.sh, its daily limit in plain words (owner, 2026-11-30).
 */
internal fun SettingsGroupScope.unifiedPushItems(
    state: UnifiedPushSettingsUiState,
    onEvent: (UnifiedPushSettingsEvent) -> Unit,
) {
    item(key = SWITCH) { shapes ->
        SwitchItem(
            title = stringResource(R.string.settings_unified_push),
            summary =
                when {
                    state.needsDistributor && !state.enabled -> {
                        stringResource(R.string.settings_unified_push_needs_distributor)
                    }

                    state.enabled && state.distributor != null -> {
                        stringResource(R.string.settings_unified_push_through, state.distributor)
                    }

                    else -> {
                        stringResource(R.string.settings_unified_push_summary)
                    }
                },
            checked = state.enabled,
            shapes = shapes,
            onCheckedChange = { onEvent(UnifiedPushSettingsEvent.SetEnabled(it)) },
        )
    }
    if (state.needsDistributor && !state.enabled) {
        item(key = GET_NTFY) { shapes ->
            val uris = LocalUriHandler.current
            SettingsListItem(onClick = { runCatching { uris.openUri(NTFY_ON_F_DROID) } }, shapes = shapes) {
                Text(stringResource(R.string.settings_unified_push_get_ntfy))
            }
        }
    }
    if (state.hasDailyLimit) {
        item(key = DAILY_LIMIT) { shapes ->
            SettingsListItem(
                shapes = shapes,
                supportingContent = { Text(stringResource(R.string.settings_unified_push_daily_limit)) },
            ) {
                Text(stringResource(R.string.settings_unified_push_daily_limit_title))
            }
        }
    }
}

/** Several push apps are installed: the user picks one, a single-choice list; closing it leaves push off. */
@Composable
internal fun UnifiedPushChoices(
    state: UnifiedPushSettingsUiState,
    onEvent: (UnifiedPushSettingsEvent) -> Unit,
) {
    if (state.choices.isEmpty()) return
    AlertDialog(
        onDismissRequest = { onEvent(UnifiedPushSettingsEvent.DismissChoices) },
        title = { Text(stringResource(R.string.settings_unified_push_choose)) },
        text = {
            Column(Modifier.selectableGroup()) {
                state.choices.forEachIndexed { index, choice ->
                    RadioItem(
                        label = choice.label,
                        selected = false,
                        enabled = true,
                        shapes = ListItemDefaults.segmentedShapes(index, state.choices.size),
                        onClick = { onEvent(UnifiedPushSettingsEvent.Choose(choice.packageName)) },
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = { onEvent(UnifiedPushSettingsEvent.DismissChoices) },
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(R.string.settings_unified_push_choose_cancel))
            }
        },
    )
}

private const val SWITCH = "unified_push"
private const val GET_NTFY = "unified_push_get_ntfy"
private const val DAILY_LIMIT = "unified_push_daily_limit"

/** ntfy's page on F-Droid, a link the user taps (ADR 0043, point 4). */
private const val NTFY_ON_F_DROID = "https://f-droid.org/packages/io.heckel.ntfy/"
