@file:Suppress("TooManyFunctions") // One composable per part of the voice chat's screen.

package dev.kyralabs.pingogram.feature.calls.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import dev.kyralabs.pingogram.core.ui.component.Avatar
import dev.kyralabs.pingogram.core.ui.component.DelayedLoadingIndicator
import dev.kyralabs.pingogram.core.ui.component.animateItem
import dev.kyralabs.pingogram.core.ui.component.rememberItemMotion
import dev.kyralabs.pingogram.core.ui.text.errorText
import dev.kyralabs.pingogram.core.ui.text.userContent
import dev.kyralabs.pingogram.core.ui.theme.effectsEnter
import dev.kyralabs.pingogram.core.ui.theme.effectsExit
import dev.kyralabs.pingogram.core.ui.theme.sizes
import dev.kyralabs.pingogram.core.ui.theme.spacing
import dev.kyralabs.pingogram.core.ui.theme.stateCrossfade
import dev.kyralabs.pingogram.feature.calls.CameraFacing
import dev.kyralabs.pingogram.feature.calls.GroupCallEndReason
import dev.kyralabs.pingogram.feature.calls.R
import dev.kyralabs.pingogram.feature.calls.ui.comments.CommentEvent
import dev.kyralabs.pingogram.feature.calls.ui.comments.CommentsToggle
import dev.kyralabs.pingogram.feature.calls.ui.comments.CommentsVisibility
import dev.kyralabs.pingogram.feature.calls.ui.comments.GroupCallCommentsHost
import dev.kyralabs.pingogram.feature.calls.ui.comments.GroupCallCommentsPane
import java.text.NumberFormat
import dev.kyralabs.pingogram.core.ui.R as UiR

/** A live stream's video, which [GroupCallActivity] draws with WebRTC's renderer and previews as a placeholder. */
typealias StreamVideo = @Composable (modifier: Modifier) -> Unit

/** A tonal placeholder for the stream's video in previews and screenshot tests, which cannot draw with OpenGL. */
private val PlaceholderStream: StreamVideo = { modifier ->
    Box(modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest))
}

/**
 * The voice chat's screen (`docs/DESIGN_SYSTEM.md` §6, "Voice chat screen"), in the call screen's style: on
 * `surfaceContainer`, "Back to the app" and the chat's title with where the voice chat is at the top, the participants
 * in the middle (a live stream's video in their place), and the call screen's panel docked at the bottom: Mute (or
 * Raise hand while an administrator keeps the user muted), the audio route, and "Leave" (with "End voice chat" in a
 * menu for those who may).
 */
@Composable
fun GroupCallScreen(
    state: GroupCallUiState,
    onEvent: (GroupCallEvent) -> Unit,
    onMinimize: () -> Unit,
    onRequestMicrophone: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    video: StreamVideo = PlaceholderStream,
    selfVideo: CallVideo = PlaceholderVideo,
    participantVideo: ParticipantVideo = PlaceholderParticipantVideo,
    pictureInPicture: Boolean = false,
    onAddPeople: () -> Unit = {},
    snackbarHostState: SnackbarHostState? = null,
    comments: GroupCallCommentsHost = GroupCallCommentsHost.None,
    onShareLink: (String) -> Unit = {},
) {
    // A Surface, so text and icons take the window's content color.
    Surface(color = MaterialTheme.colorScheme.surfaceContainer, modifier = modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            GroupCallContent(
                state,
                onEvent,
                onMinimize,
                onRequestMicrophone,
                onOpenSettings,
                GroupCallVideos(video, selfVideo, participantVideo),
                pictureInPicture,
                GroupCallExtras(onAddPeople, snackbarHostState, comments, onShareLink),
            )
        }
    }
}

/** "Add people" in a conference call, where its results show, the comments and sharing a conference's link. */
private class GroupCallExtras(
    val onAddPeople: () -> Unit,
    val snackbarHostState: SnackbarHostState?,
    val comments: GroupCallCommentsHost,
    val onShareLink: (String) -> Unit,
)

