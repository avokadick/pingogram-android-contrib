package dev.kyralabs.pingogram.feature.media.ui

import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.tooling.preview.PreviewParameter
import dev.kyralabs.pingogram.core.domain.model.FileState
import dev.kyralabs.pingogram.core.ui.component.DelayedLoadingIndicator
import dev.kyralabs.pingogram.core.ui.navigation.CoverBelow
import dev.kyralabs.pingogram.core.ui.navigation.PostponeOverlayEnter
import dev.kyralabs.pingogram.core.ui.preview.PingogramPreview
import dev.kyralabs.pingogram.core.ui.preview.PingogramPreviews
import dev.kyralabs.pingogram.core.ui.preview.PingogramVariantPreviews
import dev.kyralabs.pingogram.core.ui.text.resolve
import dev.kyralabs.pingogram.core.ui.theme.PingogramDarkTheme
import dev.kyralabs.pingogram.core.ui.theme.isDarkTheme
import dev.kyralabs.pingogram.core.ui.theme.spacing
import dev.kyralabs.pingogram.core.ui.transition.rememberEnterSettled
import dev.kyralabs.pingogram.feature.media.R
import dev.kyralabs.pingogram.feature.media.ui.preview.MediaViewerPreviewStates
import dev.kyralabs.pingogram.feature.media.ui.preview.PreviewImages
import dev.kyralabs.pingogram.feature.media.ui.zoom.ViewerZoomIndicator
import dev.kyralabs.pingogram.feature.media.ui.zoom.ZoomState
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import dev.kyralabs.pingogram.core.ui.R as UiR

/**
 * The full-screen media viewer (`REQUIREMENTS.md` FR-C10; `docs/DESIGN_SYSTEM.md` §5–6, §9): a full-bleed [Scaffold]
 * on the theme's `scrim`, edge to edge, in the dark theme of the app's colors ([PingogramDarkTheme]), as immersive
 * media is.
 *
 * - **Pages**: a [HorizontalPager] of [MediaViewerUiState.Content.items], keyed by message id, so loading older media
 *   in front keeps the page shown; newer media to the end. Each page is a [MediaPage]. The page the pager settles on
 *   goes to the view model ([MediaViewerEvent.PageSettled]). While the photo is zoomed in, the pager does not turn.
 * - **Chrome**: [ViewerTopBar] (back, sender and date, "3 of 120") and [ViewerBottomBar] (caption, a video's controls,
 *   and the floating toolbar of actions, [ViewerToolbar]: Forward, Share and Save where Telegram allows them, and
 *   More with "Show in chat", Copy and Delete where TDLib allows it), faded in and out on the motion scheme's effects
 *   springs when the media is tapped; hidden, the system bars hide too ([ImmersiveSystemBars]). Delete asks first
 *   ([DeleteMediaDialog]); on Android 8–9 the reason for the storage permission shows when the state asks for it
 *   ([StorageRationaleDialog]).
 * - **Leaving**: predictive back ([PredictiveBackDismiss]) shrinks the content towards 90% and fades the background
 *   with the gesture; a swipe down (or up) while not zoomed moves the content with the finger and fades the background,
 *   closing past a threshold or with a fling, else springing back on the default spatial spring ([DismissState]).
 *   Both call [onBack]. With animations off (reduced motion), the springs snap.
 * - **States**: a [LoadingIndicator] while the first media loads, an error with "Try again", and "This media is no
 *   longer available"; the top bar's back button in each. As an overlay destination, the viewer comes in only once it
 *   is past loading ([PostponeOverlayEnter]), so the opened photo has a page to grow into.
 * - **Keyboard and mouse** (`docs/DESIGN_SYSTEM.md` §9): the pages take the focus as they show; Left and Right turn
 *   them (mirrored in right-to-left layouts), Space plays or pauses a video ([pagesKeys]); +, − and 0 zoom the photo
 *   and Esc closes the viewer wherever the focus is ([viewerKeys]); the wheel with Ctrl zooms around the pointer.
 * - **Accessibility**: each page says what it is ("Photo, 3 of 120, Ada Lovelace, Oct 18, 9:41 AM, caption"), and
 *   offers turning to the older and newer page, zooming in and out, and showing a spoiler as custom actions; a tap
 *   (double tap with TalkBack) shows or hides the chrome.
 *
 * @param videoSurface draws the player's video in the page of the item in the player; the route passes Media3's
 *   `PlayerSurface`, previews and tests nothing.
 */
