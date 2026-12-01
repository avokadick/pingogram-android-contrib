package dev.kyralabs.pingogram.feature.media.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.WavyProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.keepScreenOn
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.toSize
import coil3.memory.MemoryCache
import dev.kyralabs.pingogram.core.domain.model.FileState
import dev.kyralabs.pingogram.core.domain.model.PhotoSize
import dev.kyralabs.pingogram.core.domain.model.Thumbnail
import dev.kyralabs.pingogram.core.domain.model.ThumbnailFormat
import dev.kyralabs.pingogram.core.ui.theme.pingogramColors
import dev.kyralabs.pingogram.core.ui.theme.sizes
import dev.kyralabs.pingogram.core.ui.theme.spacing
import dev.kyralabs.pingogram.core.ui.transition.sharedMediaViewerBounds
import dev.kyralabs.pingogram.feature.media.R
import dev.kyralabs.pingogram.feature.media.ui.zoom.ZoomBounds
import dev.kyralabs.pingogram.feature.media.ui.zoom.ZoomState
import dev.kyralabs.pingogram.feature.media.ui.zoom.detectZoomGestures
import dev.kyralabs.pingogram.feature.media.ui.zoom.fittedSize
import kotlinx.collections.immutable.ImmutableMap
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.NumberFormat
import dev.kyralabs.pingogram.core.ui.R as UiR

/**
 * One page of the viewer: [item]'s media fitted in the page, centered, on the screen's background.
 *
 * - **Photos**: the blurred minithumbnail, over it the largest smaller size already on the device (what the bubble
 *   showed), and over that the full size, faded in once loaded ([ViewerImage]); a determinate
 *   [CircularWavyProgressIndicator] while the full size downloads. With [zoom] (the shown page's), pinch to zoom,
 *   double tap to zoom in around the tap and out again on the motion scheme's default spatial spring, and drag to pan
 *   while zoomed ([ZoomState], drawn in the draw phase).
 * - **Videos and GIFs**: the blurred minithumbnail and the thumbnail, with the download's progress, until the file is
 *   on the device; once the item is in the player ([playback]), [videoSurface] under them, uncovered when the first
 *   frame shows. The screen stays on while a video plays. While power saving keeps it from playing by itself
 *   ([VideoPlayback.waitsForTap]), a play button over it calls [onPlay].
 * - **Live photos** (a photo with its motion) show "LIVE" at their top start ([LiveBadge]); pressed and held, [onHold]
 *   is told, and the motion plays over the still while held (board 25). A hold does not toggle the chrome.
 * - **Spoilers** ([MediaItem.isHidden]) show only the blurred minithumbnail and "Tap to show".
 * - **Container transform**: the fitted media shares its bounds with the bubble of the same message in the
 *   conversation ([sharedMediaViewerBounds]), growing out of it as the viewer opens and shrinking back into it as it
 *   closes, from exactly the corners the media shows in its bubble to square ones and back. Not while zoomed in: the
 *   zoomed photo fades out with the screen instead; nor without [sharesBounds], as for the pages beside the shown
 *   one. The layers crop to the moving bounds, so a photo cropped in its
 *   bubble uncrops as it grows.
 *
 * With [onDragOut], a long press then a move drags the item's file into another app ([detectDragOutAfterLongPress]),
 * not while the photo is zoomed in.
 *
 * A tap calls [onTap] (the screen toggles its chrome, or shows the spoiler); a tap near the start or end side
 * (`sizes.sideTapZone`, at most a third of the width, mirrored right to left) calls [onSideTap] instead, with whether
 * it was the end side, unless the photo is zoomed in or [onSideTap] is null. A double tap waits for the second tap
 * only where it zooms. Screen readers get no semantics from here: the pager describes the page.
 */