/** What draws a voice chat's videos: a live stream's, the user's own camera (the self-view) and the others'. */
private class GroupCallVideos(
    val stream: StreamVideo,
    val self: CallVideo,
    val participants: ParticipantVideo,
)

@Composable
@Suppress("LongParameterList") // The screen's state, its events and the activity's callbacks.
private fun BoxScope.GroupCallContent(
    state: GroupCallUiState,
    onEvent: (GroupCallEvent) -> Unit,
    onMinimize: () -> Unit,
    onRequestMicrophone: () -> Unit,
    onOpenSettings: () -> Unit,
    videos: GroupCallVideos,
    pictureInPicture: Boolean,
    extras: GroupCallExtras,
) {
    when (state) {
        GroupCallUiState.Loading -> {
            DelayedLoadingIndicator(Modifier.align(Alignment.Center))
        }

        GroupCallUiState.Closed -> {}

        is GroupCallUiState.NeedsMicrophone -> {
            MicrophoneStep(state, onEvent, onRequestMicrophone, onOpenSettings)
        }

        GroupCallUiState.ConfirmConference -> {
            ConferenceStep(onEvent)
        }

        is GroupCallUiState.Unavailable -> {
            Message(
                title = state.chat.title,
                text =
                    stringResource(
                        if (state.isBusy) R.string.group_call_busy else R.string.group_call_no_voice_chat,
                    ),
            )
        }

        is GroupCallUiState.InCall -> {
            val first = state.video.remote.firstOrNull()
            if (pictureInPicture && state.isStream) {
                videos.stream(Modifier.fillMaxSize())
            } else if (pictureInPicture && first != null) {
                // The pinned video, or the first: the one the grid shows first.
                videos.participants(first.endpointId, first.isScreen, Modifier.fillMaxSize())
            } else if (state.isLiveStory) {
                InLiveStory(state, onEvent, videos, extras)
            } else {
                InGroupCall(state, onEvent, onMinimize, videos, extras)
            }
        }
    }
}

@Composable
private fun InGroupCall(
    state: GroupCallUiState.InCall,
    onEvent: (GroupCallEvent) -> Unit,
    onMinimize: () -> Unit,
    videos: GroupCallVideos,
    extras: GroupCallExtras,
) {
    val spacing = MaterialTheme.spacing
    val visibility by extras.comments.visibility
    // The comments pane (docs/DESIGN_SYSTEM.md §6, "Voice chat comments"): never in a live stream, nor once it ended.
    val commenting = visibility == CommentsVisibility.Shown && !state.isStream && state.hasControls
    Column(Modifier.fillMaxSize()) {
        Header(state, onEvent, onMinimize, visibility, extras.comments.onEvent)
        CallGrowingVisibility(
            visible = state.video.isSharingScreen,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            ScreenSharingPill(
                onStop = { onEvent(GroupCallEvent.ToggleScreenSharing) },
                modifier = Modifier.padding(horizontal = spacing.medium, vertical = spacing.small),
            )
        }
        OwnCamera(state, videos, onEvent)
        // With or without the comments pane: a large layout change, so the two layouts crossfade on the effects springs
        // while the space they take changes on the slow spatial spring (docs/DESIGN_SYSTEM.md §5); at once while power
        // saving holds the call screens still.
        val motion = callMotionScheme()
        AnimatedContent(
            targetState = commenting,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            transitionSpec = {
                (effectsEnter(motion) togetherWith effectsExit(motion))
                    .using(SizeTransform(clip = false) { _, _ -> motion.slowSpatialSpec() })
            },
            label = "voiceChatBody",
        ) { withComments ->
            Column(Modifier.fillMaxSize()) {
                if (withComments) {
                    CommentingBody(state, onEvent, videos, extras)
                } else {
                    CallBody(state, onEvent, videos, extras)
                }
            }
        }
    }
}

/**
 * The participants (or the stream) with the call's controls: docked below them, or, in a window of compact height (a
 * phone in landscape, below `sizes.messageMenuMinWindowHeight`, as the call screen), in a card beside them, so the
 * videos keep the window's height. The controls go when the call ends, shrinking away as they came.
 */
