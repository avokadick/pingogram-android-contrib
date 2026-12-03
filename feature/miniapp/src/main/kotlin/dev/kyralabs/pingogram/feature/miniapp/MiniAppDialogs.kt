package dev.kyralabs.pingogram.feature.miniapp

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import dev.kyralabs.pingogram.core.ui.theme.spacing
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppPopup
import dev.kyralabs.pingogram.feature.miniapp.bridge.PopupButton
import dev.kyralabs.pingogram.feature.miniapp.bridge.PopupButtonType

/**
 * The page's popup (`web_app_open_popup`) as an `AlertDialog`: its title and message, its one to three buttons in its
 * order, wrapping at large font sizes, a destructive one in `error`; ok, close and cancel named by the app where the
 * page gave no text. [onClosed] gets the pressed button's id, or null when the popup was dismissed.
 */
@Composable
internal fun MiniAppPopupDialog(
    popup: MiniAppPopup,
    onClosed: (String?) -> Unit,
) {
    AlertDialog(
        onDismissRequest = { onClosed(null) },
        title = popup.title?.let { title -> { Text(title) } },
        text = { Text(popup.message) },
        confirmButton = {
            val gap = Arrangement.spacedBy(MaterialTheme.spacing.small, Alignment.End)
            FlowRow(horizontalArrangement = gap) {
                popup.buttons.forEach { button ->
                    val colors =
                        if (button.type == PopupButtonType.Destructive) {
                            ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                        } else {
                            ButtonDefaults.textButtonColors()
                        }
                    TextButton(onClick = { onClosed(button.id) }, colors = colors) { Text(label(button)) }
                }
            }
        },
    )
}

@Composable
private fun label(button: PopupButton): String =
    button.text ?: when (button.type) {
        PopupButtonType.Close -> stringResource(R.string.miniapp_popup_close)
        PopupButtonType.Cancel -> stringResource(R.string.miniapp_popup_cancel)
        else -> stringResource(R.string.miniapp_popup_ok)
    }

/**
 * Whether to close the Mini App named [title], where its page asked to be asked (`web_app_setup_closing_behavior`):
 * "Cancel" keeps it ([onKeep], also on dismiss), "Close" closes it.
 */
@Composable
internal fun MiniAppCloseDialog(
    title: String,
    onClose: () -> Unit,
    onKeep: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onKeep,
        title = { Text(stringResource(R.string.miniapp_close_title, title)) },
        text = { Text(stringResource(R.string.miniapp_close_body)) },
        confirmButton = { TextButton(onClick = onClose) { Text(stringResource(R.string.miniapp_close_confirm)) } },
        dismissButton = { TextButton(onClick = onKeep) { Text(stringResource(R.string.miniapp_close_keep)) } },
    )
}

/**
 * What the page of bot [botName]'s Mini App asks to do for the user ([question]), which happens only on "Allow" or
 * "Share" ([onAnswer] true); "Cancel" or "Don't allow" answers false, a dismissal null.
 */
@Composable
internal fun MiniAppQuestionDialog(
    question: MiniAppQuestion,
    botName: String,
    onAnswer: (Boolean?) -> Unit,
) {
    val texts =
        when (question) {
            MiniAppQuestion.WriteAccess -> {
                QuestionTexts(
                    R.string.miniapp_write_access_title,
                    R.string.miniapp_write_access_body,
                    R.string.miniapp_allow,
                )
            }

            MiniAppQuestion.Phone -> {
                QuestionTexts(R.string.miniapp_phone_title, R.string.miniapp_phone_body, R.string.miniapp_share_phone)
            }

            MiniAppQuestion.Location -> {
                QuestionTexts(
                    R.string.miniapp_location_title,
                    R.string.miniapp_location_body,
                    R.string.miniapp_allow,
                    R.string.miniapp_dont_allow,
                )
            }
        }
    AlertDialog(
        onDismissRequest = { onAnswer(null) },
        title = { Text(stringResource(texts.title, botName)) },
        text = { Text(stringResource(texts.body, botName)) },
        confirmButton = { TextButton(onClick = { onAnswer(true) }) { Text(stringResource(texts.confirm)) } },
        dismissButton = { TextButton(onClick = { onAnswer(false) }) { Text(stringResource(texts.refuse)) } },
    )
}

/** The question's strings: its [title] and [body] name the bot; then its buttons. */
private data class QuestionTexts(
    @param:StringRes val title: Int,
    @param:StringRes val body: Int,
    @param:StringRes val confirm: Int,
    @param:StringRes val refuse: Int = R.string.miniapp_cancel,
)