@Composable
internal fun MediaViewerScreen(
    state: MediaViewerUiState,
    onEvent: (MediaViewerEvent) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    videoSurface: @Composable (Modifier) -> Unit = {},
    canPictureInPicture: Boolean = false,
    dragOut: MediaDragOut? = null,
) {
    // The photo grows out of its bubble into its page: the viewer comes in once it has one.
    PostponeOverlayEnter(ready = state !is MediaViewerUiState.Loading)
    val appDark = isDarkTheme()
    PingogramDarkTheme {
        val content = state as? MediaViewerUiState.Content
        // The player's surface comes once the way in has settled, not inside the box the container transform measures
        // again in every frame of it; until then the page shows the video's thumbnail, as before its first frame.
        val surface = if (rememberEnterSettled()) videoSurface else NoVideoSurface
        val chrome = rememberSaveable(saver = ChromeState.Saver) { ChromeState() }
        val touchExploration = rememberTouchExploration()
        SideEffect { chrome.keptShown = touchExploration }
        val dismiss = rememberDismissState()
        // Every way out closes the viewer once, however quickly the next one follows (DismissState.dismiss).
        val leave = remember(dismiss, onBack) { { dismiss.dismiss(onBack) } }
        PredictiveBackDismiss(dismiss, onBack)
        ImmersiveSystemBars(hidden = content != null && !chrome.visible, appDark = appDark)
        val zoom = remember { ZoomState() }
        val zoomed by remember(zoom) { derivedStateOf { zoom.isZoomed } }
        val scrim = MaterialTheme.colorScheme.scrim
        BoxWithConstraints(modifier.fillMaxSize().viewerKeys(zoom, zoomable = content?.current?.zooms == true, leave)) {
            val height = constraints.maxHeight.toFloat()
            Box(Modifier.matchParentSize().drawBehind { drawRect(scrim, alpha = 1f - dismiss.fraction(height)) })
            // The opaque scrim hides the screen below while nothing drags or gestures the viewer away: it is not drawn
            // under it then, nor its stickers and indicators played (docs/PERFORMANCE.md, "Overdraw").
            val opaque = remember(dismiss, height) { { dismiss.fraction(height) == 0f } }
            CoverBelow(opaque)
            Scaffold(
                topBar = {
                    Chrome(visible = chrome.visible || content == null, dismiss, height) {
                        ViewerTopBar(content?.current, content?.let { it.count?.positionOf(it.currentIndex) }, leave)
                    }
                },
                bottomBar = {
                    if (content != null) {
                        // While zoomed the zoom's indicator takes the toolbar's place (board 25).
                        Chrome(visible = chrome.visible && !zoomed, dismiss, height, afterEnter = true) {
                            ViewerBottomBar(
                                content.current,
                                content.playback,
                                onEvent,
                                actions = actionsOf(content, onEvent),
                                canPictureInPicture = canPictureInPicture,
                            )
                        }
                    }
                },
                snackbarHost = { SnackbarHost(snackbarHostState) },
                containerColor = Color.Transparent,
                contentColor = MaterialTheme.colorScheme.onSurface,
                // The media is full bleed; the chrome takes its own insets.
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
            ) { innerPadding ->
                // A swipe up takes a playing video into picture-in-picture instead of closing the viewer.
                val swipeUp = { onEvent(MediaViewerEvent.PictureInPicture) }
                val exits = DismissExits(height, onBack, swipeUp.takeIf { canPictureInPicture && content.playsVideo })
                DismissibleContent(dismiss, zoom, exits) {
                    ViewerContent(state, chrome, zoom, onEvent, surface, Modifier.padding(innerPadding), dragOut)
                    // Inside the dismissible content, so a swipe that starts on them still closes or goes to PiP.
                    if (content != null) CenterChrome(content, chrome, dismiss, height, onEvent)
                }
            }
            ViewerZoomIndicator(zoom, visible = chrome.visible)
        }
        if (content != null) ViewerDialogs(content, onEvent)
    }
}

/**
 * The toolbar of actions on the current item of [content] ([ViewerToolbar]), with its full file's state for a Share,
 * Save or Copy that waits for it; Copy for photos only, the speed for videos only.
 */
private fun actionsOf(
    content: MediaViewerUiState.Content,
    onEvent: (MediaViewerEvent) -> Unit,
): @Composable () -> Unit {
    val media = content.current.media
    val file = ItemFile(media.fileId, content.files[media.fileId])
    val speed = content.actions.speed.takeIf { media is ViewerMedia.Clip }
    return {
        ViewerToolbar(content.actions, photoFileId = (media as? ViewerMedia.Image)?.fileId, file, speed, onEvent)
    }
}