@Composable
private fun ColumnScope.CallBody(
    state: GroupCallUiState.InCall,
    onEvent: (GroupCallEvent) -> Unit,
    videos: GroupCallVideos,
    extras: GroupCallExtras,
) {
    val spacing = MaterialTheme.spacing
    val participants: @Composable (Modifier) -> Unit = { modifier ->
        Box(modifier) {
            if (state.isStream) {
                videos.stream(
                    Modifier
                        .fillMaxSize()
                        .padding(horizontal = spacing.medium, vertical = spacing.small)
                        .clip(MaterialTheme.shapes.large),
                )
            } else {
                Participants(state, videos, onEvent, extras.onAddPeople)
            }
            extras.snackbarHostState?.let { SnackbarHost(it, Modifier.align(Alignment.BottomCenter)) }
        }
    }
    val windowHeight = LocalWindowInfo.current.containerDpSize.height
    if (windowHeight < MaterialTheme.sizes.messageMenuMinWindowHeight) {
        Row(Modifier.weight(1f).fillMaxWidth()) {
            participants(Modifier.weight(1f).fillMaxHeight())
            CallGrowingVisibility(visible = state.hasControls, modifier = Modifier.weight(1f).fillMaxHeight()) {
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing.only(SIDE_CARD_INSETS))
                            .padding(spacing.large),
                    contentAlignment = Alignment.Center,
                ) { Controls(state, onEvent, docked = false) }
            }
        }
    } else {
        participants(Modifier.weight(1f).fillMaxWidth())
        CallGrowingVisibility(visible = state.hasControls, expandFrom = Alignment.Bottom) { Controls(state, onEvent) }
    }
}

/** The window's insets the side card keeps clear of: the end, where the card is, and the bottom. */
private val SIDE_CARD_INSETS = WindowInsetsSides.End + WindowInsetsSides.Bottom

/**
 * The user's own camera above the participants (docs/adr/0024-video-in-voice-chats.md), growing in and shrinking away
 * as the sharing pill above it does; with the others' videos it joins their grid.
 */
@Composable
private fun ColumnScope.OwnCamera(
    state: GroupCallUiState.InCall,
    videos: GroupCallVideos,
    onEvent: (GroupCallEvent) -> Unit,
) {
    val spacing = MaterialTheme.spacing
    val camera = state.video.camera
    val shownCamera = rememberLastNonNull(camera)
    CallGrowingVisibility(
        visible = camera != null && !state.isStream && state.video.remote.isEmpty(),
        modifier = Modifier.align(Alignment.CenterHorizontally),
    ) {
        SelfView(
            mirror = shownCamera == CameraFacing.Front,
            canSwitch = state.video.canSwitchCamera,
            aspectRatio = SELF_VIEW_ASPECT_LANDSCAPE,
            video = videos.self,
            onSwitch = { onEvent(GroupCallEvent.SwitchCamera) },
            modifier =
                Modifier
                    .padding(vertical = spacing.small)
                    .widthIn(max = MaterialTheme.sizes.illustrationMaxSize)
                    .fillMaxWidth(SELF_VIEW_WIDTH),
        )
    }
}

/** [value], or the last one that was not null: what content that is leaving goes on showing. */
@Composable
internal fun <T : Any> rememberLastNonNull(value: T?): T? {
    val last = remember { arrayOfNulls<Any>(1) }
    if (value != null) last[0] = value
    @Suppress("UNCHECKED_CAST") // Only ever set to a T above.
    return value ?: last[0] as T?
}

/** A live story being watched (board 12): its own layout ([LiveStoryCall]). */
@Composable
private fun InLiveStory(
    state: GroupCallUiState.InCall,
    onEvent: (GroupCallEvent) -> Unit,
    videos: GroupCallVideos,
    extras: GroupCallExtras,
) {
    Column(Modifier.fillMaxSize()) {
        LiveStoryCall(
            state = state,
            onEvent = onEvent,
            stream = { modifier -> LiveStoryStream(state, videos, modifier) },
            comments = extras.comments,
            snackbarHost = extras.snackbarHostState?.let { host -> { modifier -> SnackbarHost(host, modifier) } },
        )
    }
}

