package dev.kyralabs.pingogram.feature.chats.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.kyralabs.pingogram.core.domain.model.ConnectionStatus
import dev.kyralabs.pingogram.core.ui.component.StateCrossfade
import dev.kyralabs.pingogram.core.ui.component.TabHeader
import dev.kyralabs.pingogram.core.ui.component.tabHeaderActionSize
import dev.kyralabs.pingogram.core.ui.component.windowMargin
import dev.kyralabs.pingogram.core.ui.theme.sizes
import dev.kyralabs.pingogram.core.ui.theme.spacing
import dev.kyralabs.pingogram.feature.chats.R
import dev.kyralabs.pingogram.feature.chats.navigation.ChatListHeaderActions
import dev.kyralabs.pingogram.feature.chats.ui.focus.LocalChatListFocus
import kotlinx.coroutines.delay
import dev.kyralabs.pingogram.core.ui.R as UiR

/**
 * The Chats tab's header ([ChatListTopBar], its status from [summary] and its search and account buttons from
 * [headerActions]), or the archive's top bar ([ArchiveTopBar]). The folder tabs float over the list's sheet below it
 * ([FolderTabs]).
 */
@Composable
internal fun ChatListScreenTopBar(
    state: ChatListTopBarState,
    scrollBehavior: TopAppBarScrollBehavior,
    onEvent: (ChatListEvent) -> Unit,
    onBack: () -> Unit,
    summary: () -> ChatListSummary = { ChatListSummary() },
    headerActions: ChatListHeaderActions? = null,
) {
    val clearSelection = { onEvent(ChatListEvent.ClearSelection) }
    when (state.kind) {
        ChatListKind.Chats -> {
            ChatListTopBar(
                state = state,
                scrollBehavior = scrollBehavior,
                onClearSelection = clearSelection,
                onOpenArchive = { onEvent(ChatListEvent.OpenArchive) },
                summary = summary,
                actions = headerActions,
            )
        }

        ChatListKind.Archive -> {
            ArchiveTopBar(
                selectedCount = state.selectedCount,
                scrollBehavior = scrollBehavior,
                onBack = onBack,
                onClearSelection = clearSelection,
                onOpenSettings = { onEvent(ChatListEvent.OpenArchiveSettings) },
            )
        }
    }
}

/**
 * The Chats tab's header (`docs/DESIGN_SYSTEM.md` §2.2, §3.3, §6 "Chat list top bar"; owner decision 2026-11-06), on
 * the screen's `surfaceContainer` above the list's sheet: the tabs' large header ([TabHeader], `core:ui`, shared with
 * Contacts and Settings), which [scrollBehavior] collapses as the list scrolls, in the layout phase. The folder tabs
 * float over the top of the list's sheet below it ([FolderTabs], owner decision 2026-11-13), collapsed or not.
 *
 * - **Expanded**: "Chats" in `displaySmallEmphasized`, and under it the status line ([StatusLine]: "12 unread · 3
 *   mentions" from [summary], read here alone, so a count changing recomposes nothing else), or while not connected
 *   the connection pill ([ConnectionPill]) in its place (`REQUIREMENTS.md` FR-L5).
 * - **Collapsed**: "Chats" in `titleLargeEmphasized` on the dense bar's height (`sizes.denseTopAppBar`, §7); the
 *   status line goes, and while not connected one line says the connection's state.
 * - **Actions**: the archive while its row is hidden ([ChatListTopBarState.hiddenArchive]), Mentions & replies
 *   ([HeaderMentionsButton]), search ([HeaderSearchButton]) and the signed-in user's avatar
 *   ([HeaderAccountButton]), from [actions].
 *
 * The bar keeps the window margin ([windowMargin]): on medium and wider windows its title lines up with the rows'
 * content. In selection mode it shows how many chats are selected, with a button that clears the selection, no
 * actions and no status.
 */
