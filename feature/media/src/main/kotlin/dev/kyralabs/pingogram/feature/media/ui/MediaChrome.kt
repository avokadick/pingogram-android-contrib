package dev.kyralabs.pingogram.feature.media.ui

import android.content.res.Resources
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.max
import dev.kyralabs.pingogram.core.domain.model.FormattedText
import dev.kyralabs.pingogram.core.ui.component.StateCrossfade
import dev.kyralabs.pingogram.core.ui.link.rememberAppLinkListener
import dev.kyralabs.pingogram.core.ui.text.rememberFormattedTextStyles
import dev.kyralabs.pingogram.core.ui.text.resolve
import dev.kyralabs.pingogram.core.ui.text.toAnnotatedString
import dev.kyralabs.pingogram.core.ui.text.userContent
import dev.kyralabs.pingogram.core.ui.theme.pingogramColors
import dev.kyralabs.pingogram.core.ui.theme.sizes
import dev.kyralabs.pingogram.core.ui.theme.spacing
import dev.kyralabs.pingogram.feature.media.R
import dev.kyralabs.pingogram.core.ui.R as UiR

/**
 * The viewer's transparent small [TopAppBar] (`docs/DESIGN_SYSTEM.md` §6) over a gradient of `mediaOverlay` (the
 * theme's `scrim`, translucent) that fades into the media: back, the sender and the date as a two-line title, and
 * "3 of 120" ([position], [PositionChip]) at the end: the position among the chat's media, never dots (owner decision
 * 2026-11-15, board 25: the viewer pages through all of a chat's media, not one album). Before the media is there,
 * [item] is null and only back shows.
 */
@Composable
internal fun ViewerTopBar(
    item: MediaItem?,
    position: MediaPosition?,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val overlay = MaterialTheme.pingogramColors.mediaOverlay
    TopAppBar(
        title = { if (item != null) ViewerTitle(item) },
        modifier = modifier.background(Brush.verticalGradient(listOf(overlay, Color.Transparent))),
        navigationIcon = {
            IconButton(onClick = onBack, shapes = IconButtonDefaults.shapes()) {
                Icon(
                    painter = painterResource(UiR.drawable.ic_close),
                    contentDescription = stringResource(R.string.media_back),
                )
            }
        },
        actions = {
            if (position != null) PositionChip(positionText(position))
        },
        expandedHeight = titleHeight(),
        colors =
            TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                scrolledContainerColor = Color.Transparent,
            ),
    )
}

/** The sender and the date, one heading for screen readers. */
@Composable
private fun ViewerTitle(item: MediaItem) {
    Column(Modifier.semantics(mergeDescendants = true) { heading() }) {
        Text(
            text = item.sender.resolve(),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium.userContent,
        )
        Text(
            text = item.date,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.bodySmall.userContent,
        )
    }
}

/** The default height, or the height of the two lines of the title with some room when they need more. */
@Composable
private fun titleHeight(): Dp {
    val typography = MaterialTheme.typography
    val lines =
        with(LocalDensity.current) { typography.titleMedium.lineHeight.toDp() + typography.bodySmall.lineHeight.toDp() }
    return max(TopAppBarDefaults.TopAppBarExpandedHeight, lines + MaterialTheme.spacing.large)
}

/** "3 of 120", in the digits of the current language. */
@Composable
internal fun positionText(position: MediaPosition): String =
    stringResource(R.string.media_position, position.number, position.total)

/** "3 of 120", in the digits of the current language, outside composition. */
internal fun positionText(
    resources: Resources,
    position: MediaPosition,
): String = resources.getString(R.string.media_position, position.number, position.total)

/**
 * The bottom of the viewer's chrome, over a gradient of `mediaOverlay` rising from the bottom: the current item's
 * caption ([ExpandableCaption]) and a video's controls ([VideoControls]) once it is in the player, at most
 * `contentMaxWidth` wide and centered on wide windows, and [actions] below them, centered: the slot of the floating
 * toolbar (`ViewerToolbar`). Nothing at all when there is nothing to show.
 */
