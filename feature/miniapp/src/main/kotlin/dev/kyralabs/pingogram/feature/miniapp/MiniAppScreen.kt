package dev.kyralabs.pingogram.feature.miniapp

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import dev.kyralabs.pingogram.core.ui.component.DelayedLoadingIndicator
import dev.kyralabs.pingogram.core.ui.component.EmptyState
import dev.kyralabs.pingogram.core.ui.component.StateCrossfade
import dev.kyralabs.pingogram.core.ui.illustration.Illustrations
import dev.kyralabs.pingogram.feature.miniapp.bridge.PageButton
import kotlinx.coroutines.launch
import dev.kyralabs.pingogram.core.ui.R as UiR

/**
 * A bot's Mini App on its own screen (`docs/adr/0044-mini-apps.md` point 4, `docs/DESIGN_SYSTEM.md` §6 "Mini App"): a
 * top bar with the bot's [title], close and a menu (Reload, the bot's settings where the page has them), the [page],
 * and the page's main and secondary buttons in a bottom bar. Full screen hides the top bar. The header, background and
 * bottom bar take the page's colors, with text that stands out on them. Before the first open of the bot's Mini App,
 * the user is asked ([MiniAppConsentDialog]); the page's popup, what it asks to do for the user
 * ([MiniAppQuestionDialog]) and the question whether to close, where the page asked for it, show as dialogs too.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MiniAppScreen(
    state: MiniAppUiState,
    title: String,
    onEvent: (MiniAppScreenEvent) -> Unit,
    onReload: () -> Unit,
    page: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
) {
    val colors = MaterialTheme.colorScheme
    val chrome = state.chrome
    val header = colors.pageColor(chrome.headerColor, colors.surfaceContainer)
    val onHeader = colors.readableOn(header)
    Scaffold(
        modifier = modifier,
        containerColor = colors.pageColor(chrome.backgroundColor, colors.surface),
        topBar = {
            if (!chrome.isFullscreen) {
                TopAppBar(
                    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        val close = { onEvent(MiniAppScreenEvent.Close) }
                        IconButton(onClick = close, shapes = IconButtonDefaults.shapes()) {
                            Icon(painterResource(UiR.drawable.ic_close), stringResource(R.string.miniapp_close))
                        }
                    },
                    actions = {
                        MiniAppMenu(
                            showsSettings = chrome.showsSettingsButton,
                            showsLocation = state.showsLocationItem,
                            onReload = onReload,
                            onSettings = { onEvent(MiniAppScreenEvent.Press(PageButton.Settings)) },
                            onLocation = { onEvent(MiniAppScreenEvent.LocationSettings) },
                        )
                    },
                    colors =
                        TopAppBarDefaults.topAppBarColors(
                            containerColor = header,
                            titleContentColor = onHeader,
                            navigationIconContentColor = onHeader,
                            actionIconContentColor = onHeader,
                        ),
                )
            }
        },
        bottomBar = { MiniAppBottomBar(chrome, onPress = { onEvent(MiniAppScreenEvent.Press(it)) }) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        StateCrossfade(state.page, Modifier.fillMaxSize().padding(padding), contentKey = { it::class }) { shown ->
            MiniAppPageContent(shown, page, onRetry = { onEvent(MiniAppScreenEvent.Retry) })
        }
    }
    val scope = rememberCoroutineScope()
    val linkUnavailable = stringResource(R.string.miniapp_link_unavailable)
    MiniAppScreenDialogs(state, title, onEvent) { scope.launch { snackbarHostState.showSnackbar(linkUnavailable) } }
}

/**
 * The screen's dialogs over the page: asking before the first open, the page's popup, what the page asks to do for
 * the user, and whether to close. [onLinkUnavailable] where no app opens a link of theirs.
 */
@Composable
private fun MiniAppScreenDialogs(
    state: MiniAppUiState,
    title: String,
    onEvent: (MiniAppScreenEvent) -> Unit,
    onLinkUnavailable: () -> Unit,
) {
    (state.page as? MiniAppPage.Asking)?.let { asking ->
        MiniAppConsentDialog(
            botName = title,
            consent = asking.consent,
            onOpen = { onEvent(MiniAppScreenEvent.Agree(it)) },
            onCancel = { onEvent(MiniAppScreenEvent.Close) },
            onLinkUnavailable = onLinkUnavailable,
        )
    }
    state.chrome.popup?.let { popup -> MiniAppPopupDialog(popup) { onEvent(MiniAppScreenEvent.PopupClosed(it)) } }
    state.question?.let { question ->
        MiniAppQuestionDialog(question, botName = title) { onEvent(MiniAppScreenEvent.Answer(it)) }
    }
    if (state.chrome.asksToClose) {
        MiniAppCloseDialog(
            title = title,
            onClose = { onEvent(MiniAppScreenEvent.ConfirmClose) },
            onKeep = { onEvent(MiniAppScreenEvent.Back) },
        )
    }
}

/** The page, or why there is none yet. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun MiniAppPageContent(
    shown: MiniAppPage,
    page: @Composable (Modifier) -> Unit,
    onRetry: () -> Unit,
) {
    when (shown) {
        // Nothing loads while the user is asked: the dialog shows over the empty page.
        is MiniAppPage.Asking -> {
            Box(Modifier.fillMaxSize())
        }

        MiniAppPage.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { DelayedLoadingIndicator() }
        }

        is MiniAppPage.Shown -> {
            page(Modifier.fillMaxSize())
        }

        is MiniAppPage.Failed -> {
            EmptyState(
                scene = Illustrations.s06,
                title = stringResource(R.string.miniapp_failed_title),
                body = stringResource(R.string.miniapp_failed_body),
                action = { TextButton(onClick = onRetry) { Text(stringResource(R.string.miniapp_try_again)) } },
            )
        }

        MiniAppPage.Insecure -> {
            EmptyState(
                scene = Illustrations.s06,
                title = stringResource(R.string.miniapp_insecure_title),
                body = stringResource(R.string.miniapp_insecure_body),
            )
        }
    }
}
