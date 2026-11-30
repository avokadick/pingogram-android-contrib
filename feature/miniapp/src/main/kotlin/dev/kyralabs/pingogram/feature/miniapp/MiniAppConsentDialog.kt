package dev.kyralabs.pingogram.feature.miniapp

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import dev.kyralabs.pingogram.core.ui.theme.spacing

/**
 * Before the first open of a bot's Mini App on this account (`docs/adr/0044-mini-apps.md` point 3), an `AlertDialog`:
 * "Open Pizza Bot?", that it is the bot's own website ([MiniAppConsent.host]) made by its developer, not by Telegram
 * or Pingogram; what Telegram gives it and where its privacy policy is (or `/privacy`); Telegram's Mini Apps terms;
 * for a link whose bot asks, "Allow Pizza Bot to send me messages" as a checkbox row, on at first as the login
 * button's dialog. "Cancel" closes the Mini App, "Open" opens it ([onOpen] with the checkbox).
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
                Text(stringResource(R.string.miniapp_consent_site, botName, consent.host))
                Text(dataNotice(consent.privacyPolicyUrl))
                Text(linked(R.string.miniapp_consent_terms, R.string.miniapp_consent_terms_link, TERMS_URL))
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

/** What Telegram gives the Mini App, and its privacy policy linked, or `/privacy` where the bot has none. */
@Composable
private fun dataNotice(privacyPolicyUrl: String?): AnnotatedString =
    if (privacyPolicyUrl == null) {
        val text = stringResource(R.string.miniapp_consent_data_no_policy)
        remember(text) { AnnotatedString(text) }
    } else {
        linked(R.string.miniapp_consent_data, R.string.miniapp_consent_policy, privacyPolicyUrl)
    }

/** Sentence [sentence] with its `%1$s` as link text [link] that opens [url] in the browser. */
@Composable
private fun linked(
    sentence: Int,
    link: Int,
    url: String,
): AnnotatedString {
    val linkText = stringResource(link)
    val text = stringResource(sentence, linkText)
    val color = MaterialTheme.colorScheme.primary
    // Remembered: a new link string each composition would have the text's links composed again, without end.
    return remember(text, linkText, url, color) {
        val styles = TextLinkStyles(SpanStyle(color = color))
        val start = text.indexOf(linkText)
        buildAnnotatedString {
            if (start < 0) {
                append(text)
            } else {
                append(text.substring(0, start))
                withLink(LinkAnnotation.Url(url, styles)) { append(linkText) }
                append(text.substring(start + linkText.length))
            }
        }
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
