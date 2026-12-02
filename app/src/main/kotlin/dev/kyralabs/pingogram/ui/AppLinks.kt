package dev.kyralabs.pingogram.ui

import android.content.Context
import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import dev.kyralabs.pingogram.MainActivityUiState
import dev.kyralabs.pingogram.R
import dev.kyralabs.pingogram.core.domain.model.LinkSubject
import dev.kyralabs.pingogram.core.domain.model.SettingsPage
import dev.kyralabs.pingogram.core.domain.model.SharedContent
import dev.kyralabs.pingogram.core.ui.component.LoadingIndicatorDelay
import dev.kyralabs.pingogram.core.ui.component.LocalVoiceChats
import dev.kyralabs.pingogram.core.ui.component.floatingToolbarInsets
import dev.kyralabs.pingogram.core.ui.link.rememberPlatformUriHandler
import dev.kyralabs.pingogram.core.ui.text.errorMessage
import dev.kyralabs.pingogram.core.ui.text.isDebuggable
import dev.kyralabs.pingogram.feature.chat.navigation.ShareNotices
import dev.kyralabs.pingogram.feature.chat.ui.share.ShareInbox
import dev.kyralabs.pingogram.link.LinkDispatcher
import dev.kyralabs.pingogram.link.LinkEffect
import dev.kyralabs.pingogram.link.LinkNotice
import dev.kyralabs.pingogram.link.LinkUriHandler
import dev.kyralabs.pingogram.link.openInBrowser
import dev.kyralabs.pingogram.navigation.OpenLinkEffect
import dev.kyralabs.pingogram.navigation.OpenShareEffect
import dev.kyralabs.pingogram.navigation.isInMainGraph
import dev.kyralabs.pingogram.navigation.openLinkTarget
import dev.kyralabs.pingogram.navigation.openSettings
import dev.kyralabs.pingogram.navigation.openShare
import dev.kyralabs.pingogram.navigation.rememberChatBesideList
import dev.kyralabs.pingogram.share.IncomingShare
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * The app's [UriHandler] (`LocalAppUriHandler`, provided by `MainActivity` around the app): Telegram links tapped
 * anywhere in the app open through [links] while someone is logged in ([LinkUriHandler]); signed out, or without
 * [links], they open in a browser. Every other link goes to [platform], the system's handler, without its tracking
 * parameters while [cleansLinks] (`REQUIREMENTS.md` FR-X8).
 */
@Composable
internal fun rememberLinkUriHandler(
    links: LinkDispatcher?,
    uiState: MainActivityUiState,
    cleansLinks: Boolean = false,
    platform: UriHandler = rememberPlatformUriHandler(),
): UriHandler {
    val context = LocalContext.current
    val currentUiState by rememberUpdatedState(uiState)
    val currentCleansLinks by rememberUpdatedState(cleansLinks)
    return remember(links, platform, context) {
        LinkUriHandler(platform, cleansLinks = { currentCleansLinks }) { link ->
            if (links != null && currentUiState == MainActivityUiState.SignedIn) {
                links.open(link)
            } else {
                // As the platform's handler does when no app opens the link.
                require(context.openInBrowser(link)) { "No app opens the link" }
            }
        }
    }
}

/**
 * Carries out what comes of opening links ([LinkDispatcher.effects], `docs/adr/0013-deep-links.md`): the screen of a
 * target ([openLinkTarget]; search through [onOpenSearch], a message to share through [onShare]), or a snackbar in
 * [snackbars] saying why the link does not open, with "Open in browser" for a web link Pingogram does not open, or
 * "Settings" (Settings → Chats) for a Mini App while Mini Apps are off. While
 * a link is looked up for longer than [LoadingIndicatorDelay], a snackbar says so, with "Cancel"; it goes as soon as
 * the link resolves. Nothing opens outside the signed-in app.
 */