/**
 * Where a drag of the page leaves to: down past a threshold of the page's [height], or with a fling, closes the viewer
 * ([onBack]); up hands the playing video to picture-in-picture ([onSwipeUp]) where it can, else it closes too.
 */
private class DismissExits(
    val height: Float,
    val onBack: () -> Unit,
    val onSwipeUp: (() -> Unit)?,
)

/**
 * [content] following [dismiss]: shrunk by a predictive back gesture, and moved by a vertical drag, which leaves
 * through [exits], else springs back on the motion scheme's default spatial spring. No drag while the photo is zoomed
 * in ([zoom]): it pans the photo then.
 */
@Composable
private fun DismissibleContent(
    dismiss: DismissState,
    zoom: ZoomState,
    exits: DismissExits,
    content: @Composable BoxScope.() -> Unit,
) {
    val scope = rememberCoroutineScope()
    val settle = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val zoomed by remember(zoom) { derivedStateOf { zoom.isZoomed } }
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .followingDismiss(dismiss)
                .layoutFollowingDismiss(dismiss)
                .draggable(
                    state = dismiss.draggableState,
                    orientation = Orientation.Vertical,
                    enabled = !zoomed && !dismiss.isDismissed,
                    onDragStarted = { dismiss.onDragStarted() },
                    onDragStopped = { velocity ->
                        dismiss.onDragStopped(
                            velocity,
                            exits.height,
                            settle,
                            scope,
                            exits.onSwipeUp,
                            onDismiss = exits.onBack,
                        )
                    },
                ),
        content = content,
    )
}

/** The pages, or what shows instead of them. [modifier] keeps the states clear of the chrome; the pages ignore it. */
@Composable
private fun ViewerContent(
    state: MediaViewerUiState,
    chrome: ChromeState,
    zoom: ZoomState,
    onEvent: (MediaViewerEvent) -> Unit,
    videoSurface: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    dragOut: MediaDragOut? = null,
) {
    OpenMediaTraceEffect(shown = state is MediaViewerUiState.Content)
    when (state) {
        MediaViewerUiState.Loading -> {
            val resources = LocalResources.current
            Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                DelayedLoadingIndicator(
                    Modifier.semantics { contentDescription = resources.getString(R.string.media_loading) },
                )
            }
        }

        is MediaViewerUiState.Error -> {
            ViewerError(state.error, onRetry = { onEvent(MediaViewerEvent.Retry) }, modifier)
        }

        MediaViewerUiState.Unavailable -> {
            ViewerUnavailable(modifier)
        }

        is MediaViewerUiState.Content -> {
            // Only what the pages show: the toolbar's actions, which come in while the viewer opens, as a state.
            val actions = rememberUpdatedState(state.actions)
            val pages = PagerContent(state.items, state.currentIndex, state.count, state.files, state.playback, actions)
            MediaPager(pages, chrome, zoom, onEvent, videoSurface, dragOut)
        }
    }
}

/**
 * The chrome's bars, shown while [visible], fading in on the default and out on the fast effects spring, and with
 * the background while a gesture closes the viewer (on a page [height] pixels tall).
 */
@Composable
internal fun Chrome(
    visible: Boolean,
    dismiss: DismissState,
    height: Float,
    modifier: Modifier = Modifier,
    afterEnter: Boolean = false,
    content: @Composable () -> Unit,
) {
    // The bottom bar waits for the way in to end (rememberEnterSettled), then fades in; the top bar shows from the
    // start.
    if (afterEnter && !rememberEnterSettled()) return
    val motionScheme = MaterialTheme.motionScheme
    val visibleState = remember { MutableTransitionState(visible && !afterEnter) }
    visibleState.targetState = visible
    AnimatedVisibility(
        visibleState = visibleState,
        modifier = modifier.graphicsLayer { alpha = 1f - dismiss.fraction(height) },
        enter = fadeIn(motionScheme.defaultEffectsSpec()),
        exit = fadeOut(motionScheme.fastEffectsSpec()),
    ) {
        content()
    }
}

/**
 * The pages of [content], starting on its current item and keyed by message id; the page settled on goes to [onEvent]
 * by its message id and resets [zoom]. Only the settled page of a shown photo zooms, and only it moves between the
 * viewer and its bubble. A tap shows a spoiler, or else shows or hides [chrome]. With [dragOut], the settled page's
 * file can be dragged into another app where Telegram lets it leave the chat ([MediaActions.canSave]). Once the way in
 * has settled, the pages beside the shown one are composed too, so a swipe finds them decoded.
 */
