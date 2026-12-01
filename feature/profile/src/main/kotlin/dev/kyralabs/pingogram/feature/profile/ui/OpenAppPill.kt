package dev.kyralabs.pingogram.feature.profile.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import dev.kyralabs.pingogram.core.ui.text.bidiIsolated
import dev.kyralabs.pingogram.feature.profile.R
import dev.kyralabs.pingogram.core.ui.R as UiR

/**
 * A bot's "Open app" (owner decision 2026-12-01): its main Mini App, a tonal pill with the app's tiles; "Open app,
 * Pizza Bot" for screen readers, the bot's name [botName]. Nothing for a profile without one (null).
 */
@Composable
internal fun OpenAppPill(
    botName: String?,
    onEvent: (ProfileEvent) -> Unit,
) {
    if (botName == null) return
    val description = stringResource(R.string.profile_action_open_app_description, botName.bidiIsolated())
    ActionPill(
        icon = UiR.drawable.ic_bot_app,
        label = stringResource(R.string.profile_action_open_app),
        onClick = { onEvent(ProfileEvent.OpenMiniApp) },
        modifier = Modifier.semantics { contentDescription = description },
    )
}