@Composable
internal fun ChatListTopBar(
    state: ChatListTopBarState,
    scrollBehavior: TopAppBarScrollBehavior,
    onClearSelection: () -> Unit,
    onOpenArchive: () -> Unit = {},
    summary: () -> ChatListSummary = { ChatListSummary() },
    actions: ChatListHeaderActions? = null,
) {
    val selectedCount = state.selectedCount
    val connection = state.connection
    val focus = LocalChatListFocus.current
    // Room for the Focus pill below the status line, growing and shrinking with it on the scheme's spring: its touch
    // target's height, or more where its label takes two lines (large font scales).
    val pillShows by remember(focus) { derivedStateOf { focus?.pill?.invoke() != null } }
    val pillTarget = LocalMinimumInteractiveComponentSize.current
    val pillHeight = focus?.pillHeight?.takeIf { it != Dp.Unspecified } ?: pillTarget
    val pillRoom by animateDpAsState(
        targetValue = if (pillShows && selectedCount == null) maxOf(pillTarget, pillHeight) else 0.dp,
        animationSpec = MaterialTheme.motionScheme.defaultSpatialSpec(),
        label = "focusPillRoom",
    )
    // Whether any of the expanded row shows: once the bar is collapsed, the pill there is hidden and its indicator
    // stops (`docs/PERFORMANCE.md` §4). Composes again only when that flips, not on every scrolled pixel.
    val expandedRowShows by remember(scrollBehavior) { derivedStateOf { scrollBehavior.state.collapsedFraction < 1f } }
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        // Behind the bar: what the user touches there stays the bar's.
        ConnectedAnnouncement(connection, Modifier.matchParentSize())
        // As wide as the rows below, so the title lines up with them on wide windows.
        Column(Modifier.widthIn(max = MaterialTheme.sizes.contentMaxWidth)) {
            TabHeader(
                scrollBehavior = scrollBehavior,
                title = { style ->
                    SelectionTitle(
                        title = stringResource(R.string.chat_list_title),
                        selectedCount = selectedCount,
                        style = style,
                    )
                },
                subtitle = { expanded ->
                    if (selectedCount == null) {
                        HeaderSubtitle(
                            connection = connection,
                            summary = summary,
                            expanded = expanded,
                            expandedRowShows = expandedRowShows,
                            focus = focus,
                            onCatchUp = { actions?.openCatchUp?.invoke() },
                        )
                    }
                },
                // The Catch-up chip's line (owner decision 2026-11-15), whether it shows or not, so nothing moves.
                subtitleMinHeight = ButtonDefaults.ExtraSmallContainerHeight,
                navigationIcon = { if (selectedCount != null) ClearSelectionButton(onClearSelection) },
                actions = {
                    if (selectedCount == null) {
                        state.hiddenArchive?.let { HiddenArchiveButton(it, onOpenArchive) }
                        HeaderMentionsButton(summary, onClick = { actions?.openMentions?.invoke() })
                        if (LocalChatSwipes.current.draftsButton) {
                            HeaderDraftsButton(summary, onClick = { actions?.openDrafts?.invoke() })
                        }
                        HeaderUnansweredButton(summary, onClick = { actions?.openUnanswered?.invoke() })
                        HeaderSearchButton(actions)
                        HeaderAccountButton(summary, actions)
                    }
                },
                subtitleExtraHeight = pillRoom,
            )
        }
    }
}

/**
 * The archive's top bar (`REQUIREMENTS.md` FR-L9): a small [TopAppBar] with back and "Archived chats", on the screen's
 * `surfaceContainer` above the list's sheet, and one action, "Archive settings" ([onOpenSettings]), a filled tonal
 * icon button with a tooltip (Material avoids overflow menus in app bars). In selection mode it shows how many chats
 * are selected, with a button that clears the selection in place of back, and no action.
 */