@Composable
internal fun ViewerBottomBar(
    item: MediaItem,
    playback: VideoPlayback?,
    onEvent: (MediaViewerEvent) -> Unit,
    modifier: Modifier = Modifier,
    actions: (@Composable () -> Unit)? = null,
    canPictureInPicture: Boolean = false,
) {
    val controls = playback?.takeIf { item.media is ViewerMedia.Clip && it.messageId == item.messageId }
    if (item.caption.text.isEmpty() && controls == null && actions == null) return
    val overlay = MaterialTheme.pingogramColors.mediaOverlay
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, overlay)))
                .windowInsetsPadding(
                    WindowInsets.navigationBars.union(
                        WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
                    ),
                ).padding(top = MaterialTheme.spacing.extraLarge, bottom = FloatingToolbarDefaults.ScreenOffset),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // The page's caption and video controls crossfade as the pages change; within a page they follow it.
        StateCrossfade(
            targetState = PageBar(item, controls),
            contentKey = { it.item.messageId },
            contentAlignment = Alignment.TopCenter,
            label = "pageBar",
        ) { bar ->
            PageBarContent(bar, onEvent, canPictureInPicture, spacedBelow = actions != null)
        }
        actions?.invoke()
    }
}

/**
 * The caption with its formatting (links open, spoilers show when tapped), at most [collapsedLines] lines, followed by
 * "Show more" while it is cut (board 25); tapping it or the caption shows all of it, scrolling within about
 * [EXPANDED_MAX_HEIGHT_FRACTION] of the window, and "Show less" (or the caption again) shows less. Screen readers get
 * the caption as a button with its expand or collapse action; the text button is the same action for sight, hidden
 * from them. It grows and shrinks on the motion scheme's default spatial spring. Per item ([key]): another item starts
 * collapsed. The stories viewer shows its captions with it too.
 */
@Composable
internal fun ExpandableCaption(
    caption: FormattedText,
    key: Long,
    modifier: Modifier = Modifier,
    collapsedLines: Int = COLLAPSED_LINES,
) {
    var expanded by rememberSaveable(key) { mutableStateOf(false) }
    var spoilersRevealed by rememberSaveable(key) { mutableStateOf(false) }
    var cut by remember(key) { mutableStateOf(false) }
    val links = rememberAppLinkListener()
    val styles = rememberFormattedTextStyles()
    val text =
        remember(links, caption, styles, spoilersRevealed) {
            caption.toAnnotatedString(
                styles,
                spoilersRevealed,
                onSpoilerClick = { spoilersRevealed = true },
                onLinkClick = links,
            )
        }
    val windowHeight =
        with(LocalDensity.current) {
            LocalWindowInfo.current.containerSize.height
                .toDp()
        }
    val label = stringResource(if (expanded) R.string.media_caption_collapse else R.string.media_caption_expand)
    Column(modifier.animateContentSize(MaterialTheme.motionScheme.defaultSpatialSpec())) {
        Text(
            text = text,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .heightIn(max = windowHeight * EXPANDED_MAX_HEIGHT_FRACTION)
                    .verticalScroll(rememberScrollState(), enabled = expanded)
                    .clickable(onClickLabel = label, role = Role.Button) { expanded = !expanded }
                    // Screen readers get its state as the expand or collapse action.
                    .semantics {
                        if (expanded) {
                            collapse {
                                expanded = false
                                true
                            }
                        } else if (cut) {
                            expand {
                                expanded = true
                                true
                            }
                        }
                    },
            maxLines = if (expanded) Int.MAX_VALUE else collapsedLines,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) cut = it.hasVisualOverflow },
            style = MaterialTheme.typography.bodyMedium.userContent,
        )
        if (cut || expanded) {
            TextButton(
                onClick = { expanded = !expanded },
                modifier = Modifier.clearAndSetSemantics {},
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(stringResource(if (expanded) R.string.media_caption_less else R.string.media_caption_more))
            }
        }
    }
}

/** Lines of a collapsed caption. */
private const val COLLAPSED_LINES = 3

/** The most of the window's height an expanded caption takes before it scrolls. */
private const val EXPANDED_MAX_HEIGHT_FRACTION = 0.4f
