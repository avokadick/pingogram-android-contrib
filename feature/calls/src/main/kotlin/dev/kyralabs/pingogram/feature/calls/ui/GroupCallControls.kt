package dev.kyralabs.pingogram.feature.calls.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.ZeroCornerSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import dev.kyralabs.pingogram.core.ui.theme.spacing
import dev.kyralabs.pingogram.core.ui.theme.stateCrossfade
import dev.kyralabs.pingogram.feature.calls.R
import dev.kyralabs.pingogram.core.ui.R as UiR

/**
 * The call screen's panel: Mute or Raise hand, the audio route, and Leave. [docked] at the bottom, the window's width
 * with its top corners round; otherwise a card with all four, beside the participants in a window of compact height.
 */
@Composable
internal fun Controls(
    state: GroupCallUiState.InCall,
    onEvent: (GroupCallEvent) -> Unit,
    modifier: Modifier = Modifier,
    docked: Boolean = true,
) {
    val spacing = MaterialTheme.spacing
    val corners = MaterialTheme.shapes.extraLarge
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = if (docked) corners.copy(bottomStart = ZeroCornerSize, bottomEnd = ZeroCornerSize) else corners,
        modifier = if (docked) modifier.fillMaxWidth() else modifier,
    ) {
        Column(
            modifier =
                Modifier
                    .windowInsetsPadding(bottomInsets(docked))
                    .padding(horizontal = spacing.large, vertical = spacing.extraLarge),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            val motion = callMotionScheme()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                if (!state.isStream) {
                    AnimatedContent(
                        targetState = state.canUnmute,
                        transitionSpec = stateCrossfade(motion),
                        label = "microphone",
                    ) { canUnmute ->
                        if (canUnmute) {
                            LabeledButton(stringResource(R.string.call_mute)) {
                                Toggle(
                                    checked = state.isMuted,
                                    icon =
                                        if (state.isMuted) R.drawable.ic_mic_off_filled else UiR.drawable.ic_mic_filled,
                                    label = R.string.call_mute,
                                ) { onEvent(GroupCallEvent.ToggleMute) }
                            }
                        } else {
                            LabeledButton(stringResource(R.string.group_call_raise_hand)) {
                                Toggle(
                                    checked = state.isHandRaised,
                                    icon = R.drawable.ic_back_hand,
                                    label = R.string.group_call_raise_hand,
                                ) { onEvent(GroupCallEvent.ToggleHand) }
                            }
                        }
                    }
                }
                RouteButton(state.route, state.routes) { onEvent(GroupCallEvent.SelectRoute(it)) }
                if (state.video.canSend) CameraButton(on = state.video.camera != null, onEvent = onEvent)
            }
            Spacer(Modifier.height(spacing.extraLarge))
            LeaveButton(canEnd = state.canEnd, isStream = state.isStream, onEvent = onEvent)
        }
    }
}

/** The call screen's Camera toggle over its label (`docs/adr/0024-video-in-voice-chats.md`). */
@Composable
private fun CameraButton(
    on: Boolean,
    onEvent: (GroupCallEvent) -> Unit,
) {
    LabeledButton(stringResource(R.string.call_camera)) {
        Toggle(
            checked = on,
            icon = if (on) R.drawable.ic_videocam_filled else R.drawable.ic_videocam_off_filled,
            label = R.string.call_camera,
        ) { onEvent(GroupCallEvent.ToggleCamera) }
    }
}

/**
 * "Leave": the call screen's red pill. For one who may end the voice chat, it opens a menu with "Leave" and "End voice
 * chat" (in `error`), which asks first.
 */
@Composable
internal fun LeaveButton(
    canEnd: Boolean,
    isStream: Boolean,
    onEvent: (GroupCallEvent) -> Unit,
    compact: Boolean = false,
) {
    var menu by rememberSaveable { mutableStateOf(false) }
    var confirmEnd by rememberSaveable { mutableStateOf(false) }
    Box {
        val onLeave = { if (canEnd) menu = true else onEvent(GroupCallEvent.Leave) }
        if (compact) {
            RoundHangUpButton(
                R.string.group_call_leave,
                onLeave,
            )
        } else {
            HangUpButton(R.string.group_call_leave, onLeave)
        }
        DropdownMenuPopup(expanded = menu && canEnd, onDismissRequest = { menu = false }) {
            DropdownMenuGroup(shapes = MenuDefaults.groupShape(index = 0, count = 1)) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.group_call_leave)) },
                    onClick = {
                        menu = false
                        onEvent(GroupCallEvent.Leave)
                    },
                    shape = MenuDefaults.itemShape(0, 2).shape,
                    leadingIcon = { Icon(painterResource(R.drawable.ic_call_end_filled), contentDescription = null) },
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(if (isStream) R.string.group_call_end_stream else R.string.group_call_end),
                            color = MaterialTheme.colorScheme.error,
                        )
                    },
                    onClick = {
                        menu = false
                        confirmEnd = true
                    },
                    shape = MenuDefaults.itemShape(1, 2).shape,
                )
            }
        }
    }
    if (confirmEnd) {
        EndDialog(isStream, onDismiss = { confirmEnd = false }) { onEvent(GroupCallEvent.EndForEveryone) }
    }
}

/** Asks before ending the voice chat (or live stream) for everyone. */
@Composable
private fun EndDialog(
    isStream: Boolean,
    onDismiss: () -> Unit,
    onEnd: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (isStream) R.string.group_call_end_stream_title else R.string.group_call_end_title,
                ),
            )
        },
        text = { Text(stringResource(R.string.group_call_end_text)) },
        confirmButton = {
            TextButton(
                onClick = {
                    onDismiss()
                    onEnd()
                },
                shapes = ButtonDefaults.shapes(),
            ) { Text(stringResource(R.string.group_call_end_confirm), color = MaterialTheme.colorScheme.error) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(R.string.group_call_cancel))
            }
        },
    )
}