@Suppress("LongParameterList") // The item, its files and its player, its taps, the video's surface and the zoom.
@Composable
internal fun MediaPage(
    item: MediaItem,
    files: ImmutableMap<Int, FileState>,
    playback: VideoPlayback?,
    onTap: () -> Unit,
    onPlay: () -> Unit,
    videoSurface: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier,
    zoom: ZoomState? = null,
    sharesBounds: Boolean = true,
    onSideTap: ((end: Boolean) -> Unit)? = null,
    onHold: ((held: Boolean) -> Unit)? = null,
    onCancelStream: (() -> Unit)? = null,
    onDragOut: (() -> Boolean)? = null,
) {
    val media = item.media
    val zoomState = zoom?.takeIf { media is ViewerMedia.Image && !item.isHidden }
    val playing = playback?.isPlaying == true && media is ViewerMedia.Clip
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .then(if (playing) Modifier.keepScreenOn() else Modifier)
            .pageGestures(zoomState, onTap, onSideTap, onHold, onDragOut),
    ) {
        val container = Size(constraints.maxWidth.toFloat(), constraints.maxHeight.toFloat())
        val fitted = fittedSize(media.width, media.height, container)
        val fittedDp = with(LocalDensity.current) { DpSize(fitted.width.toDp(), fitted.height.toDp()) }
        if (zoomState != null) SideEffect { zoomState.bounds = ZoomBounds(container, fitted) }
        val zoomed by remember(zoomState) { derivedStateOf { zoomState?.isZoomed == true } }
        Box(
            Modifier
                .align(Alignment.Center)
                .size(fittedDp)
                .sharedMediaViewerBounds(item.messageId, enabled = sharesBounds && !zoomed)
                .zoomedBy(zoomState),
        ) {
            MediaLayers(item, files, playback, videoSurface)
            if (item.isLivePhoto) LiveBadge(Modifier.align(Alignment.TopStart).padding(MaterialTheme.spacing.medium))
        }
        when {
            item.isHidden -> {
                SpoilerLabel(Modifier.align(Alignment.Center))
            }

            playback?.waitsForTap == true -> {
                PlayButton(onPlay, Modifier.align(Alignment.Center))
            }

            // A video in the player streams until its first frame: what came of it, then the seek bar shows it.
            playback != null && media is ViewerMedia.Clip && !playback.showsFrame -> {
                StreamingStatus(media.fileId, files[media.fileId], onCancelStream, Modifier.align(Alignment.Center))
            }

            playback?.showsFrame != true -> {
                DownloadProgress(media.fileId, files[media.fileId], Modifier.align(Alignment.Center))
            }
        }
    }
}

/**
 * Taps ([onTap], or [onSideTap] near a side) and, with [zoom], double taps that zoom around the tap and pinches
 * ([detectZoomGestures]). The taps are outside the pinch, so they see the moves the pinch consumed and take no pan for
 * a tap. With [onDragOut], a long press then a move drags the file out ([detectDragOutAfterLongPress]).
 */
@Composable
private fun Modifier.pageGestures(
    zoom: ZoomState?,
    onTap: () -> Unit,
    onSideTap: ((end: Boolean) -> Unit)?,
    onHold: ((held: Boolean) -> Unit)?,
    onDragOut: (() -> Boolean)?,
): Modifier {
    val scope = rememberCoroutineScope()
    val spec = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnSideTap by rememberUpdatedState(onSideTap)
    val currentOnHold by rememberUpdatedState(onHold)
    val currentOnDragOut by rememberUpdatedState(onDragOut)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val sideZone = MaterialTheme.sizes.sideTapZone
    val holds = onHold != null
    val pinches = if (zoom != null) Modifier.pointerInput(zoom) { detectZoomGestures(zoom, scope) } else Modifier
    // It consumes on the initial pass, before the taps and pinches see the move, wherever it sits in the chain.
    val drags =
        if (onDragOut == null) {
            Modifier
        } else {
            Modifier.pointerInput(zoom) {
                detectDragOutAfterLongPress(
                    canStart = { zoom?.isZoomed != true },
                    onDragOut = { currentOnDragOut?.invoke() == true },
                )
            }
        }
    return pointerInput(zoom, rtl, holds, sideZone) {
        val holdAfter = viewConfiguration.longPressTimeoutMillis
        detectTapGestures(
            // A live photo plays while held: once held for a long press, until let go.
            onPress = {
                if (holds) {
                    val hold =
                        scope.launch {
                            delay(holdAfter)
                            currentOnHold?.invoke(true)
                        }
                    tryAwaitRelease()
                    if (hold.isCompleted) currentOnHold?.invoke(false) else hold.cancel()
                }
            },
            // A hold never toggles the chrome.
            onLongPress = if (holds) ({}) else null,
            onTap = { tap ->
                val side =
                    currentOnSideTap?.takeIf { zoom?.isZoomed != true }?.let {
                        sideOf(
                            tap.x,
                            size.width,
                            sideZone.toPx(),
                            rtl,
                        )
                    }
                if (side == null) currentOnTap() else currentOnSideTap?.invoke(side)
            },
            onDoubleTap = zoom?.let { state -> { tap -> state.toggle(tap - size.toSize().center, spec, scope) } },
        )
    }.then(pinches.then(drags))
}