/**
 * A live story's video: an RTMP live story's stream, else the poster's camera, the first video Telegram sends;
 * nothing until it comes (the header says where the call is).
 */
@Composable
private fun LiveStoryStream(
    state: GroupCallUiState.InCall,
    videos: GroupCallVideos,
    modifier: Modifier,
) {
    val first = state.video.remote.firstOrNull()
    when {
        state.isStream -> videos.stream(modifier)
        first != null -> videos.participants(first.endpointId, first.isScreen, modifier)
        else -> Box(modifier)
    }
}

/**
 * While the comments pane shows: the participants as tiles above the call's controls in a compact row, then the pane,
 * which takes the larger share of the height and ends at the window's bottom with its field (board 9a).
 */
@Composable
private fun ColumnScope.CommentingBody(
    state: GroupCallUiState.InCall,
    onEvent: (GroupCallEvent) -> Unit,
    videos: GroupCallVideos,
    extras: GroupCallExtras,
) {
    Box(Modifier.weight(TILES_WEIGHT).fillMaxWidth()) {
        ParticipantTiles(
            state,
            videos.participants,
            videos.self,
            onEvent,
            ConferenceActions(extras.onAddPeople, extras.onShareLink),
            Modifier.fillMaxSize(),
        )
        extras.snackbarHostState?.let { SnackbarHost(it, Modifier.align(Alignment.BottomCenter)) }
    }
    CompactControls(state, onEvent)
    GroupCallCommentsPane(
        state = extras.comments.state,
        announcement = extras.comments.announcement,
        onEvent = extras.comments.onEvent,
        modifier = Modifier.weight(PANE_WEIGHT).fillMaxWidth(),
    )
}

/**
 * The call's controls in one row above the comments: Mute (or Raise hand), the audio route, the camera and a round
 * "Leave", each in its 48 dp target and named for screen readers, without the labels the docked panel shows.
 */
@Composable
private fun CompactControls(
    state: GroupCallUiState.InCall,
    onEvent: (GroupCallEvent) -> Unit,
) {
    val spacing = MaterialTheme.spacing
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = spacing.large, vertical = spacing.small),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Mute and Raise hand swap as the docked panel's do.
        AnimatedContent(
            targetState = state.canUnmute,
            transitionSpec = stateCrossfade(callMotionScheme()),
            label = "compactMicrophone",
        ) { canUnmute ->
            if (canUnmute) {
                Toggle(
                    checked = state.isMuted,
                    icon = if (state.isMuted) R.drawable.ic_mic_off_filled else UiR.drawable.ic_mic_filled,
                    label = R.string.call_mute,
                ) { onEvent(GroupCallEvent.ToggleMute) }
            } else {
                Toggle(
                    checked = state.isHandRaised,
                    icon = R.drawable.ic_back_hand,
                    label = R.string.group_call_raise_hand,
                ) { onEvent(GroupCallEvent.ToggleHand) }
            }
        }
        RouteButton(state.route, state.routes, labeled = false) { onEvent(GroupCallEvent.SelectRoute(it)) }
        if (state.video.canSend) {
            val on = state.video.camera != null
            Toggle(
                checked = on,
                icon = if (on) R.drawable.ic_videocam_filled else R.drawable.ic_videocam_off_filled,
                label = R.string.call_camera,
            ) { onEvent(GroupCallEvent.ToggleCamera) }
        }
        LeaveButton(canEnd = state.canEnd, isStream = false, onEvent = onEvent, compact = true)
    }
}

/**
 * "Back to the app", the chat's title and where the voice chat is, inside the safe area; "Comments" where the call
 * offers them, and "Share screen" at the end where the user may share (`docs/adr/0026-screen-sharing.md`).
 */
