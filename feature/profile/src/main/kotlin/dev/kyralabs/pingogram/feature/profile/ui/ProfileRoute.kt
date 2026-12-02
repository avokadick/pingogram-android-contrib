package dev.kyralabs.pingogram.feature.profile.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.os.Build
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.core.ui.component.LocalMiniAppSettingsLauncher
import dev.kyralabs.pingogram.core.ui.link.rememberAppUriHandler
import dev.kyralabs.pingogram.core.ui.sticker.LocalCustomEmoji
import dev.kyralabs.pingogram.core.ui.sticker.rememberCustomEmojiRenderer
import dev.kyralabs.pingogram.core.ui.text.bidiIsolated
import dev.kyralabs.pingogram.core.ui.text.errorMessage
import dev.kyralabs.pingogram.core.ui.text.isDebuggable
import dev.kyralabs.pingogram.core.ui.text.resolve
import dev.kyralabs.pingogram.feature.profile.R
import dev.kyralabs.pingogram.feature.profile.notes.ChatNoteDialog
import dev.kyralabs.pingogram.feature.profile.notes.ChatNoteSlot
import dev.kyralabs.pingogram.feature.profile.notes.ChatNoteViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * The profile of the route's user: hoists its [ProfileViewModel] and handles its [ProfileEffect]s. Chats open through
 * [onOpenChat] (the private chat, a secret chat, a group a mention named), other profiles through [onOpenProfile]; the
 * shared media's photos, videos and GIFs open in the media viewer through [onOpenMedia], its files, songs and voice
 * messages in the chat at their message through [onOpenMessage], and its links in the browser. The app navigates with
 * these, as features do not know each other. [onEditContact], where given, opens the contact editor for the user;
 * [onExportChat], where given, the export page of the private chat (`docs/adr/0021-chat-export.md`); [onChatWallpaper],
 * where given, the private chat's own wallpaper page (owner decision 2026-11-20); [onOpenMiniApp], where given, a bot's
 * Mini App screen ("Open app"), which says Pingogram can't open it without.
 * Errors and what was done are snackbars; copied text goes to the clipboard (with a snackbar before Android 13, which
 * confirms copies itself), a phone number to the dialer (`ACTION_DIAL`, no permission), a username's link to the
 * system's share sheet. The dialogs, the note dialog and the report sheet show over the screen while the view model has
 * one.
 */
@Suppress("LongParameterList") // The app's navigation from the profile.
@Composable
internal fun ProfileRoute(
    onBack: (() -> Unit)?,
    onOpenChat: (chatId: Long) -> Unit,
    onOpenProfile: (userId: Long) -> Unit,
    onOpenMedia: (chatId: Long, messageId: Long) -> Unit,
    onOpenMessage: (chatId: Long, messageId: Long) -> Unit,
    modifier: Modifier = Modifier,
    onEditContact: ((userId: Long) -> Unit)? = null,
    onExportChat: ((chatId: Long) -> Unit)? = null,
    onChatWallpaper: ((chatId: Long) -> Unit)? = null,
    stories: ProfileStoriesSlot? = null,
    profileMusic: ProfileMusicSlot? = null,
    onChatDeleted: (() -> Unit)? = null,
    onOpenMiniApp: ((MiniAppRoute) -> Unit)? = null,
    viewModel: ProfileViewModel = hiltViewModel(),
    notesViewModel: ChatNoteViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val media by viewModel.media.collectAsStateWithLifecycle()
    val notes by notesViewModel.state.collectAsStateWithLifecycle()
    // A person's private chat is the one the name and note belong to, once the profile knows it.
    LaunchedEffect(media.chatId) { media.chatId?.let(notesViewModel::open) }
    val reportSheet by viewModel.reportSheet.collectAsStateWithLifecycle()
    val noteEditor by viewModel.noteEditor.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val uriHandler = rememberAppUriHandler()
    val currentOnOpenMedia by rememberUpdatedState(onOpenMedia)
    val currentOnOpenMessage by rememberUpdatedState(onOpenMessage)
    val mediaActions =
        remember(uriHandler) {
            SharedMediaActions(
                onOpenMedia = { chatId, messageId -> currentOnOpenMedia(chatId, messageId) },
                onOpenMessage = { chatId, messageId -> currentOnOpenMessage(chatId, messageId) },
                onOpenUrl = { url -> runCatching { uriHandler.openUri(url) } },
            )
        }
    ProfileEffects(
        effects = viewModel.effects,
        snackbarHostState = snackbarHostState,
        onOpenChat = onOpenChat,
        onOpenProfile = onOpenProfile,
        onChatDeleted = onChatDeleted ?: onBack ?: {},
        onOpenMiniApp = onOpenMiniApp,
    )
    val userId = (state as? ProfileUiState.Content)?.header?.userId
    val exportChatId = (state as? ProfileUiState.Content)?.actions?.exportChatId
    val header = (state as? ProfileUiState.Content)?.header
    val emojiStatus: EmojiStatusViewModel = hiltViewModel()
    LaunchedEffect(header?.emojiStatusId) { header?.emojiStatusId?.let(emojiStatus::show) }
    CompositionLocalProvider(LocalCustomEmoji provides rememberCustomEmojiRenderer(emojiStatus.customEmoji)) {
        ProfileScreen(
            state = state,
            media = media,
            onEvent = viewModel::onEvent,
            onMediaEvent = viewModel::onMediaEvent,
            onBack = onBack,
            mediaActions = mediaActions,
            modifier = modifier,
            onEditContact = if (onEditContact != null && userId != null) ({ onEditContact(userId) }) else null,
            onExportChat = if (onExportChat != null && exportChatId != null) ({ onExportChat(exportChatId) }) else null,
            onChatWallpaper =
                if (onChatWallpaper != null && exportChatId != null) ({ onChatWallpaper(exportChatId) }) else null,
            snackbarHostState = snackbarHostState,
            stories = stories,
            profileMusic = profileMusic,
            notes = ChatNoteSlot(notes, notesViewModel::onEvent).takeIf { hasLocalNotes(state) },
        )
    }
    ProfileDialogs((state as? ProfileUiState.Content)?.dialog, viewModel::onEvent)
    reportSheet?.let { ReportProfileSheet(it, viewModel.reportComment, viewModel::onEvent) }
    noteEditor?.let { ContactNoteDialog(it, viewModel::onEvent) }
    notes.editor?.let { ChatNoteDialog(it, notesViewModel::onEvent) }
}

