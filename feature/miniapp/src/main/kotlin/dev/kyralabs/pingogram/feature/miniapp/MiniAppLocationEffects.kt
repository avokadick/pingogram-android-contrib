package dev.kyralabs.pingogram.feature.miniapp

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

/**
 * [onLeave] each time the screen stops, unless [isChangingConfigurations]: a rotation, dark mode or a resize recreates
 * the activity, but the Mini App stays open, so what it waits for goes on (`docs/adr/0044-mini-apps.md` point 6).
 */
@Composable
internal fun MiniAppLeaveEffect(
    isChangingConfigurations: () -> Boolean,
    onLeave: () -> Unit,
) {
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { if (!isChangingConfigurations()) onLeave() }
}

/**
 * Asks Android for both location permissions, as sharing a location does, so the user may pick an approximate one,
 * once while [asks], also across a configuration change; [onAnswered] once Android answered, whatever it said.
 */
@Composable
internal fun MiniAppLocationPermission(
    asks: Boolean,
    onAnswered: () -> Unit,
) {
    val answered by rememberUpdatedState(onAnswered)
    var launched by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(RequestMultiplePermissions()) { answered() }
    LaunchedEffect(asks) {
        if (asks && !launched) launcher.launch(LOCATION_PERMISSIONS)
        launched = asks
    }
}

private val LOCATION_PERMISSIONS =
    arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