@Composable
private fun Header(
    state: GroupCallUiState.InCall,
    onEvent: (GroupCallEvent) -> Unit,
    onMinimize: () -> Unit,
    comments: CommentsVisibility,
    onCommentEvent: (CommentEvent) -> Unit,
) {
    val spacing = MaterialTheme.spacing
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal),
                ).padding(horizontal = spacing.small, vertical = spacing.small),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            HeaderRow(state, onEvent, onMinimize)
            if (comments != CommentsVisibility.Unavailable && !state.isStream && state.hasControls) {
                CommentsToggle(
                    shown = comments == CommentsVisibility.Shown,
                    onToggle = { onCommentEvent(CommentEvent.ToggleShown) },
                )
            }
        }
        // A conference call's emojis, once Telegram verified its state (docs/adr/0025-conference-calls.md).
        CallGrowingVisibility(visible = state.emojis.isNotEmpty()) {
            KeyEmojis(state.emojis, stringResource(R.string.group_call_key_explanation))
        }
    }
}

/** Back to the app, the title over the status, and screen sharing. */
@Composable
private fun RowScope.HeaderRow(
    state: GroupCallUiState.InCall,
    onEvent: (GroupCallEvent) -> Unit,
    onMinimize: () -> Unit,
) {
    val spacing = MaterialTheme.spacing
    MinimizeButton(onMinimize)
    Column(Modifier.weight(1f).padding(horizontal = spacing.small)) {
        Text(
            text = state.chat.displayTitle(),
            style = MaterialTheme.typography.titleLarge.userContent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() },
        )
        // Screen readers hear the status without the timer, which would be announced every second (board 27).
        val spoken = statusText(state, withDuration = false)
        Text(
            text = statusText(state),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier =
                Modifier.clearAndSetSemantics {
                    liveRegion = LiveRegionMode.Polite
                    contentDescription = spoken
                },
        )
    }
    if (state.hasControls && (state.video.canShareScreen || state.video.isSharingScreen)) {
        ShareScreenButton(
            sharing = state.video.isSharingScreen,
            onToggle = { onEvent(GroupCallEvent.ToggleScreenSharing) },
        )
    }
}

/** The chat's title; "Group call" for a conference call (chat 0), "Voice chat" while the chat is not known. */
@Composable
private fun GroupCallChat.displayTitle(): String =
    when {
        chatId == 0L -> stringResource(R.string.group_call)
        else -> title.ifBlank { stringResource(R.string.voice_chat) }
    }

/**
 * "Connecting…", "Reconnecting…", why it ended, or once connected "12 participants · 4:05" ("12 participants" without
 * [withDuration], or "Connected" while the count is not known).
 */
@Composable
internal fun statusText(
    state: GroupCallUiState.InCall,
    withDuration: Boolean = true,
): String {
    val count =
        state.participantCount?.let {
            pluralStringResource(
                if (state.isStream || state.isLiveStory) {
                    UiR.plurals.voice_chat_bar_watching
                } else {
                    UiR.plurals.voice_chat_bar_participants
                },
                it,
                NumberFormat.getIntegerInstance().format(it),
            )
        }
    return when (val stage = state.stage) {
        GroupCallStage.Joining -> {
            stringResource(R.string.group_call_joining)
        }

        GroupCallStage.Reconnecting -> {
            stringResource(R.string.call_status_reconnecting)
        }

        GroupCallStage.Connected -> {
            listOfNotNull(count, state.duration.takeIf { withDuration })
                .joinToString(" · ")
                .ifEmpty { stringResource(R.string.call_status_connected_spoken) }
        }

        is GroupCallStage.Ended -> {
            endText(stage.reason)
        }
    }
}

@Composable
private fun endText(reason: GroupCallEndReason): String =
    when (reason) {
        GroupCallEndReason.Left -> stringResource(R.string.group_call_left)
        GroupCallEndReason.Ended -> stringResource(R.string.group_call_ended)
        GroupCallEndReason.Disconnected -> stringResource(R.string.call_end_disconnected)
        is GroupCallEndReason.Failed -> errorText(reason.error)
    }

