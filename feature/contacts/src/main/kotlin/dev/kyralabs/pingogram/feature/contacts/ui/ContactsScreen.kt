package dev.kyralabs.pingogram.feature.contacts.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.takeOrElse
import dev.kyralabs.pingogram.core.navigation.ContactsRoute
import dev.kyralabs.pingogram.core.ui.component.BottomFade
import dev.kyralabs.pingogram.core.ui.component.ContentSheet
import dev.kyralabs.pingogram.core.ui.component.DelayedLoadingIndicator
import dev.kyralabs.pingogram.core.ui.component.EmptyState
import dev.kyralabs.pingogram.core.ui.component.LocalRecentCallsLauncher
import dev.kyralabs.pingogram.core.ui.component.ScrollToTopOnReselect
import dev.kyralabs.pingogram.core.ui.component.TabHeader
import dev.kyralabs.pingogram.core.ui.component.TabHeaderTitle
import dev.kyralabs.pingogram.core.ui.component.animateItem
import dev.kyralabs.pingogram.core.ui.component.listRowInset
import dev.kyralabs.pingogram.core.ui.component.plusSides
import dev.kyralabs.pingogram.core.ui.component.rememberItemMotion
import dev.kyralabs.pingogram.core.ui.component.screenContentWindowInsets
import dev.kyralabs.pingogram.core.ui.component.sidesOnly
import dev.kyralabs.pingogram.core.ui.component.tabHeaderActionSize
import dev.kyralabs.pingogram.core.ui.component.windowMargin
import dev.kyralabs.pingogram.core.ui.component.withTop
import dev.kyralabs.pingogram.core.ui.contactsync.ContactSyncControls
import dev.kyralabs.pingogram.core.ui.contactsync.ContactSyncEvent
import dev.kyralabs.pingogram.core.ui.preview.PingogramPreview
import dev.kyralabs.pingogram.core.ui.preview.PingogramPreviews
import dev.kyralabs.pingogram.core.ui.text.errorText
import dev.kyralabs.pingogram.core.ui.theme.sizes
import dev.kyralabs.pingogram.core.ui.theme.spacing
import dev.kyralabs.pingogram.feature.contacts.R
import dev.kyralabs.pingogram.feature.contacts.ui.preview.ContactsPreviewData
import dev.kyralabs.pingogram.feature.contacts.ui.preview.ContactsPreviewStates
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import dev.kyralabs.pingogram.core.ui.R as UiR

/**
 * The Contacts tab (`REQUIREMENTS.md` FR-P1, `docs/DESIGN_SYSTEM.md` §2.2, §6), laid out like the Chats tab: a small
 * [TopAppBar] with "Contacts" in `titleLargeEmphasized` on `surfaceContainer`, and below it a rounded `surface` sheet
 * ([ContentSheet]) with
 * - the search bar's input field on its container ([ContactsSearchField]), which filters the list as the user types;
 * - one `LazyColumn`: "Add contact" ([onAddContact]) and "Invite friends" ([ContactsEvent.Invite]), then the contacts
 *   in alphabetical sections under sticky letter headers ([ContactRow]: a tap opens the chat, a long press offers Edit,
 *   [onEditContact], and Delete); while searching, the contacts that match instead, without sections;
 * - contacts sync ([ContactSyncItem]) below the actions: its offer or its paused state as a card, or its status row
 *   with "Sync now" ([onSyncEvent], [syncControls]); the contacts it found on the phone marked as such, and the phone's
 *   contacts not on Telegram last, under "Invite to Telegram" ([InviteRow]);
 * - the fast-scroll index of the letters along the end edge for a long list ([FastScrollIndex]).
 *
 * While the contacts load, the sheet shows the delayed loading indicator; without contacts, an empty state with
 * "Add contact"; after a failure, its error with "Try again". Deleting asks first ([DeleteContactDialog]). Like every
 * top-level screen it draws behind the floating navigation bar and keeps its content clear of it
 * ([screenContentWindowInsets]); tapping the tab again scrolls the list back to the top. On wide windows the list stays
 * one column, at most `contentMaxWidth` wide and centered.
 */
