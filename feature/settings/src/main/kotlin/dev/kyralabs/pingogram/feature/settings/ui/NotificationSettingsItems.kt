package dev.kyralabs.pingogram.feature.settings.ui

import androidx.annotation.StringRes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.kyralabs.pingogram.core.domain.model.NotificationScope
import dev.kyralabs.pingogram.core.domain.model.ScopeNotificationSettings
import dev.kyralabs.pingogram.core.domain.model.StoryNotifications
import dev.kyralabs.pingogram.feature.settings.R
import dev.kyralabs.pingogram.feature.settings.ui.unifiedpush.UnifiedPushChoices
import dev.kyralabs.pingogram.feature.settings.ui.unifiedpush.UnifiedPushSettingsEvent
import dev.kyralabs.pingogram.feature.settings.ui.unifiedpush.UnifiedPushSettingsUiState
import dev.kyralabs.pingogram.feature.settings.ui.unifiedpush.UnifiedPushTestResult
import dev.kyralabs.pingogram.feature.settings.ui.unifiedpush.unifiedPushItems

// The rows of the Notifications page: the defaults of a kind of chats, "Keep
// connected", and "Reset all notification settings" with its confirmation.

/**
 * The defaults of [scope]'s chats under its name: notifications on or off, message previews, mentions (groups) and
 * pinned messages (groups and channels) as switches, new stories (private chats, [storyItems]), then "Sound and
 * vibration", which opens the scope's notification channel in Android's settings (noting when the user turned it off
 * there, [channelBlocked]), and "Exceptions" ([onOpenExceptions]). Each switch sends [settings] with its change.
 */
@Composable
internal fun ScopeGroup(
    scope: NotificationScope,
    settings: ScopeNotificationSettings,
    channelBlocked: Boolean,
    onEvent: (NotificationSettingsEvent) -> Unit,
    onOpenExceptions: () -> Unit,
) {
    val change = { changed: ScopeNotificationSettings ->
        onEvent(NotificationSettingsEvent.ChangeScope(scope, changed))
    }
    SettingsGroup(title = stringResource(scope.titleRes())) {
        scopeSwitches(scope, settings, change)
        if (scope == NotificationScope.PrivateChats) storyItems(settings, change)
        item(key = SOUND) { shapes ->
            SettingsRow(
                title = stringResource(R.string.settings_notifications_sound),
                shapes = shapes,
                supportingContent = {
                    if (channelBlocked) {
                        Text(
                            text = stringResource(R.string.settings_notifications_sound_blocked),
                            color = MaterialTheme.colorScheme.error,
                        )
                    } else {
                        Text(stringResource(R.string.settings_notifications_sound_summary))
                    }
                },
                onClick = { onEvent(NotificationSettingsEvent.OpenChannelSettings(scope)) },
            )
        }
        item(key = EXCEPTIONS) { shapes ->
            SettingsRow(
                title = stringResource(R.string.settings_notifications_exceptions),
                shapes = shapes,
                supportingContent = { Text(stringResource(R.string.settings_notifications_exceptions_summary)) },
                onClick = onOpenExceptions,
            )
        }
    }
}

/**
 * The switches of [scope]'s group: notifications on or off, then message previews, mentions (groups) and pinned
 * messages (groups and channels), which stay in place dimmed while notifications are off
 * ([ScopeNotificationSettings.dependentsEnabled], owner decision 2026-11-19); each calls [change] with [settings]
 * changed.
 */
private fun SettingsGroupScope.scopeSwitches(
    scope: NotificationScope,
    settings: ScopeNotificationSettings,
    change: (ScopeNotificationSettings) -> Unit,
) {
    item(key = NOTIFY) { shapes ->
        SwitchItem(
            title = stringResource(R.string.settings_notifications_notify),
            summary = stringResource(scope.notifySummaryRes()),
            checked = !settings.isMuted,
            shapes = shapes,
            onCheckedChange = { change(settings.copy(isMuted = !it)) },
        )
    }
    item(key = PREVIEW) { shapes ->
        SwitchItem(
            title = stringResource(R.string.settings_notifications_preview),
            summary = stringResource(R.string.settings_notifications_preview_summary),
            checked = settings.showPreview,
            shapes = shapes,
            enabled = settings.dependentsEnabled,
            onCheckedChange = { change(settings.copy(showPreview = it)) },
        )
    }
    if (scope == NotificationScope.GroupChats) {
        item(key = MENTIONS) { shapes ->
            SwitchItem(
                title = stringResource(R.string.settings_notifications_mentions),
                summary = stringResource(R.string.settings_notifications_mentions_summary),
                checked = settings.mentions,
                shapes = shapes,
                enabled = settings.dependentsEnabled,
                onCheckedChange = { change(settings.copy(mentions = it)) },
            )
        }
    }
    if (scope != NotificationScope.PrivateChats) {
        item(key = PINNED) { shapes ->
            SwitchItem(
                title = stringResource(R.string.settings_notifications_pinned),
                summary = stringResource(R.string.settings_notifications_pinned_summary),
                checked = settings.pinnedMessages,
                shapes = shapes,
                enabled = settings.dependentsEnabled,
                onCheckedChange = { change(settings.copy(pinnedMessages = it)) },
            )
        }
    }
}

/**
 * The "Background" group (`foss` only): "Push through UnifiedPush" where the build offers it
 * (`docs/adr/0043-unifiedpush-for-foss.md`), with its footer, then "Keep connected", with what it costs right under the
 * switch: the battery a connection kept open uses, and the notification Android shows while it runs
 * (`docs/PERFORMANCE.md` §6). Once push works, "Keep connected" says it is not needed; both may stay on.
 */