/** The participants: their videos first where any are received, then a keyed list of rows, the user's among them. */
@Composable
private fun Participants(
    state: GroupCallUiState.InCall,
    videos: GroupCallVideos,
    onEvent: (GroupCallEvent) -> Unit,
    onAddPeople: () -> Unit,
) {
    val spacing = MaterialTheme.spacing
    // Rows and videos come, move and go on the theme's item motion, still while power saving holds the call screens
    // still; the videos' bounds do not animate (Q-15).
    val motion = rememberItemMotion(callMotionScheme())
    LazyColumn(
        modifier =
            Modifier.fillMaxSize().windowInsetsPadding(
                WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal),
            ),
        contentPadding = PaddingValues(horizontal = spacing.small, vertical = spacing.small),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (state.video.remote.isNotEmpty()) {
            item(key = "videos", contentType = "videos") {
                VideoGrid(
                    state,
                    videos.participants,
                    videos.self,
                    onEvent,
                    Modifier
                        .animateItem(this, motion, placement = false)
                        .widthIn(max = MaterialTheme.sizes.contentMaxWidth)
                        .padding(horizontal = spacing.small, vertical = spacing.small),
                )
            }
        }
        if (state.canInvite) {
            item(key = "add", contentType = "add") {
                AddPeopleRow(
                    onAddPeople,
                    Modifier.widthIn(max = MaterialTheme.sizes.contentMaxWidth).animateItem(this, motion),
                )
            }
        }
        items(state.participants, key = { it.key }, contentType = { "participant" }) { participant ->
            ParticipantRow(
                participant,
                Modifier.widthIn(max = MaterialTheme.sizes.contentMaxWidth).animateItem(this, motion),
            )
        }
    }
}

/**
 * A participant: their avatar, ringed in `primary` while they speak (the ring fades in the draw phase, at once while
 * power saving holds the call screens still, [LocalStillCallAnimations]), their name and what they are doing, and a
 * symbol of it at the end. Screen readers hear one item.
 */