/**
 * Handles [effects]: chats and profiles open through [onOpenChat] and [onOpenProfile]; copied text goes to the
 * clipboard through [copyText], a phone number to the dialer through [dial], a link to the share sheet through
 * [share]; errors, blocking and reporting are snackbars, the newest replacing the one shown; "Mini Apps are off" has
 * "Settings" (Settings → Chats, `LocalMiniAppSettingsLauncher`) where the app gives it.
 */
@Suppress("LongParameterList") // The effects, the snackbars, the navigation, and the platform actions tests replace.
@Composable
internal fun ProfileEffects(
    effects: Flow<ProfileEffect>,
    snackbarHostState: SnackbarHostState,
    onOpenChat: (chatId: Long) -> Unit,
    onOpenProfile: (userId: Long) -> Unit,
    onChatDeleted: () -> Unit = {},
    onOpenMiniApp: ((MiniAppRoute) -> Unit)? = null,
    copyText: Context.(text: String) -> Unit = Context::copyPlainText,
    dial: Context.(phoneNumber: String) -> Boolean = Context::dial,
    share: Context.(text: String) -> Unit = Context::shareText,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val showDetails = isDebuggable()
    val currentOnOpenChat by rememberUpdatedState(onOpenChat)
    val currentOnOpenProfile by rememberUpdatedState(onOpenProfile)
    val currentOnChatDeleted by rememberUpdatedState(onChatDeleted)
    val currentOnOpenMiniApp by rememberUpdatedState(onOpenMiniApp)
    val openMiniAppSettings by rememberUpdatedState(LocalMiniAppSettingsLauncher.current)
    LaunchedEffect(effects) {
        var snackbar: Job? = null
        effects.collect { effect ->
            val message =
                when (effect) {
                    is ProfileEffect.OpenChat -> {
                        currentOnOpenChat(effect.chatId)
                        ""
                    }

                    is ProfileEffect.OpenProfile -> {
                        currentOnOpenProfile(effect.userId)
                        ""
                    }

                    is ProfileEffect.ShowError -> {
                        errorMessage(resources, effect.error, showDetails)
                    }

                    is ProfileEffect.OpenMiniApp, ProfileEffect.MiniAppsOff, is ProfileEffect.MiniAppRestricted -> {
                        resources.miniApp(effect, currentOnOpenMiniApp)
                    }

                    is ProfileEffect.CopyText -> {
                        context.copyText(effect.text)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) "" else resources.copied(effect.what)
                    }

                    is ProfileEffect.Dial -> {
                        if (context.dial(effect.phoneNumber)) "" else resources.getString(R.string.profile_no_dialer)
                    }

                    is ProfileEffect.Share -> {
                        context.share(effect.text)
                        ""
                    }

                    ProfileEffect.ChatDeleted -> {
                        currentOnChatDeleted()
                        ""
                    }

                    is ProfileEffect.BlockChanged,
                    is ProfileEffect.BirthdaySuggested,
                    ProfileEffect.Reported,
                    ProfileEffect.ReportNeedsMessages,
                    -> {
                        resources.notice(effect)
                    }
                }
            if (message.isNotEmpty()) {
                // Cancelling showSnackbar dismisses its snackbar.
                snackbar?.cancel()
                snackbar = launch { snackbarHostState.showNotice(message, effect, resources, openMiniAppSettings) }
            }
        }
    }
}