/** Scaled and moved as [zoom] says, in the draw phase; unchanged without one. */
private fun Modifier.zoomedBy(zoom: ZoomState?): Modifier =
    if (zoom == null) {
        this
    } else {
        graphicsLayer {
            val current = zoom.zoom
            scaleX = current.scale
            scaleY = current.scale
            translationX = current.pan.x
            translationY = current.pan.y
        }
    }

/** What [item] shows in its fitted box: the hidden spoiler's minithumbnail, or its media's layers. */
@Composable
private fun BoxScope.MediaLayers(
    item: MediaItem,
    files: ImmutableMap<Int, FileState>,
    playback: VideoPlayback?,
    videoSurface: @Composable (Modifier) -> Unit,
) {
    val media = item.media
    if (item.isHidden) {
        BlurredMinithumbnail(media.minithumbnail, Modifier.matchParentSize())
    } else {
        when (media) {
            is ViewerMedia.Image -> {
                // A live photo's motion plays over the still once its first frame shows (a GIF's playback).
                if (playback != null) videoSurface(Modifier.matchParentSize())
                if (playback?.showsFrame != true) PhotoLayers(media, files)
            }

            is ViewerMedia.Clip -> {
                VideoLayers(media, media.thumbnail, playback, videoSurface)
            }

            is ViewerMedia.Gif -> {
                VideoLayers(media, media.thumbnail, playback, videoSurface)
            }
        }
    }
}

/** The blurred minithumbnail, the largest smaller size already on the device, and the full size over them. */
@Composable
private fun BoxScope.PhotoLayers(
    media: ViewerMedia.Image,
    files: ImmutableMap<Int, FileState>,
) {
    // The bubble's copy of the full size, in memory: it shows at full opacity from the first frame, and the full size
    // decoded for the page takes its place without a fade, rather than both hidden behind the minithumbnail meanwhile.
    val fullCached = cachedImageKey(media.full.file.id) != null
    val full = rememberViewerImageAlpha(media.full.file.id, fadeIn = !fullCached)
    // The preview shows at full opacity from the start (what the bubble decoded stands in while it loads), so what
    // covers the minithumbnail is its having loaded, or the full size having faded in.
    val previewShown = remember(media.full.file.id) { mutableStateOf(false) }
    BlurredMinithumbnail(
        media.minithumbnail,
        Modifier.matchParentSize(),
        covered = remember(full, previewShown) { { previewShown.value || full.value >= 1f } },
    )
    val cachedImages = LocalCachedImages.current
    val preview = remember(media, files, cachedImages) { previewSize(media, files, cachedImages) }
    // Gone once the full size faded in over it, not drawn under it in every frame of a swipe, zoom or drag.
    val fullShown by remember(full) { derivedStateOf { full.value >= 1f } }
    if (preview != null && !fullShown) {
        ViewerImage(
            preview.file.id,
            preview.width,
            preview.height,
            Modifier.matchParentSize(),
            fadeIn = false,
            fromMemory = true,
            onShown = { previewShown.value = true },
        )
    }
    val window = LocalWindowInfo.current.containerSize
    val decode = remember(media.full, window) { viewerDecodeSize(media.full.width, media.full.height, window) }
    ViewerImage(media.full.file.id, decode.width, decode.height, Modifier.matchParentSize(), alpha = full)
}

/**
 * The surface once the item is in the player, covered by the blurred minithumbnail and the [thumbnail] until its first
 * frame shows: until then the surface may still hold the last frame of the item played before.
 */
@Composable
private fun BoxScope.VideoLayers(
    media: ViewerMedia,
    thumbnail: Thumbnail?,
    playback: VideoPlayback?,
    videoSurface: @Composable (Modifier) -> Unit,
) {
    if (playback != null) videoSurface(Modifier.matchParentSize())
    if (playback?.showsFrame != true) {
        val picture = thumbnail?.takeIf { it.isPicture }
        val alpha = rememberViewerImageAlpha(picture?.file?.id ?: 0)
        BlurredMinithumbnail(
            media.minithumbnail,
            Modifier.matchParentSize(),
            covered = if (picture != null) remember(alpha) { coveredBy(alpha) } else NotCovered,
        )
        if (picture != null) {
            ViewerImage(picture.file.id, picture.width, picture.height, Modifier.matchParentSize(), alpha = alpha)
        }
    }
}

