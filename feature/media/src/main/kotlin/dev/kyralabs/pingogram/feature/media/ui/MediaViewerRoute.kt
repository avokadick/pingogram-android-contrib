package dev.kyralabs.pingogram.feature.media.ui

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.annotation.StringRes
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.core.app.ActivityCompat
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.compose.PlayerSurface
import androidx.media3.ui.compose.SURFACE_TYPE_TEXTURE_VIEW
import dev.kyralabs.pingogram.core.ui.component.SecureWindow
import dev.kyralabs.pingogram.core.ui.file.ExternalFileResult
import dev.kyralabs.pingogram.core.ui.file.mimeTypeOfFile
import dev.kyralabs.pingogram.core.ui.file.shareTdlibFile
import dev.kyralabs.pingogram.core.ui.file.tdlibFileUri
import dev.kyralabs.pingogram.core.ui.text.errorMessage
import dev.kyralabs.pingogram.core.ui.text.isDebuggable
import dev.kyralabs.pingogram.core.ui.trace.MediaViewerTrace
import dev.kyralabs.pingogram.feature.media.R
import dev.kyralabs.pingogram.feature.media.pip.VideoPipActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/**
 * The media viewer of the route's message, pushed above everything: hoists its [MediaViewerViewModel] and tells it
 * when the screen is started and stopped, which plays and pauses. Its [MediaViewerEffect]s show snackbars (one for a
 * failed page offers to try again), hand a file to the system's share sheet, put a photo on the clipboard, and on
 * Android 8–9 check and ask for the storage permission that saving needs ([MediaViewerEffects]). [onBack] leaves it,
 * as deleting the last item does; [onShowInChat] opens the conversation at the current item's message, [onForward]
 * the forward sheet for its message, [onMakeSticker] the sticker maker on its photo. A secret chat's media keeps the
 * window secure ([SecureWindow]). [notices] shows,
 * in the viewer's snackbar host, snackbars of other features (what came of forwarding).
 *
 * Videos draw on Media3's [PlayerSurface] in a `TextureView`: unlike a `SurfaceView`, it scales, moves and fades with
 * the page (predictive back, swipe to close, and the container transform that opens the viewer), at a little more
 * power per frame. Choosing the surface type is Media3's [UnstableApi], hence the opt-in.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun MediaViewerRoute(
    onBack: () -> Unit,
    onShowInChat: (chatId: Long, messageId: Long) -> Unit,
    modifier: Modifier = Modifier,
    onForward: (chatId: Long, messageIds: List<Long>) -> Unit = { _, _ -> },
    onMakeSticker: (fileId: Int) -> Unit = {},
    notices: @Composable (SnackbarHostState) -> Unit = {},
    viewModel: MediaViewerViewModel = hiltViewModel(),
    hint: ControlsHintViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isSecretChat by viewModel.isSecretChat.collectAsStateWithLifecycle()
    // The viewer is gone once its exit transition settled (docs/PERFORMANCE.md §9, "Opening and closing media").
    DisposableEffect(Unit) { onDispose { MediaViewerTrace.endClose() } }
    // No screenshots of a secret chat's media, as in its conversation.
    SecureWindow(secure = isSecretChat)
    LifecycleStartEffect(viewModel) {
        viewModel.onEvent(MediaViewerEvent.Started)
        onStopOrDispose { viewModel.onEvent(MediaViewerEvent.Stopped) }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    MediaViewerEffects(
        effects = viewModel.effects,
        snackbarHostState = snackbarHostState,
        onEvent = viewModel::onEvent,
        exits =
            remember(onBack, onShowInChat, onForward, onMakeSticker) {
                ViewerExits(onBack, onShowInChat, onForward, onMakeSticker)
            },
    )
    notices(snackbarHostState)
    ControlsHintEffect(hint, snackbarHostState)
    // Hiding the controls goes to the hint's view model; everything else to the viewer's.
    val onEvent =
        remember(viewModel, hint) {
            { event: MediaViewerEvent ->
                if (event == MediaViewerEvent.ControlsHidden) hint.onControlsHidden() else viewModel.onEvent(event)
            }
        }
    val context = LocalContext.current
    val pictureInPicture =
        remember(context) { context.packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE) }
    val progress = viewModel.downloadProgress.collectAsStateWithLifecycle()
    // Read where each indicator draws: a download's progress composes nothing else (LocalFileProgress).
    val fileProgress = remember(progress) { { fileId: Int -> progress.value[fileId] } }
    CompositionLocalProvider(
        LocalFileProgress provides fileProgress,
        // What the conversation decoded, indexed once as the viewer opens: its pages show it from the first frame.
        LocalCachedImages provides rememberCachedImages(),
    ) {
        MediaViewerScreen(
            state = state,
            onEvent = onEvent,
            onBack = onBack,
            modifier = modifier.testTag(MEDIA_VIEWER_TEST_TAG),
            snackbarHostState = snackbarHostState,
            // Never a secret chat's media, which only this secure window may show.
            canPictureInPicture = pictureInPicture && !isSecretChat,
            // Nothing drags out of a secret chat, whose screenshots are blocked too (owner decision 2026-11-15).
            dragOut = rememberMediaDragOut().takeUnless { isSecretChat },
            videoSurface = { surfaceModifier ->
                PlayerSurface(
                    player = viewModel.surfacePlayer,
                    modifier = surfaceModifier,
                    surfaceType = SURFACE_TYPE_TEXTURE_VIEW,
                )
            },
        )
    }
}

/** "Tap to show controls" in a snackbar, the first time on this phone the user hides the controls (board 25). */
@Composable
private fun ControlsHintEffect(
    hint: ControlsHintViewModel,
    snackbarHostState: SnackbarHostState,
) {
    val resources = LocalResources.current
    LaunchedEffect(hint) {
        hint.hints.collect {
            launch {
                snackbarHostState.showSnackbar(
                    resources.getString(R.string.media_controls_hint),
                )
            }
        }
    }
}

