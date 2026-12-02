package dev.kyralabs.pingogram.feature.settings.ui.unifiedpush

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import dev.kyralabs.pingogram.core.domain.model.PushTestResult
import dev.kyralabs.pingogram.core.ui.link.rememberAppUriHandler
import dev.kyralabs.pingogram.core.ui.preview.PingogramPreview
import dev.kyralabs.pingogram.core.ui.preview.PingogramPreviews
import dev.kyralabs.pingogram.core.ui.theme.spacing
import dev.kyralabs.pingogram.feature.settings.R
import dev.kyralabs.pingogram.feature.settings.ui.NotificationSettingsScreen
import dev.kyralabs.pingogram.feature.settings.ui.RadioItem
import dev.kyralabs.pingogram.feature.settings.ui.SettingsGroupScope
import dev.kyralabs.pingogram.feature.settings.ui.SettingsListItem
import dev.kyralabs.pingogram.feature.settings.ui.SwitchItem
import dev.kyralabs.pingogram.feature.settings.ui.preview.SettingsPreviewData
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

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
            val uris = rememberAppUriHandler()
            SettingsListItem(onClick = { runCatching { uris.openUri(NTFY_ON_F_DROID) } }, shapes = shapes) {
                Text(stringResource(R.string.settings_unified_push_get_ntfy))
            }
        }
    }
    if (state.showsTest) {
        item(key = TEST) { shapes -> TestRow(state.isTesting, shapes, onEvent) }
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

/** "Send test notification": says that it contacts the push server, and while a test is out, that it is waiting. */
@Composable
private fun TestRow(
    isTesting: Boolean,
    shapes: ListItemShapes,
    onEvent: (UnifiedPushSettingsEvent) -> Unit,
) {
    val summary =
        if (isTesting) R.string.settings_unified_push_test_sending else R.string.settings_unified_push_test_summary
    SettingsListItem(
        onClick = { onEvent(UnifiedPushSettingsEvent.SendTest) },
        shapes = shapes,
        enabled = !isTesting,
        supportingContent = { Text(stringResource(summary)) },
    ) {
        Text(stringResource(R.string.settings_unified_push_test))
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

/** Push through UnifiedPush on: its push app named, ntfy.sh's daily limit said, and Keep connected not needed. */
@PingogramPreviews
@Composable
private fun NotificationSettingsScreenUnifiedPushPreview() {
    PingogramPreview {
        NotificationSettingsScreen(
            state = SettingsPreviewData.notifications,
            onEvent = {},
            onOpen = {},
            onBack = {},
            unifiedPush = SettingsPreviewData.unifiedPushOnNtfySh,
        )
    }
}

/** No push app installed: the switch stays off, says why and links to ntfy on F-Droid. */
@PingogramPreviews
@Composable
private fun NotificationSettingsScreenNeedsDistributorPreview() {
    PingogramPreview {
        NotificationSettingsScreen(
            state = SettingsPreviewData.notifications,
            onEvent = {},
            onOpen = {},
            onBack = {},
            unifiedPush = UnifiedPushSettingsUiState(isOffered = true, needsDistributor = true),
        )
    }
}

/**
 * What the test push showed, until the user closes it; each says it holds for the network the phone is on now. A gone
 * registration offers to set push up again, the only way it registers anew (ADR 0043, point 4).
 */
@Composable
internal fun UnifiedPushTestResult(
    state: UnifiedPushSettingsUiState,
    onEvent: (UnifiedPushSettingsEvent) -> Unit,
) {
    val result = state.testResult ?: return
    val close = { onEvent(UnifiedPushSettingsEvent.DismissTestResult) }
    val isGone = result == PushTestResult.RegistrationGone
    val confirm =
        if (isGone) R.string.settings_unified_push_test_set_up_again else R.string.settings_unified_push_test_done
    AlertDialog(
        onDismissRequest = close,
        title = { Text(stringResource(result.titleRes())) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium)) {
                Text(resultText(result))
                Text(stringResource(R.string.settings_unified_push_test_network))
            }
        },
        confirmButton = {
            TextButton(
                onClick = { if (isGone) onEvent(UnifiedPushSettingsEvent.SetUpAgain) else close() },
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(confirm))
            }
        },
        dismissButton =
            if (isGone) {
                {
                    TextButton(onClick = close, shapes = ButtonDefaults.shapes()) {
                        Text(stringResource(R.string.settings_unified_push_choose_cancel))
                    }
                }
            } else {
                null
            },
    )
}

private fun PushTestResult.titleRes(): Int =
    when (this) {
        PushTestResult.Works -> R.string.settings_unified_push_test_works_title
        is PushTestResult.DailyLimit -> R.string.settings_unified_push_test_limit_title
        PushTestResult.RegistrationGone -> R.string.settings_unified_push_test_gone_title
        PushTestResult.NotDelivering -> R.string.settings_unified_push_test_failed_title
    }

/** The result in words; the daily limit's reset in the phone's zone, as the language writes a date and time. */
@Composable
private fun resultText(result: PushTestResult): String =
    when (result) {
        PushTestResult.Works -> {
            stringResource(R.string.settings_unified_push_test_works_text)
        }

        is PushTestResult.DailyLimit -> {
            val locale = LocalConfiguration.current.locales[0]
            result.resetsAt?.let { at ->
                val formatter =
                    DateTimeFormatter
                        .ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                        .withLocale(locale)
                        .withZone(ZoneId.systemDefault())
                stringResource(R.string.settings_unified_push_test_limit_text, formatter.format(at))
            } ?: stringResource(R.string.settings_unified_push_test_limit_text_unknown)
        }

        PushTestResult.RegistrationGone -> {
            stringResource(R.string.settings_unified_push_test_gone_text)
        }

        PushTestResult.NotDelivering -> {
            stringResource(R.string.settings_unified_push_test_failed_text)
        }
    }

private const val SWITCH = "unified_push"
private const val TEST = "unified_push_test"
private const val GET_NTFY = "unified_push_get_ntfy"
private const val DAILY_LIMIT = "unified_push_daily_limit"

/** ntfy's page on F-Droid, a link the user taps (ADR 0043, point 4). */
private const val NTFY_ON_F_DROID = "https://f-droid.org/packages/io.heckel.ntfy/"