@Composable
internal fun LinkEffects(
    links: LinkDispatcher,
    navController: NavHostController,
    snackbars: SnackbarHostState,
    onOpenSearch: () -> Unit,
    onShare: (SharedContent) -> Unit = {},
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val showDetails = isDebuggable()
    val currentOnOpenSearch by rememberUpdatedState(onOpenSearch)
    val currentOnShare by rememberUpdatedState(onShare)
    val besideList by rememberChatBesideList()
    val voiceChats = LocalVoiceChats.current
    LaunchedEffect(links, navController, snackbars) {
        links.effects.collect { effect ->
            when (effect) {
                is LinkEffect.Open -> {
                    val opened =
                        navController.currentDestination.isInMainGraph() &&
                            navController.openLinkTarget(
                                target = effect.target,
                                fromOutside = effect.fromOutside,
                                onOpenSearch = currentOnOpenSearch,
                                onShare = currentOnShare,
                                besideList = besideList,
                                onJoinGroupCall = voiceChats?.let { it::joinConference },
                            )
                    if (!opened) launch { snackbars.showSnackbar(resources.getString(R.string.link_not_yet)) }
                }

                is LinkEffect.Notice -> {
                    val message = noticeText(resources, effect.notice, showDetails)
                    if (message.isNotEmpty()) {
                        launch { snackbars.showNotice(message, noticeAction(effect.notice), context, navController) }
                    }
                }
            }
        }
    }
    val resolving by links.isResolving.collectAsStateWithLifecycle()
    LaunchedEffect(resolving, snackbars) {
        if (!resolving) return@LaunchedEffect
        delay(LoadingIndicatorDelay)
        val result =
            snackbars.showSnackbar(
                message = resources.getString(R.string.link_opening),
                actionLabel = resources.getString(R.string.link_opening_cancel),
                duration = SnackbarDuration.Indefinite,
            )
        if (result == SnackbarResult.ActionPerformed) links.cancel()
    }
}

/**
 * Shows [message] with [action], if any, for longer and dismissable: a web link opens in the browser (a snackbar says
 * where no browser can), Settings → Chats opens where Mini Apps are off.
 */
private suspend fun SnackbarHostState.showNotice(
    message: String,
    action: NoticeAction?,
    context: Context,
    navController: NavHostController,
) {
    val resources = context.resources
    val result =
        showSnackbar(
            message = message,
            actionLabel = action?.let { resources.getString(it.label) },
            withDismissAction = action != null,
            duration = if (action != null) SnackbarDuration.Long else SnackbarDuration.Short,
        )
    if (result != SnackbarResult.ActionPerformed || action == null) return
    when (action) {
        is NoticeAction.Browser -> {
            if (!context.openInBrowser(action.url)) showSnackbar(resources.getString(R.string.link_no_browser))
        }

        NoticeAction.MiniAppSettings -> {
            navController.openSettings(SettingsPage.Chats)
        }
    }
}

/**
 * What a notice's snackbar offers: the browser for a web link Pingogram does not open, Settings where Mini Apps are
 * off.
 */
private sealed class NoticeAction(
    @StringRes val label: Int,
) {
    class Browser(
        val url: String,
    ) : NoticeAction(R.string.link_open_in_browser)

    data object MiniAppSettings : NoticeAction(R.string.link_mini_apps_settings)
}

private fun noticeAction(notice: LinkNotice): NoticeAction? =
    when (notice) {
        is LinkNotice.Unsupported -> notice.browserUrl?.let(NoticeAction::Browser)
        LinkNotice.MiniAppsOff -> NoticeAction.MiniAppSettings
        else -> null
    }