/**
 * Handles [effects], sending what comes of them to [onEvent]:
 *
 * - **Snackbars**, the newest replacing the one shown: errors, offering to try again ([MediaViewerEvent.Retry]); a
 *   file that cannot be played, shared or saved; a file saved into the gallery; a refused storage permission, offering
 *   the app's settings, where it can be granted once the system no longer asks.
 * - **Share**: the file goes to the system's share sheet with the activity ([shareTdlibFile]); a snackbar if it cannot.
 * - **Copy**: the photo goes on the clipboard as a `content://` URI of the app's `FileProvider` ([copy]),
 *   which apps that paste it may read; a snackbar says so below Android 13, where the system shows no confirmation.
 * - **Show in chat**, **Forward**, **Make a sticker** and **Close** go where [exits] lead.
 * - **Storage permission** (Android 8–9): whether the system wants its reason shown first
 *   ([ActivityCompat.shouldShowRequestPermissionRationale]), and the system's request, whose answer goes back.
 */
@Composable
private fun MediaViewerEffects(
    effects: Flow<MediaViewerEffect>,
    snackbarHostState: SnackbarHostState,
    onEvent: (MediaViewerEvent) -> Unit,
    exits: ViewerExits,
) {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val resources = LocalResources.current
    val showErrorDetails = isDebuggable()
    val currentOnEvent by rememberUpdatedState(onEvent)
    val currentExits by rememberUpdatedState(exits)
    val permission =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            currentOnEvent(MediaViewerEvent.StoragePermissionResult(granted))
        }
    LaunchedEffect(effects) {
        val snackbars = Snackbars(this, snackbarHostState)
        effects.collect { effect ->
            if (currentExits.follow(effect)) return@collect
            when (effect) {
                is MediaViewerEffect.ShowError -> {
                    snackbars.show(
                        message = errorMessage(resources, effect.error, showErrorDetails),
                        actionLabel = resources.getString(R.string.media_retry),
                        onAction = { currentOnEvent(MediaViewerEvent.Retry) },
                    )
                }

                is MediaViewerEffect.ShareFile -> {
                    context.share(effect, resources.getString(R.string.media_share))?.let { failure ->
                        snackbars.show(resources.getString(failure))
                    }
                }

                is MediaViewerEffect.CopyImage -> {
                    context.copy(effect, resources.getString(R.string.media_copy_label))?.let { message ->
                        snackbars.show(resources.getString(message))
                    }
                }

                MediaViewerEffect.OpenPictureInPicture -> {
                    VideoPipActivity.open(context)
                    currentExits.follow(MediaViewerEffect.Close)
                }

                MediaViewerEffect.CheckStoragePermission -> {
                    currentOnEvent(MediaViewerEvent.StoragePermissionChecked(activity.showsStorageRationale()))
                }

                MediaViewerEffect.RequestStoragePermission -> {
                    permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                }

                MediaViewerEffect.StoragePermissionDenied -> {
                    snackbars.show(
                        message = resources.getString(R.string.media_storage_denied),
                        actionLabel = resources.getString(R.string.media_storage_settings),
                        onAction = { context.openAppSettings() },
                    )
                }

                else -> {
                    effect.snackbarMessage?.let { snackbars.show(resources.getString(it)) }
                }
            }
        }
    }
}