@Composable
private fun ParticipantRow(
    participant: GroupCallParticipantUi,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val speaking = participant.state == ParticipantState.Speaking
    val ringSpec = if (LocalStillCallAnimations.current) snap() else MaterialTheme.motionScheme.fastEffectsSpec<Float>()
    val ring by animateFloatAsState(if (speaking) 1f else 0f, ringSpec)
    val ringWidth = MaterialTheme.sizes.avatarRing
    val name =
        participant.name.ifBlank { stringResource(R.string.call_someone) }.let {
            if (participant.isCurrentUser) stringResource(R.string.group_call_you, it) else it
        }
    val stateText = stringResource(participant.state.label())
    ListItem(
        modifier = modifier.clearAndSetSemantics { contentDescription = "$name, $stateText" },
        supportingContent = {
            Text(stateText, color = if (speaking) colors.primary else colors.onSurfaceVariant, maxLines = 1)
        },
        leadingContent = {
            Avatar(
                photo = participant.photo,
                name = participant.name,
                id = participant.id,
                size = MaterialTheme.sizes.avatarSmall,
                modifier =
                    Modifier.drawBehind {
                        if (ring > 0f) {
                            drawCircle(
                                color = colors.primary.copy(alpha = ring),
                                radius = size.minDimension / 2 + ringWidth.toPx(),
                                style = Stroke(ringWidth.toPx()),
                            )
                        }
                    },
            )
        },
        trailingContent = {
            Icon(
                painterResource(participant.state.icon()),
                contentDescription = null,
                tint = if (speaking) colors.primary else colors.onSurfaceVariant,
            )
        },
        colors = ListItemDefaults.colors(containerColor = colors.surfaceContainer),
    ) {
        Text(
            name,
            style = MaterialTheme.typography.bodyLarge.userContent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** "Add people": the add-person symbol in a `primaryContainer` circle where the avatars sit; opens the picker. */
@Composable
internal fun AddPeopleRow(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    ListItem(
        onClick = onClick,
        leadingContent = {
            Box(
                Modifier
                    .size(MaterialTheme.sizes.avatarSmall)
                    .background(colors.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(UiR.drawable.ic_person_add),
                    contentDescription = null,
                    tint = colors.onPrimaryContainer,
                )
            }
        },
        colors = ListItemDefaults.colors(containerColor = colors.surfaceContainer),
        modifier = modifier,
    ) {
        Text(stringResource(R.string.group_call_add_people), style = MaterialTheme.typography.bodyLarge)
    }
}

internal fun ParticipantState.label(): Int =
    when (this) {
        ParticipantState.Speaking -> R.string.group_call_speaking
        ParticipantState.Listening -> R.string.group_call_listening
        ParticipantState.Muted -> R.string.group_call_muted
        ParticipantState.HandRaised -> R.string.group_call_hand_raised
    }

@DrawableRes
private fun ParticipantState.icon(): Int =
    when (this) {
        ParticipantState.Speaking, ParticipantState.Listening -> UiR.drawable.ic_mic_filled
        ParticipantState.Muted -> R.drawable.ic_mic_off_filled
        ParticipantState.HandRaised -> R.drawable.ic_back_hand
    }

/** A conference call's link: what joining means, "Not now" and "Join" (`docs/adr/0025-conference-calls.md`). */
@Composable
private fun ConferenceStep(onEvent: (GroupCallEvent) -> Unit) {
    val spacing = MaterialTheme.spacing
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(spacing.large),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(R.string.group_call_confirm_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Spacer(Modifier.height(spacing.medium))
        Text(
            text = stringResource(R.string.group_call_confirm_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = MaterialTheme.sizes.contentMaxWidth),
        )
        Spacer(Modifier.height(spacing.extraLarge))
        Row(
            modifier = Modifier.widthIn(max = MaterialTheme.sizes.contentMaxWidth).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = { onEvent(GroupCallEvent.DeclineConference) }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.call_not_now))
            }
            Button(onClick = { onEvent(GroupCallEvent.JoinConference) }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.group_call_join), style = MaterialTheme.typography.labelLargeEmphasized)
            }
        }
    }
}

/**
 * Before joining without the microphone: why it is needed, "Not now" and "Continue" (Android's request) or "Open
 * settings".
 */
@Composable
private fun MicrophoneStep(
    state: GroupCallUiState.NeedsMicrophone,
    onEvent: (GroupCallEvent) -> Unit,
    onRequestMicrophone: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val spacing = MaterialTheme.spacing
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(spacing.large),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = state.chat.displayTitle(),
            style = MaterialTheme.typography.headlineSmall.userContent,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(spacing.medium))
        Text(
            text = stringResource(R.string.group_call_microphone_rationale),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = MaterialTheme.sizes.contentMaxWidth),
        )
        Spacer(Modifier.height(spacing.extraLarge))
        Row(
            modifier = Modifier.widthIn(max = MaterialTheme.sizes.contentMaxWidth).fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = { onEvent(GroupCallEvent.DismissMicrophone) }, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.call_not_now))
            }
            Button(
                onClick = if (state.canAsk) onRequestMicrophone else onOpenSettings,
                shapes = ButtonDefaults.shapes(),
            ) {
                Text(
                    stringResource(if (state.canAsk) R.string.call_continue else R.string.call_open_settings),
                    style = MaterialTheme.typography.labelLargeEmphasized,
                )
            }
        }
    }
}

/** A short message in the middle of the screen, before it closes. */
@Composable
private fun Message(
    title: String,
    text: String,
) {
    val spacing = MaterialTheme.spacing
    Column(
        modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(spacing.large),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (title.isNotBlank()) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall.userContent,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(spacing.medium))
        }
        Text(
            text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
    }
}

/** The participants' share of the height beside the comments pane's. */
private const val TILES_WEIGHT = 0.4f
private const val PANE_WEIGHT = 0.6f

/** The self-view's share of the window's width (at most `sizes.illustrationMaxSize`), leaving room below it. */
private const val SELF_VIEW_WIDTH = 0.6f