@Composable
internal fun ArchiveTopBar(
    selectedCount: Int?,
    scrollBehavior: TopAppBarScrollBehavior,
    onBack: () -> Unit,
    onClearSelection: () -> Unit,
    onOpenSettings: () -> Unit = {},
) {
    TopAppBar(
        title = {
            SelectionTitle(
                title = stringResource(R.string.chat_list_archived_chats),
                selectedCount = selectedCount,
                style = MaterialTheme.typography.titleLargeEmphasized,
            )
        },
        navigationIcon = {
            if (selectedCount != null) {
                ClearSelectionButton(onClearSelection)
            } else {
                IconButton(onClick = onBack, shapes = IconButtonDefaults.shapes()) {
                    Icon(
                        painter = painterResource(UiR.drawable.ic_arrow_back),
                        contentDescription = stringResource(R.string.chat_list_archive_back),
                    )
                }
            }
        },
        actions = {
            if (selectedCount == null) {
                TopBarAction(stringResource(R.string.archive_settings_title), onOpenSettings) {
                    Icon(painterResource(UiR.drawable.ic_settings), contentDescription = null)
                }
            }
        },
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent,
            ),
        expandedHeight = MaterialTheme.sizes.denseTopAppBar,
        // The settings action's 48 dp circle ends on the window margin, past the bar's own spacing.extraSmall, as
        // back's arrow (a plain icon button) starts on it (docs/DESIGN_SYSTEM.md §7).
        contentPadding =
            PaddingValues(end = MaterialTheme.spacing.windowMarginCompact - MaterialTheme.spacing.extraSmall),
        scrollBehavior = scrollBehavior,
    )
}

/**
 * [title], or "3 selected" while chats are selected, cross-fading on the motion scheme's effects springs when selection
 * mode starts or ends. Screen readers hear the count change.
 */
@Composable
private fun SelectionTitle(
    title: String,
    selectedCount: Int?,
    style: TextStyle,
) {
    val resources = LocalResources.current
    // Its width changes on the scheme's spring too, unclipped.
    StateCrossfade(targetState = selectedCount, label = "title", contentKey = { it != null }) { count ->
        Text(
            text =
                if (count !=
                    null
                ) {
                    resources.getQuantityString(R.plurals.chat_list_selected, count, count)
                } else {
                    title
                },
            modifier =
                Modifier.semantics {
                    heading()
                    if (count != null) liveRegion = LiveRegionMode.Polite
                },
            maxLines = 1,
            style = style,
        )
    }
}

/**
 * The archive while its row is hidden: a [TopBarAction] with the archive symbol, its unread chats in a `secondary`
 * badge, muted beside the chats' `primary` ones as the row's is. Screen readers hear "Archived chats, 2 unread chats".
 */
@Composable
private fun HiddenArchiveButton(
    archive: ArchiveEntry,
    onClick: () -> Unit,
) {
    val title = stringResource(R.string.chat_list_archived_chats)
    val resources = LocalResources.current
    val count = archive.unreadCount
    TopBarAction(
        label = title,
        onClick = onClick,
        description = {
            if (count > 0) {
                val unread = resources.getQuantityString(R.plurals.chat_list_a11y_unread_chats, count, count)
                resources.getString(R.string.chat_list_a11y_tab, title, unread)
            } else {
                title
            }
        },
        badge = {
            if (count > 0) {
                // The row's muted surfaceVariant would vanish on the button's secondaryContainer: its own secondary
                // role stays muted beside the unread badges in primary.
                Badge(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ) { Text(unreadCountText(count)) }
            }
        },
    ) { Icon(painterResource(UiR.drawable.ic_archive), contentDescription = null) }
}

/**
 * An action of a top bar: a `FilledTonalIconButton` showing [icon], named [label] in its plain tooltip (on a long
 * press or hover) and for screen readers, or by [description] for them, built only when they read it. A [badge] sits
 * over the button's top end, inside its 48 dp but not inside the button, which clips its content to its shape; its
 * text grows with the font up to [BADGE_MAX_FONT_SCALE] only, so at large fonts it neither hides the icon nor leaves
 * the window. Screen readers hear what it counts in the [description].
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TopBarAction(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: (() -> String)? = null,
    badge: (@Composable () -> Unit)? = null,
    icon: @Composable () -> Unit,
) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        // 48 dp tonal circles (docs/DESIGN_SYSTEM.md §13.2).
        val size = tabHeaderActionSize()
        Box(modifier) {
            FilledTonalIconButton(
                onClick = onClick,
                modifier =
                    Modifier
                        .size(size)
                        .semantics { contentDescription = description?.invoke() ?: label },
                shapes = IconButtonDefaults.shapes(),
                content = icon,
            )
            if (badge != null) {
                Box(Modifier.align(Alignment.TopEnd).clearAndSetSemantics {}) {
                    val density = LocalDensity.current
                    val capped = Density(density.density, density.fontScale.coerceAtMost(BADGE_MAX_FONT_SCALE))
                    CompositionLocalProvider(LocalDensity provides capped, content = badge)
                }
            }
        }
    }
}

/** The largest font scale a [TopBarAction]'s badge follows, where it still leaves the button's icon to be seen. */
private const val BADGE_MAX_FONT_SCALE = 1.3f