/**
 * Where the viewer's navigation effects lead: [onBack] leaves it, [onShowInChat] opens the conversation at a message,
 * [onForward] the forward sheet above the viewer, [onMakeSticker] the sticker maker in its place.
 */
private class ViewerExits(
    private val onBack: () -> Unit,
    private val onShowInChat: (chatId: Long, messageId: Long) -> Unit,
    private val onForward: (chatId: Long, messageIds: List<Long>) -> Unit,
    private val onMakeSticker: (fileId: Int) -> Unit,
) {
    /** Follows [effect] if it leads somewhere ([MediaViewerEffect.ShowInChat], `Forward`, `Close`); whether it did. */
    fun follow(effect: MediaViewerEffect): Boolean {
        when (effect) {
            is MediaViewerEffect.ShowInChat -> onShowInChat(effect.chatId, effect.messageId)
            is MediaViewerEffect.Forward -> onForward(effect.chatId, listOf(effect.messageId))
            MediaViewerEffect.Close -> onBack()
            is MediaViewerEffect.MakeSticker -> onMakeSticker(effect.fileId)
            else -> return false
        }
        return true
    }
}

/** One snackbar at a time in [scope], the newest replacing the one shown; one with an action stays longer. */
private class Snackbars(
    private val scope: CoroutineScope,
    private val hostState: SnackbarHostState,
) {
    private var shown: Job? = null

    fun show(
        message: String,
        actionLabel: String? = null,
        onAction: () -> Unit = {},
    ) {
        // Cancelling showSnackbar dismisses its snackbar.
        shown?.cancel()
        shown =
            scope.launch {
                val duration = if (actionLabel == null) SnackbarDuration.Short else SnackbarDuration.Long
                val result = hostState.showSnackbar(message, actionLabel, duration = duration)
                if (result == SnackbarResult.ActionPerformed) onAction()
            }
    }
}

/**
 * Hands the file of [effect] to the system's share sheet titled [chooserTitle]; what a snackbar says if that fails,
 * null if it did not.
 */
@StringRes
private fun Context.share(
    effect: MediaViewerEffect.ShareFile,
    chooserTitle: String,
): Int? =
    when (shareTdlibFile(effect.path, effect.mimeType, chooserTitle)) {
        ExternalFileResult.Started -> null
        ExternalFileResult.NoApp -> R.string.media_no_share_app
        ExternalFileResult.Unavailable -> R.string.media_share_failed
    }

/** What a snackbar says for an effect that only shows one; null for the others. */
@get:StringRes
private val MediaViewerEffect.snackbarMessage: Int?
    get() =
        when (this) {
            MediaViewerEffect.PlaybackFailed -> R.string.media_playback_failed
            MediaViewerEffect.ShareFailed -> R.string.media_share_failed
            MediaViewerEffect.SavedToGallery -> R.string.media_saved
            MediaViewerEffect.SaveFailed -> R.string.media_save_failed
            MediaViewerEffect.CopyFailed -> R.string.media_copy_failed
            else -> null
        }

/**
 * Puts the photo of [effect] on the clipboard, labelled [label], as a `content://` URI of the app's `FileProvider`:
 * the clipboard grants apps that paste it read access. What a snackbar says then: that it failed, or below Android 13,
 * where the system shows no confirmation of its own, that it is copied; null otherwise.
 */
@StringRes
private fun Context.copy(
    effect: MediaViewerEffect.CopyImage,
    label: String,
): Int? {
    val uri = tdlibFileUri(effect.path)
    val clipboard = getSystemService(ClipboardManager::class.java)
    if (uri == null || clipboard == null) return R.string.media_copy_failed
    val mimeType = mimeTypeOfFile(effect.path) ?: effect.mimeType
    clipboard.setPrimaryClip(ClipData(label, arrayOf(mimeType), ClipData.Item(uri)))
    return if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) R.string.media_copied else null
}

/** Whether the system wants the reason for the storage permission shown before asking for it again. */
private fun Activity?.showsStorageRationale(): Boolean =
    this != null &&
        ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)

/** Opens the app's page in the system settings, where its permissions are granted. */
private fun Context.openAppSettings() {
    try {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, "package:$packageName".toUri()))
    } catch (_: ActivityNotFoundException) {
        // A device without the page: there is nothing else to open.
    }
}