@Composable
internal fun BackgroundGroup(
    keepConnected: Boolean,
    onKeepConnectedChange: (Boolean) -> Unit,
    unifiedPush: UnifiedPushSettingsUiState,
    onUnifiedPushEvent: (UnifiedPushSettingsEvent) -> Unit,
) {
    SettingsGroup(
        title = stringResource(R.string.settings_notifications_section_background),
        footer = if (unifiedPush.isOffered) stringResource(R.string.settings_unified_push_footer) else null,
    ) {
        if (unifiedPush.isOffered) unifiedPushItems(unifiedPush, onUnifiedPushEvent)
        item { shapes ->
            SwitchItem(
                title = stringResource(R.string.settings_keep_connected),
                summary =
                    stringResource(
                        if (unifiedPush.isRegistered) {
                            R.string.settings_keep_connected_not_needed
                        } else {
                            R.string.settings_keep_connected_summary
                        },
                    ),
                checked = keepConnected,
                shapes = shapes,
                onCheckedChange = onKeepConnectedChange,
            )
        }
    }
    UnifiedPushChoices(unifiedPush, onUnifiedPushEvent)
    UnifiedPushTestResult(unifiedPush, onUnifiedPushEvent)
}

/** "Reset all notification settings": destructive, so in the error role; disabled with progress while resetting. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ResetNotificationsItem(
    isResetting: Boolean,
    shapes: ListItemShapes,
    onClick: () -> Unit,
) {
    val resetting = stringResource(R.string.settings_notifications_resetting)
    SettingsRow(
        title = stringResource(R.string.settings_notifications_reset),
        shapes = shapes,
        supportingContent = { Text(stringResource(R.string.settings_notifications_reset_summary)) },
        trailingContent =
            if (isResetting) {
                { LoadingIndicator(Modifier.semantics { contentDescription = resetting }) }
            } else {
                null
            },
        onClick = onClick,
        enabled = !isResetting,
        colors = destructiveItemColors(),
    )
}

/** The destructive confirmation ([DestructiveDialog]): every chat's own settings and every default go. */
@Composable
internal fun ResetNotificationsDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    DestructiveDialog(
        icon = null,
        texts =
            DestructiveDialogTexts(
                title = stringResource(R.string.settings_notifications_reset_dialog_title),
                text = stringResource(R.string.settings_notifications_reset_dialog_text),
                confirm = stringResource(R.string.settings_notifications_reset_dialog_confirm),
            ),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
    )
}

/** The heading of [this] scope's group, and the title of its exceptions page's chats. */
@StringRes
internal fun NotificationScope.titleRes(): Int =
    when (this) {
        NotificationScope.PrivateChats -> R.string.settings_notifications_private_chats
        NotificationScope.GroupChats -> R.string.settings_notifications_groups
        NotificationScope.ChannelChats -> R.string.settings_notifications_channels
    }

@StringRes
private fun NotificationScope.notifySummaryRes(): Int =
    when (this) {
        NotificationScope.PrivateChats -> R.string.settings_notifications_notify_private_chats
        NotificationScope.GroupChats -> R.string.settings_notifications_notify_groups
        NotificationScope.ChannelChats -> R.string.settings_notifications_notify_channels
    }

private const val NOTIFY = "notify"
private const val PREVIEW = "preview"
private const val MENTIONS = "mentions"
private const val PINNED = "pinned"
private const val SOUND = "sound"
private const val EXCEPTIONS = "exceptions"

/**
 * "Other alerts" (owner decision 2026-11-19): "Reactions", the row that opens whom the account hears of reactions and
 * poll votes from, "Keyword alerts" (board 30), and "Contact joined Telegram" as a switch row once TDLib has said
 * whether it is on ([contactJoined]).
 */
@Composable
internal fun ReactionsGroup(
    contactJoined: Boolean?,
    onOpen: (NotificationSettingsPage) -> Unit,
    onContactJoinedChange: (Boolean) -> Unit,
) {
    SettingsGroup(title = stringResource(R.string.settings_notifications_section_other_alerts)) {
        item { shapes ->
            SettingsRow(
                title = stringResource(R.string.settings_reactions),
                shapes = shapes,
                supportingContent = { Text(stringResource(R.string.settings_reactions_summary)) },
                onClick = { onOpen(NotificationSettingsPage.Reactions) },
            )
        }
        item { shapes ->
            SettingsRow(
                title = stringResource(R.string.settings_keyword_alerts),
                shapes = shapes,
                supportingContent = { Text(stringResource(R.string.settings_keyword_alerts_summary)) },
                onClick = { onOpen(NotificationSettingsPage.KeywordAlerts) },
            )
        }
        if (contactJoined != null) {
            item { shapes ->
                SwitchItem(
                    title = stringResource(R.string.settings_contact_joined),
                    summary = stringResource(R.string.settings_contact_joined_summary),
                    checked = contactJoined,
                    shapes = shapes,
                    onCheckedChange = onContactJoinedChange,
                )
            }
        }
    }
}

/**
 * Whether a kind of chats' settings that matter only while its notifications are on can change: message previews,
 * mentions, pinned messages and new stories. They dim while it is off; sound and exceptions stay.
 */
internal val ScopeNotificationSettings.dependentsEnabled: Boolean get() = !isMuted

/** Whether "Name who posted" can change: only while new stories notify, and the kind's notifications are on. */
internal val ScopeNotificationSettings.storyPosterEnabled: Boolean
    get() = dependentsEnabled && stories != StoryNotifications.None