/** Leaves selection mode, in the top bar's navigation slot. */
@Composable
private fun ClearSelectionButton(onClick: () -> Unit) {
    IconButton(onClick = onClick, shapes = IconButtonDefaults.shapes()) {
        Icon(
            painter = painterResource(UiR.drawable.ic_close),
            contentDescription = stringResource(R.string.chat_list_clear_selection),
        )
    }
}

/**
 * "Connecting…" and the like while not connected (`REQUIREMENTS.md` FR-L5): a pill in `surfaceContainerHighest` with
 * an expressive loading indicator, in the status line's place under the header's title. It grows in and out on the
 * motion scheme's springs, keeping its
 * last text while it leaves, and screen readers announce each change. Connected, it takes no space. Not [animated]
 * (hidden), the indicator's place stays empty, so the pill keeps its size and draws no frames.
 */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ConnectionPill(
    connection: ConnectionStatus,
    modifier: Modifier = Modifier,
    animated: Boolean = true,
) {
    val motionScheme = MaterialTheme.motionScheme
    AnimatedContent(
        targetState = connection.takeIf { it != ConnectionStatus.Ready },
        modifier = modifier,
        transitionSpec = {
            fadeIn(motionScheme.defaultEffectsSpec()) togetherWith fadeOut(motionScheme.fastEffectsSpec()) using
                SizeTransform(clip = false) { _, _ -> motionScheme.defaultSpatialSpec() }
        },
        label = "connectionPill",
    ) { status ->
        if (status != null) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                Row(
                    modifier =
                        Modifier.padding(
                            horizontal = MaterialTheme.spacing.medium,
                            vertical = MaterialTheme.spacing.extraSmall,
                        ),
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spacing.small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val indicator = Modifier.size(MaterialTheme.sizes.inlineProgressIndicator)
                    if (animated) LoadingIndicator(indicator) else Spacer(indicator)
                    Text(
                        text = stringResource(status.labelRes()),
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                        maxLines = 1,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

/**
 * "Connected" for screen readers once the connection is back after the pill showed a state (`docs/DESIGN_SYSTEM.md`
 * §9): a polite live region behind the bar ([modifier] sizes it: a node without bounds would not reach them), empty but
 * for the [CONNECTED_ANNOUNCEMENT_MILLIS] it holds the word, which change Android announces. Nothing is drawn, and
 * nothing is announced while the connection was ready all along, as at a start that finds it connected.
 */
@Composable
private fun ConnectedAnnouncement(
    connection: ConnectionStatus,
    modifier: Modifier = Modifier,
) {
    val ready = connection == ConnectionStatus.Ready
    // Read only by the effect, so it composes nothing again.
    var wasDisconnected by remember { mutableStateOf(false) }
    var announcing by remember { mutableStateOf(false) }
    LaunchedEffect(ready) {
        if (!ready) {
            wasDisconnected = true
            announcing = false
        } else if (wasDisconnected) {
            wasDisconnected = false
            announcing = true
            delay(CONNECTED_ANNOUNCEMENT_MILLIS)
            announcing = false
        }
    }
    val connected = stringResource(R.string.chat_list_connected)
    Box(
        modifier.semantics {
            liveRegion = LiveRegionMode.Polite
            if (announcing) contentDescription = connected
        },
    )
}

/** How long [ConnectedAnnouncement] holds "Connected": long enough to be read, short enough not to be found later. */
internal const val CONNECTED_ANNOUNCEMENT_MILLIS = 3_000L

internal fun ConnectionStatus.labelRes(): Int =
    when (this) {
        ConnectionStatus.WaitingForNetwork -> R.string.chat_list_waiting_for_network
        ConnectionStatus.ConnectingToProxy -> R.string.chat_list_connecting_to_proxy
        ConnectionStatus.Connecting -> R.string.chat_list_connecting
        ConnectionStatus.Updating, ConnectionStatus.Ready -> R.string.chat_list_updating
    }