/** What a snackbar says after blocking, suggesting a birthday or reporting; empty for the other effects. */
private fun Resources.notice(effect: ProfileEffect): String =
    when (effect) {
        is ProfileEffect.BlockChanged -> {
            val name = effect.name.resolve(this).bidiIsolated()
            getString(if (effect.blocked) R.string.profile_blocked else R.string.profile_unblocked, name).bidiIsolated()
        }

        is ProfileEffect.BirthdaySuggested -> {
            getString(R.string.profile_birthday_suggested, effect.name.bidiIsolated()).bidiIsolated()
        }

        ProfileEffect.Reported -> {
            getString(R.string.profile_reported)
        }

        ProfileEffect.ReportNeedsMessages -> {
            getString(R.string.profile_report_needs_messages)
        }

        else -> {
            ""
        }
    }

/**
 * A Mini App's effect: its screen opens through [open] (nothing where the app has none, a preview), with nothing to
 * say; or a snackbar's text: Telegram's reason for a restricted bot, or that Mini Apps are off.
 */
private fun Resources.miniApp(
    effect: ProfileEffect,
    open: ((MiniAppRoute) -> Unit)?,
): String =
    when (effect) {
        is ProfileEffect.MiniAppRestricted -> {
            effect.reason
        }

        is ProfileEffect.OpenMiniApp -> {
            open?.invoke(effect.route)
            ""
        }

        else -> {
            getString(R.string.profile_mini_apps_off)
        }
    }

/** Shows [message]; "Mini Apps are off" offers "Settings", which runs [openMiniAppSettings] where the app gives it. */
private suspend fun SnackbarHostState.showNotice(
    message: String,
    effect: ProfileEffect,
    resources: Resources,
    openMiniAppSettings: (() -> Unit)?,
) {
    val settings = openMiniAppSettings.takeIf { effect == ProfileEffect.MiniAppsOff }
    val label = settings?.let { resources.getString(R.string.profile_mini_apps_settings) }
    if (showSnackbar(message, label) == SnackbarResult.ActionPerformed) settings?.invoke()
}

/** What a snackbar says after copying, before Android 13. */
private fun Resources.copied(what: CopiedText): String =
    getString(
        when (what) {
            CopiedText.Username -> R.string.profile_username_copied
            CopiedText.Phone -> R.string.profile_phone_copied
            CopiedText.Bio -> R.string.profile_bio_copied
            CopiedText.Id -> R.string.profile_id_copied
        },
    )

/** Puts [text] on the clipboard as plain text, labelled for the system's clipboard preview. */
internal fun Context.copyPlainText(text: String) {
    val clipboard = getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.profile_copy_label), text))
}

/** Opens the dialer with [phoneNumber] (`ACTION_DIAL`, which needs no permission); false if no app dials. */
internal fun Context.dial(phoneNumber: String): Boolean =
    try {
        startActivity(Intent(Intent.ACTION_DIAL, "tel:$phoneNumber".toUri()))
        true
    } catch (_: ActivityNotFoundException) {
        false
    }

/** Shares [text] through the system's share sheet. */
internal fun Context.shareText(text: String) {
    val send =
        Intent(Intent.ACTION_SEND)
            .setType("text/plain")
            .putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(send, getString(R.string.profile_share_title)))
}

/**
 * Whether the profile gets "On this phone" (`REQUIREMENTS.md` FR-X20): a bot's, or someone's who is not a contact;
 * contacts keep Telegram's own name and note, and one's own profile and a deleted account have neither (owner
 * decision 2026-11-25).
 */
internal fun hasLocalNotes(state: ProfileUiState): Boolean {
    val actions = (state as? ProfileUiState.Content)?.actions ?: return false
    return actions.isBot || actions.contact == ContactAction.Add
}