@Composable
private fun MediaPager(
    content: PagerContent,
    chrome: ChromeState,
    zoom: ZoomState,
    onEvent: (MediaViewerEvent) -> Unit,
    videoSurface: @Composable (Modifier) -> Unit,
    dragOut: MediaDragOut? = null,
) {
    val zoomed by remember(zoom) { derivedStateOf { zoom.isZoomed } }
    val pagerState = rememberViewerPagerState(content.currentIndex, content.items)
    SettledPageEffect(pagerState, content.items, zoom, onEvent)
    val scope = rememberCoroutineScope()
    // Taps, keys and screen readers turn the page as a swipe settles: on the default spatial spring.
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val turn: suspend (Int) -> Unit = { pagerState.animateScrollToPage(it, animationSpec = spec) }
    HorizontalPager(
        state = pagerState,
        modifier = Modifier.fillMaxSize().pagesKeys(pagerState, content.current, content.playback, zoom, onEvent),
        pageSpacing = MaterialTheme.spacing.large,
        beyondViewportPageCount = if (rememberEnterSettled()) 1 else 0,
        userScrollEnabled = !zoomed,
        key = { index -> content.items[index].messageId },
    ) { page ->
        val item = content.items[page]
        val isShown = page == pagerState.settledPage
        val pageZoom = zoom.takeIf { isShown && item.media is ViewerMedia.Image && !item.isHidden }
        val onTap = pageTap(item, chrome, onEvent)
        val info = PageInfo(item, page, content.items.size, content.count?.positionOf(page))
        val playback = content.playback?.takeIf { it.messageId == item.messageId }
        val onHold = { held: Boolean -> onEvent(MediaViewerEvent.HoldLivePhoto(item.messageId, held)) }
        val live = LiveActions(playing = playback != null, onHold).takeIf { item.isLivePhoto }
        MediaPage(
            item = item,
            files = content.files,
            playback = playback,
            onTap = onTap,
            onPlay = { onEvent(MediaViewerEvent.PlayPause) },
            onCancelStream = { onEvent(MediaViewerEvent.CancelStream) },
            videoSurface = videoSurface,
            sharesBounds = isShown,
            onSideTap =
                sideTurn(page, content.items.size) { scope.launch { turn(it) } }
                    .takeIf { !item.isHidden && !chrome.keptShown },
            modifier =
                Modifier.pageSemantics(
                    page = info,
                    chromeVisible = chrome.visible,
                    zoomed = isShown && zoomed,
                    actions =
                        pageActions(
                            info,
                            pageZoom,
                            isShown && zoomed,
                            scope,
                            live,
                            if (isShown) content.actions.value else null,
                            onEvent,
                            turn,
                        ),
                    onTap = onTap.takeUnless { chrome.keptShown && !item.isHidden },
                ),
            zoom = pageZoom,
            onHold = onHold.takeIf { item.isLivePhoto },
            onDragOut = dragOut.forPage(content.files, item, isShown) { content.actions.value.canSave },
        )
    }
}

/** A live photo's custom actions: "Play live photo", or "Stop live photo" while it [playing], through [hold]. */
private class LiveActions(
    val playing: Boolean,
    val hold: (held: Boolean) -> Unit,
)

/**
 * What [MediaPager] shows of the viewer's content: its pages and their files, and the toolbar's [actions] as a state
 * read only where the shown page needs them, so their changes do not compose the pages again.
 */
@Immutable
private data class PagerContent(
    val items: ImmutableList<MediaItem>,
    val currentIndex: Int,
    val count: MediaCount?,
    val files: ImmutableMap<Int, FileState>,
    val playback: VideoPlayback?,
    val actions: State<MediaActions>,
) {
    val current: MediaItem get() = items[currentIndex]
}

/** No player surface: the pages show the video's thumbnail instead, while the viewer comes in. */
private val NoVideoSurface: @Composable (Modifier) -> Unit = {}

/** Page [index] of [count], showing [item] at [position] among the chat's media (null while unknown). */
private class PageInfo(
    val item: MediaItem,
    val index: Int,
    val count: Int,
    val position: MediaPosition?,
)

/**
 * What screen readers get of a page: what it shows ([pageDescription]), whether it is [zoomed] in, a click that shows
 * or hides the chrome (or shows a spoiler) through [onTap], and its custom [actions]. Every string is built in the
 * `semantics` block, only when something reads the semantics tree (`docs/PERFORMANCE.md` §4).
 */