@Composable
internal fun ContactsScreen(
    state: ContactsUiState,
    onEvent: (ContactsEvent) -> Unit,
    onAddContact: () -> Unit,
    onEditContact: (userId: Long) -> Unit,
    modifier: Modifier = Modifier,
    syncControls: ContactSyncControls = ContactSyncControls(),
    onSyncEvent: (ContactSyncEvent) -> Unit = {},
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    listState: LazyListState = rememberLazyListState(),
    onOpenMyQrCode: () -> Unit = {},
    onScanQrCode: () -> Unit = {},
    onOpenBirthdays: () -> Unit = {},
) {
    ScrollToTopOnReselect(ContactsRoute, listState)
    val callbacks =
        remember(onEvent, onAddContact, onEditContact, onSyncEvent, onOpenBirthdays) {
            ContactsCallbacks(onEvent, onAddContact, onEditContact, onSyncEvent, onOpenBirthdays)
        }
    val searchFocus = callbacks.searchFocus
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        // The sheet paints the top bar's container around itself (ContentSheet), so nothing lies under it; the content
        // keeps the color it had on that container.
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        topBar = {
            ContactsTopBar(state.content, scrollBehavior, searchFocus, onOpenMyQrCode, onScanQrCode) {
                onEvent(ContactsEvent.Invite)
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        contentWindowInsets = screenContentWindowInsets(),
    ) { innerPadding ->
        ContentSheet(innerPadding, Modifier.consumeWindowInsets(innerPadding)) { contentPadding ->
            ContactsBody(state, syncControls, callbacks, listState, contentPadding)
            // The list's end fades into the sheet behind the floating navigation bar, as the Chats tab's does.
            BottomFade(Modifier.align(Alignment.BottomCenter))
        }
    }
    state.deleteDialog?.let { dialog ->
        DeleteContactDialog(
            name = dialog.name,
            onConfirm = { onEvent(ContactsEvent.ConfirmDelete) },
            onDismiss = { onEvent(ContactsEvent.DismissDialog) },
        )
    }
}

/**
 * The tabs' large header (`docs/DESIGN_SYSTEM.md` §13.8): "Contacts" over "248 on Telegram · 12 online"
 * ([ContactsStatusLine]) while there are contacts, then search (where the search field shows, [searchFocus]) and
 * Recent calls as 48 dp tonal circles, and below it Invite, My QR and Scan ([ContactActionGroup]) in place of the QR
 * buttons. Owner decision to confirm (2026-11-07): Recent calls stays in the header rather than joining the group.
 */
@Suppress("LongParameterList") // The header's parts and its actions.
@Composable
private fun ContactsTopBar(
    content: ContactsContent,
    scrollBehavior: TopAppBarScrollBehavior,
    searchFocus: FocusRequester,
    onOpenMyQrCode: () -> Unit,
    onScanQrCode: () -> Unit,
    onInvite: () -> Unit,
) {
    val contacts = content as? ContactsContent.Contacts
    val searchable = content is ContactsContent.Contacts || content is ContactsContent.Results
    val onOpenRecentCalls = LocalRecentCallsLauncher.current
    Column {
        TabHeader(
            scrollBehavior = scrollBehavior,
            title = { style -> TabHeaderTitle(stringResource(R.string.contacts_title), style) },
            subtitle =
                contacts?.let {
                    { expanded -> if (expanded) ContactsStatusLine(it.count, it.online.size) }
                },
            actions = {
                if (searchable) {
                    TopBarAction(UiR.drawable.ic_search, stringResource(R.string.contacts_search)) {
                        searchFocus.requestFocus()
                    }
                }
                onOpenRecentCalls?.let {
                    TopBarAction(
                        UiR.drawable.ic_call_log,
                        stringResource(R.string.contacts_recent_calls),
                        Modifier.testTag(RECENT_CALLS_BUTTON_TEST_TAG),
                        it,
                    )
                }
            },
        )
        ContactActionGroup(scrollBehavior.state, onInvite, onOpenMyQrCode, onScanQrCode)
    }
}

/**
 * An action of the top bar: a `FilledTonalIconButton` with [icon], named [label], with a plain tooltip, a 48 dp tonal
 * circle.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TopBarAction(
    @DrawableRes icon: Int,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        val size = tabHeaderActionSize()
        FilledTonalIconButton(
            onClick = onClick,
            modifier = modifier.size(size),
            shapes = IconButtonDefaults.shapes(),
        ) {
            Icon(painterResource(icon), contentDescription = label)
        }
    }
}

/**
 * What the sheet shows for [state]: the loading indicator, the empty state, the error, or the search field above the
 * list. Its own composable, so the frames in which the `Scaffold` measures its content anew stop here.
 */
@Composable
private fun ContactsBody(
    state: ContactsUiState,
    syncControls: ContactSyncControls,
    callbacks: ContactsCallbacks,
    listState: LazyListState,
    contentPadding: PaddingValues,
) {
    val onEvent = callbacks.onEvent
    val padded = Modifier.padding(contentPadding)
    when (val content = state.content) {
        ContactsContent.Loading -> {
            ContactsLoading(padded)
        }

        ContactsContent.Empty -> {
            NoContacts(callbacks.onAddContact, padded)
        }

        is ContactsContent.Error -> {
            ContactsError(content, onRetry = { onEvent(ContactsEvent.Retry) }, padded)
        }

        is ContactsContent.Contacts, is ContactsContent.Results -> {
            Column(Modifier.fillMaxSize()) {
                ContactsSearchField(
                    query = state.query,
                    onQueryChange = { onEvent(ContactsEvent.QueryChanged(it)) },
                    modifier =
                        Modifier
                            .align(Alignment.CenterHorizontally)
                            .padding(contentPadding.sidesOnly())
                            .padding(top = MaterialTheme.spacing.small)
                            .padding(horizontal = windowMargin())
                            .widthIn(max = MaterialTheme.sizes.contentMaxWidth)
                            .focusRequester(callbacks.searchFocus),
                )
                Box(Modifier.weight(1f)) {
                    ContactsList(state, syncControls, callbacks, listState, contentPadding)
                }
            }
        }
    }
}

/**
 * The actions, then [content]'s contacts in one `LazyColumn`, every entry keyed and typed, at most `contentMaxWidth`
 * wide, animating on the motion scheme's springs as contacts come and go; the letters' headers stick to the top while
 * their section scrolls. Rows run no effects (`docs/PERFORMANCE.md` §4). With [ContactsContent.Contacts.showsIndex],
 * the [FastScrollIndex] lies along the list's end edge, and the rows end before it.
 */
@Composable
private fun ContactsList(
    state: ContactsUiState,
    syncControls: ContactSyncControls,
    callbacks: ContactsCallbacks,
    listState: LazyListState,
    contentPadding: PaddingValues,
) {
    val content = state.content
    val onEvent = callbacks.onEvent
    val onEditContact = callbacks.onEditContact
    val showsSync = state.sync != ContactSyncUi.Hidden
    val inset = listRowInset()
    val maxWidth = MaterialTheme.sizes.contentMaxWidth - inset * 2
    val motionScheme = MaterialTheme.motionScheme
    val itemMotion = rememberItemMotion(motionScheme)
    val listPadding = remember(contentPadding, inset) { contentPadding.withTop(0.dp).plusSides(inset) }
    val showsIndex = content is ContactsContent.Contacts && content.showsIndex
    // The rows end before the index, so their trailing icons and buttons never sit under its letters.
    val indexWidth = LocalMinimumInteractiveComponentSize.current.takeOrElse { 0.dp }
    LazyColumn(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(end = if (showsIndex) indexWidth else 0.dp)
                .testTag(CONTACTS_LIST_TEST_TAG),
        state = listState,
        contentPadding = listPadding,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (content) {
            is ContactsContent.Contacts -> {
                leadingItems(state, syncControls, callbacks, maxWidth, motionScheme)
                content.sections.forEach { section ->
                    stickyHeader(key = "$HEADER:${section.letter}", contentType = HEADER) {
                        // Moves with its rows as they come and go (docs/DESIGN_SYSTEM.md §5 Lists).
                        LetterHeader(
                            section.letter,
                            Modifier.animateItem(this, itemMotion).widthIn(max = maxWidth).fillMaxWidth(),
                        )
                    }
                    contactItems(section.contacts, onEvent, onEditContact, maxWidth, motionScheme)
                }
                inviteItems(content.invites, onEvent, maxWidth, motionScheme)
            }

            is ContactsContent.Results -> {
                if (content.contacts.isEmpty()) {
                    item(key = NO_RESULTS, contentType = NO_RESULTS) {
                        NoResults(Modifier.row(this, maxWidth, motionScheme))
                    }
                } else {
                    contactItems(content.contacts, onEvent, onEditContact, maxWidth, motionScheme)
                }
            }

            ContactsContent.Loading, ContactsContent.Empty, is ContactsContent.Error -> {
                // ContactsBody shows these instead of the list.
            }
        }
    }
    if (showsIndex) {
        val letters = remember(content.sections) { content.sections.map { it.letter }.toImmutableList() }
        val leading = leadingRows(showsSync, content.online.isNotEmpty())
        val headers = remember(content.sections, leading) { headerIndices(content.sections, leading) }
        Box(Modifier.fillMaxSize().padding(listPadding), contentAlignment = Alignment.CenterEnd) {
            FastScrollIndex(letters = letters, headerIndices = headers, listState = listState)
        }
    }
}

/** What the tab's parts call, remembered once, so the list's composables skip when only their state stays. */
@Stable
internal class ContactsCallbacks(
    val onEvent: (ContactsEvent) -> Unit,
    val onAddContact: () -> Unit,
    val onEditContact: (userId: Long) -> Unit,
    val onSyncEvent: (ContactSyncEvent) -> Unit,
    val onOpenBirthdays: () -> Unit = {},
) {
    /** The search field, which the header's search button focuses. */
    val searchFocus = FocusRequester()
}

/** The test tag of the contacts list, for UI and recomposition tests. */
internal const val CONTACTS_LIST_TEST_TAG = "contacts:list"

/** The top bar's Recent calls button, which the benchmark's journeys open Recent calls with. */
internal const val RECENT_CALLS_BUTTON_TEST_TAG = "contacts_recent_calls"

@PingogramPreviews
@Composable
private fun ContactsScreenPreview(
    @PreviewParameter(ContactsPreviewStates::class) state: ContactsUiState,
) {
    PingogramPreview { ContactsScreen(state = state, onEvent = {}, onAddContact = {}, onEditContact = {}) }
}

@Preview(name = "Expanded", widthDp = 840, heightDp = 891)
@Composable
private fun ContactsScreenExpandedPreview() {
    PingogramPreview {
        ContactsScreen(state = ContactsPreviewData.content, onEvent = {}, onAddContact = {}, onEditContact = {})
    }
}