/** The snackbar's text for [notice]; empty for an error that shows nothing (`DomainError.Silent`). */
internal fun noticeText(
    resources: Resources,
    notice: LinkNotice,
    showDetails: Boolean,
): String =
    when (notice) {
        is LinkNotice.Unsupported -> {
            resources.getString(R.string.link_not_supported)
        }

        LinkNotice.LoginCode -> {
            resources.getString(R.string.link_login_code)
        }

        LinkNotice.MiniAppsOff -> {
            resources.getString(R.string.link_mini_apps_off)
        }

        is LinkNotice.Restricted -> {
            notice.reason
        }

        is LinkNotice.NotFound -> {
            resources.getString(
                when (notice.subject) {
                    LinkSubject.Username -> R.string.link_not_found_username
                    LinkSubject.PhoneNumber -> R.string.link_not_found_phone_number
                    LinkSubject.UserToken -> R.string.link_not_found_user_token
                    LinkSubject.Message -> R.string.link_not_found_message
                    LinkSubject.Chat -> R.string.link_not_found_chat
                    LinkSubject.MiniApp -> R.string.link_not_found_mini_app
                },
            )
        }

        is LinkNotice.Failed -> {
            errorMessage(resources, notice.error, showDetails)
        }
    }

/**
 * Telegram links and shares in the shell (`docs/adr/0013-deep-links.md`, `REQUIREMENTS.md` FR-N2), through [links] and
 * [shares]: [linkToOpen], the link another app opened Pingogram with, goes to [links] once the account is logged in
 * ([OpenLinkEffect]) and is reported to [onLinkOpened]; what comes of every link ([LinkEffects], search through
 * [onOpenSearch]) opens a screen or shows a snackbar. [shareToOpen], what another app shared, opens the share sheet or
 * a Direct Share target's chat once logged in ([OpenShareEffect], [openShare]), and is reported to [onShareOpened];
 * a `t.me/share` link opens the share sheet too. Snackbars, those of shares sent to several chats included
 * ([ShareNotices]), show at the bottom of the window above the floating navigation bar's place and the keyboard.
 */
@Suppress("LongParameterList") // What the shell opens (links, shares), when, and what it reports.
@Composable
internal fun BoxScope.LinkHandling(
    links: LinkDispatcher?,
    uiState: MainActivityUiState,
    navController: NavHostController,
    onOpenSearch: () -> Unit,
    linkToOpen: String? = null,
    onLinkOpened: () -> Unit = {},
    shares: ShareInbox? = null,
    shareToOpen: IncomingShare? = null,
    onShareOpened: () -> Unit = {},
) {
    val snackbars = remember { SnackbarHostState() }
    val share =
        remember(shares, navController) {
            { content: SharedContent ->
                shares?.let { navController.openShare(content, chatId = null, inbox = it, fromOutside = false) }
                Unit
            }
        }
    if (links != null) {
        val openFromOutside = { link: String -> links.open(link, fromOutside = true) }
        OpenLinkEffect(navController, uiState, linkToOpen, onOpen = openFromOutside, onHandled = onLinkOpened)
        LinkEffects(links, navController, snackbars, onOpenSearch, onShare = share)
        // The proxy switched to by itself, as only the app (with its links) has a view model store to ask.
        ProxySwitchNotices(snackbars)
    }
    if (shares != null) {
        val openFromOutside = { incoming: IncomingShare ->
            navController.openShare(incoming.content, incoming.chatId, shares, fromOutside = true)
        }
        OpenShareEffect(navController, uiState, shareToOpen, onOpen = openFromOutside, onHandled = onShareOpened)
        ShareNotices(snackbars)
    }
    // The insets pad the snackbar, not the host: with none showing, the host takes no room (no column of the insets'
    // height down the middle of every page).
    SnackbarHost(
        hostState = snackbars,
        modifier = Modifier.align(Alignment.BottomCenter).testTag(APP_SNACKBAR_HOST_TEST_TAG),
    ) { data ->
        Snackbar(data, Modifier.windowInsetsPadding(WindowInsets.safeDrawing.union(floatingToolbarInsets())))
    }
}

/** The app's snackbar host, which tests find by it. */
internal const val APP_SNACKBAR_HOST_TEST_TAG = "app_snackbar_host"
