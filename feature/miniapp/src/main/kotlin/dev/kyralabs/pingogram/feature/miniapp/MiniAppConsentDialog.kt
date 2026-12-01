package dev.kyralabs.pingogram.feature.miniapp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import dev.kyralabs.pingogram.core.ui.theme.spacing

/**
 * Before the first open of a bot's Mini App on this account (`docs/adr/0044-mini-apps.md` point 3), an `AlertDialog`:
 * "Open Pizza Bot?", that it is the bot's own website ([MiniAppConsent.host]) made by its developer, not by Telegram
 * or Pingogram; for a link's bot that Telegram adds to the attachment menu, that opening it adds the bot there and
 * accepts the Mini Apps terms; what Telegram gives it, and that its privacy policy says what it does with it (or to
 * send `/privacy` to the bot without one); "Privacy policy" and Telegram's "Mini Apps terms" as buttons that open
 * them in the browser; for a link whose bot asks, "Allow Pizza Bot to send me messages" as a checkbox row, on at
 * first as the login button's dialog. "Cancel" closes the Mini App, "Open" opens it ([onOpen] with the checkbox).
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MiniAppConsentDialog(
    botName: String,
    consent: MiniAppConsent,
    onOpen: (allowWriteAccess: Boolean) -> Unit,
    onCancel: () -> Unit,
) {
    var allowWriteAccess by rememberSaveable { mutableStateOf(true) }
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text(stringResource(R.string.miniapp_consent_title, botName)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.medium),
            ) {
                Text(stringResource(R.string.miniapp_consent_site, consent.host))
                if (consent.addsToAttachmentMenu) {
                    Text(stringResource(R.string.miniapp_consent_attachment_menu, botName))
                }
                val policyUrl = consent.privacyPolicyUrl?.trim()?.takeIf(::isWebUrl)
                Text(stringResource(dataNotice(hasPolicy = policyUrl != null)))
                ConsentLinks(policyUrl)
                if (consent.asksWriteAccess) {
                    WriteAccessRow(botName, allowWriteAccess) { allowWriteAccess = it }
                }
            }
        },
        confirmButton = {
            val open = { onOpen(consent.asksWriteAccess && allowWriteAccess) }
            TextButton(onClick = open, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.miniapp_consent_open))
            }
        },
        dismissButton = {
            TextButton(onClick = onCancel, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.miniapp_consent_cancel))
            }
        },
    )
}

/** What Telegram gives the Mini App, and where it says what it does with it. */
private fun dataNotice(hasPolicy: Boolean) =
    if (hasPolicy) R.string.miniapp_consent_data else R.string.miniapp_consent_data_no_policy

/** The bot's privacy policy, where it has one, and Telegram's Mini Apps terms: buttons opening them in the browser. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ConsentLinks(privacyPolicyUrl: String?) {
    val uriHandler = LocalUriHandler.current
    FlowRow(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small)) {
        if (privacyPolicyUrl != null) {
            TextButton(onClick = { uriHandler.tryOpen(privacyPolicyUrl) }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.miniapp_consent_policy))
            }
        }
        TextButton(onClick = { uriHandler.tryOpen(TERMS_URL) }, shapes = ButtonDefaults.shapes()) {
            Text(stringResource(R.string.miniapp_consent_terms))
        }
    }
}

private fun isWebUrl(url: String): Boolean =
    url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)

private fun UriHandler.tryOpen(uri: String) {
    try {
        openUri(uri)
    } catch (_: IllegalArgumentException) {
        // No app can open the link; nothing else to do.
    }
}

/** "Allow Pizza Bot to send me messages", the whole row toggling its checkbox, at least 48 dp tall. */
@Composable
private fun WriteAccessRow(
    botName: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .toggleable(checked, role = Role.Checkbox, onValueChange = onCheckedChange),
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Text(
            text = stringResource(R.string.miniapp_consent_write_access, botName),
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Telegram's Mini Apps terms (`docs/adr/0044-mini-apps.md`, Sources). */
private const val TERMS_URL = "https://telegram.org/tos/mini-apps"