@Composable
private fun Modifier.pageSemantics(
    page: PageInfo,
    chromeVisible: Boolean,
    zoomed: Boolean,
    actions: (Resources) -> List<CustomAccessibilityAction>,
    onTap: (() -> Unit)?,
): Modifier {
    val resources = LocalResources.current
    return semantics {
        contentDescription = pageDescription(resources, page.item, page.position)
        if (zoomed) stateDescription = resources.getString(R.string.media_zoomed_in)
        val clickLabel =
            when {
                page.item.isHidden -> R.string.media_show_spoiler
                chromeVisible -> R.string.media_hide_controls
                else -> R.string.media_show_controls
            }
        // With TalkBack the controls always show: the page has no tap to hide them (board 25).
        if (onTap != null) {
            onClick(label = resources.getString(clickLabel)) {
                onTap()
                true
            }
        }
        customActions = actions(resources)
    }
}

/**
 * The custom actions of a page for screen readers, built from the resources when the semantics are read: turn to the
 * older and newer page ([turn], in [scope]), zoom the photo in and out with [zoom], on the motion scheme's default
 * spatial spring (out only while [zoomed] in), play or stop a live photo ([live]), and save, share or delete the shown
 * media ([media]), as the toolbar does.
 */
@Suppress("LongParameterList") // The page, its zoom, its live photo, its actions, and how to turn pages.
@Composable
private fun pageActions(
    page: PageInfo,
    zoom: ZoomState?,
    zoomed: Boolean,
    scope: CoroutineScope,
    live: LiveActions?,
    media: MediaActions?,
    onEvent: (MediaViewerEvent) -> Unit,
    turn: suspend (page: Int) -> Unit,
): (Resources) -> List<CustomAccessibilityAction> {
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    return { resources ->
        fun action(
            @StringRes label: Int,
            perform: () -> Unit,
        ) = CustomAccessibilityAction(resources.getString(label)) {
            perform()
            true
        }
        listOfNotNull(
            action(R.string.media_show_older) { scope.launch { turn(page.index - 1) } }.takeIf { page.index > 0 },
            action(R.string.media_show_newer) { scope.launch { turn(page.index + 1) } }
                .takeIf { page.index < page.count - 1 },
            zoom?.let { action(R.string.media_zoom_in) { it.step(ZOOM_STEP, spec, scope) } },
            zoom?.takeIf { zoomed }?.let { action(R.string.media_zoom_out) { it.step(1 / ZOOM_STEP, spec, scope) } },
            live?.let {
                if (it.playing) {
                    action(R.string.media_live_stop) {
                        it.hold(false)
                    }
                } else {
                    action(R.string.media_live_play) { it.hold(true) }
                }
            },
            // The toolbar's own actions, on the photo itself (board 25), while none is under way.
            media
                ?.takeIf {
                    it.canSave && it.pending == null
                }?.let { action(R.string.media_save) { onEvent(MediaViewerEvent.Save) } },
            media
                ?.takeIf {
                    it.canSave && it.pending == null
                }?.let { action(R.string.media_share) { onEvent(MediaViewerEvent.Share) } },
            media?.takeIf { it.canDelete }?.let { action(R.string.media_delete) { onEvent(MediaViewerEvent.Delete) } },
        )
    }
}

/** "Photo, 3 of 120, Ada Lovelace, Oct 18, 9:41 AM, caption": what the page shows, for screen readers. */
private fun pageDescription(
    resources: Resources,
    item: MediaItem,
    position: MediaPosition?,
): String {
    val kind =
        when (item.media) {
            is ViewerMedia.Image -> if (item.isLivePhoto) R.string.media_live_photo else UiR.string.preview_photo
            is ViewerMedia.Clip -> UiR.string.preview_video
            is ViewerMedia.Gif -> UiR.string.preview_gif
        }
    val parts =
        listOfNotNull(
            resources.getString(kind),
            resources.getString(R.string.media_spoiler).takeIf { item.isHidden },
            position?.let { positionText(resources, it) },
            item.sender.resolve(resources),
            item.date,
            item.caption.text.takeIf { it.isNotEmpty() && !item.isHidden },
        )
    return parts.reduce { joined, part -> resources.getString(R.string.media_description_part, joined, part) }
}

/** Whether the photo of this item zooms: a photo, not hidden by a spoiler. */
internal val MediaItem.zooms: Boolean get() = media is ViewerMedia.Image && !isHidden

/** How much one "Zoom in" from an accessibility service or the keyboard zooms, and one "Zoom out" undoes. */
internal const val ZOOM_STEP = 2f

@PingogramPreviews
@PingogramVariantPreviews
@Composable
private fun MediaViewerScreenPreview(
    @PreviewParameter(MediaViewerPreviewStates::class) state: MediaViewerUiState,
) {
    PingogramPreview { PreviewImages { MediaViewerScreen(state = state, onEvent = {}, onBack = {}) } }
}