/**
 * A determinate wavy indicator of the download of [fileId], whose state is [state], while it is not complete; nothing
 * once it is or unknown. The progress comes from [LocalFileProgress] where the screen has it.
 */
@Composable
private fun DownloadProgress(
    fileId: Int,
    state: FileState?,
    modifier: Modifier = Modifier,
) {
    if (state == null || state is FileState.Downloaded) return
    val lookup = LocalFileProgress.current
    val progress = { progressOf(fileId, state, lookup) }
    val description = stringResource(R.string.media_downloading)
    // Screen readers hear the progress as it moves, in steps of a tenth, so they are not interrupted at every update;
    // only those steps compose this again, the indicator reads the progress where it draws it.
    val step by remember(fileId, state, lookup) {
        derivedStateOf { (progress() * PROGRESS_STEPS).toInt().coerceIn(0, PROGRESS_STEPS) }
    }
    val locale = LocalConfiguration.current.locales[0]
    val percent =
        remember(step, locale) {
            NumberFormat.getPercentInstance(locale).format(step / PROGRESS_STEPS.toDouble())
        }
    Box(
        modifier =
            modifier
                .background(MaterialTheme.pingogramColors.mediaOverlay, CircleShape)
                .padding(MaterialTheme.spacing.small)
                .clearAndSetSemantics {
                    contentDescription = description
                    stateDescription = percent
                    liveRegion = LiveRegionMode.Polite
                },
        contentAlignment = Alignment.Center,
    ) {
        CircularWavyProgressIndicator(
            progress = progress,
            modifier = Modifier.size(WavyProgressIndicatorDefaults.CircularContainerSize),
        )
    }
}

/** How finely screen readers hear a download's progress: in tenths. */
private const val PROGRESS_STEPS = 10

/**
 * Play, over a video or GIF that power saving keeps from playing by itself: a large filled icon button on
 * `mediaOverlay`, as the conversation's download button over a photo left for a tap.
 */
@Composable
private fun PlayButton(
    onPlay: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.pingogramColors
    FilledIconButton(
        onClick = onPlay,
        modifier = modifier.size(IconButtonDefaults.largeContainerSize()),
        shapes = IconButtonDefaults.shapes(),
        colors =
            IconButtonDefaults.filledIconButtonColors(
                containerColor = colors.mediaOverlay,
                contentColor = colors.onMediaOverlay,
            ),
    ) {
        Icon(
            painter = painterResource(UiR.drawable.ic_play_arrow_filled),
            contentDescription = stringResource(R.string.media_play),
            modifier = Modifier.size(IconButtonDefaults.largeIconSize),
        )
    }
}

/** "Tap to show" over a hidden spoiler, as a label on `mediaOverlay`. Its page's description says what it is. */
@Composable
private fun SpoilerLabel(modifier: Modifier = Modifier) {
    val colors = MaterialTheme.pingogramColors
    Text(
        text = stringResource(R.string.media_spoiler_reveal),
        modifier =
            modifier
                .background(colors.mediaOverlay, CircleShape)
                .padding(horizontal = MaterialTheme.spacing.large, vertical = MaterialTheme.spacing.small)
                .clearAndSetSemantics {},
        color = colors.onMediaOverlay,
        style = MaterialTheme.typography.labelLarge,
    )
}

/**
 * The largest size of [media]'s photo other than the full one that is on the device, or in memory ([cached]) before
 * [files] says what is on the device; null if none is.
 */
private fun previewSize(
    media: ViewerMedia.Image,
    files: Map<Int, FileState>,
    cached: Map<Int, MemoryCache.Key>,
): PhotoSize? =
    media.photo.sizes
        .filter {
            it.file.id != media.full.file.id &&
                (files[it.file.id] is FileState.Downloaded || it.file.id in cached)
        }.maxByOrNull { it.width.toLong() * it.height }

/** JPEG, PNG, WebP and GIF thumbnails are pictures; MPEG4, WebM and TGS ones are animations Coil does not show. */
private val Thumbnail.isPicture: Boolean
    get() =
        when (format) {
            ThumbnailFormat.Jpeg, ThumbnailFormat.Png, ThumbnailFormat.Webp, ThumbnailFormat.Gif -> true
            ThumbnailFormat.Mpeg4, ThumbnailFormat.Webm, ThumbnailFormat.Tgs -> false
        }

/** Nothing covers the minithumbnail: an item without a picture to show over it. */
private val NotCovered: () -> Boolean = { false }
