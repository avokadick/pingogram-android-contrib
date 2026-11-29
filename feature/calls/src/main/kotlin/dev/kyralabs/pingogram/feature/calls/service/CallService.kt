package dev.kyralabs.pingogram.feature.calls.service

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.kyralabs.pingogram.feature.calls.ActiveCall
import dev.kyralabs.pingogram.feature.calls.ActiveGroupCall
import dev.kyralabs.pingogram.feature.calls.AudioRouteType
import dev.kyralabs.pingogram.feature.calls.CallForeground
import dev.kyralabs.pingogram.feature.calls.CallManager
import dev.kyralabs.pingogram.feature.calls.CallPhase
import dev.kyralabs.pingogram.feature.calls.GroupCallManager
import dev.kyralabs.pingogram.feature.calls.engine.RemoteVideo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

/**
 * Keeps the app running while the user's call rings or goes on, or the user is in a voice chat
 * (`docs/adr/0018-calls-and-telecom.md`, `docs/adr/0023-group-voice-chats-and-live-streams.md`): a foreground
 * service of type `phoneCall`, `microphone` too once the user talks and `camera` while the camera sends, in a call or a
 * voice chat (`docs/adr/0019-video-and-group-calls-scope.md`, `docs/adr/0024-video-in-voice-chats.md`), and
 * `mediaProjection` while the user shares the screen (`docs/adr/0026-screen-sharing.md`), whose notification is the
 * call's ([CallNotifications], same id). It stops when the call ends.
 *
 * While the call's sound comes from the earpiece and no video shows, it holds a proximity wake lock: the screen turns
 * off at the ear, so the cheek touches nothing, and on again away from it.
 */
@AndroidEntryPoint
class CallService : Service() {
    @Inject lateinit var callManager: CallManager

    @Inject lateinit var groupCallManager: GroupCallManager

    @Inject lateinit var notifications: CallNotifications

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var proximity: PowerManager.WakeLock? = null
    private var microphone = false
    private var camera = false
    private var screen = false

    /** Whether it has entered the foreground: Android wants that before anything else, stopping included. */
    private var foreground = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        scope.launch {
            callManager.call
                .map { it?.wantsProximity() == true }
                .distinctUntilChanged()
                .collect(::setProximity)
        }
        scope.launch {
            // Over once neither a call nor a voice chat goes on.
            combine(callManager.call, groupCallManager.call) { call, group ->
                (call == null || call.phase is CallPhase.Ended) && group.isOver()
            }.first { it }
            stop()
        }
        // The camera's type comes and goes with the camera: startForeground again with the types it needs. Before
        // onStartCommand, whose startForeground has the type already, only noted.
        scope.launch {
            cameraSends(callManager.call, groupCallManager.call).collect { on ->
                camera = on
                if (foreground) promote()
            }
        }
    }

    override fun onStartCommand(
        intent: Intent?,
        flags: Int,
        startId: Int,
    ): Int {
        microphone = microphone || intent?.getBooleanExtra(EXTRA_MICROPHONE, false) == true
        if (intent?.hasExtra(EXTRA_SCREEN) == true) screen = intent.getBooleanExtra(EXTRA_SCREEN, false)
        // At once, before looking anything up: a service started for the foreground that stops or waits first is a
        // crash on Android 12+.
        if (!foreground) runInForeground(notifications.immediate())
        scope.launch { promote() }
        return START_NOT_STICKY
    }

    /**
     * Runs in the foreground with the call's notification and the types the call needs now, or stops once there is no
     * call. The notification needs the caller's avatar, which TDLib usually has at once; until it is built, or if it
     * cannot be, the first one stays.
     */
    private suspend fun promote() {
        val call = callManager.call.value?.takeIf { it.phase !is CallPhase.Ended }
        val group = groupCallManager.call.value?.takeIf { !it.isOver() }
        if (call == null && group == null) {
            stop()
            return
        }
        val notification =
            withTimeoutOrNull(BUILD_TIMEOUT) {
                if (call != null) notifications.build(call) else group?.let { notifications.build(it) }
            } ?: return
        runInForeground(notification)
    }

    private fun runInForeground(notification: Notification) {
        foreground = true
        try {
            ServiceCompat.startForeground(this, CallNotifications.ID, notification, types())
            // types() includes mediaProjection from Android 10 on: before, there are no types to wait for.
            ScreenCaptureForeground.running.value = screen && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        } catch (
            @Suppress("TooGenericExceptionCaught") e: RuntimeException, // The platform's refusals, by version.
        ) {
            Log.w(TAG, "Could not run in the foreground: ${e.javaClass.simpleName}")
        }
    }

    /**
     * `phoneCall` always; `microphone` once the user talks and `camera` while the camera sends, each with its
     * permission granted (Android asks for both); `mediaProjection` while the user shares the screen. Types start with
     * Android 10, `microphone` and `camera` with Android 11; before 10 `ServiceCompat` passes none.
     */
    private fun types(): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return 0
        var types = ServiceInfo.FOREGROUND_SERVICE_TYPE_PHONE_CALL
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (microphone && granted(Manifest.permission.RECORD_AUDIO)) {
                types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            }
            if (camera && granted(Manifest.permission.CAMERA)) {
                types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
            }
        }
        // After the user's consent only: Android 14+ refuses the type without it.
        if (screen) types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        return types
    }

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    // Acquired and released by separate calls: when the call's audio reaches or leaves the earpiece, and at the end
    // (stop, onDestroy); a call has no set length, so no timeout.
    @SuppressLint("WakelockTimeout", "Wakelock")
    private fun setProximity(on: Boolean) {
        val power = getSystemService(PowerManager::class.java)
        if (on && power.isWakeLockLevelSupported(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK)) {
            proximity = proximity ?: power.newWakeLock(PowerManager.PROXIMITY_SCREEN_OFF_WAKE_LOCK, WAKE_LOCK_TAG)
            proximity?.takeUnless { it.isHeld }?.acquire()
        } else {
            proximity?.takeIf { it.isHeld }?.release(PowerManager.RELEASE_FLAG_WAIT_FOR_NO_PROXIMITY)
        }
    }

    private fun stop() {
        // Started for the foreground, it must have entered it before it stops.
        if (!foreground) runInForeground(notifications.immediate())
        setProximity(false)
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        ScreenCaptureForeground.running.value = false
        setProximity(false)
        scope.cancel()
        super.onDestroy()
    }

    private companion object {
        const val TAG = "CallService"
        const val WAKE_LOCK_TAG = "pingogram:call-proximity"
        const val EXTRA_MICROPHONE = "microphone"
        const val EXTRA_SCREEN = "screen"
        val BUILD_TIMEOUT = 3.seconds

        /** How long sharing waits for the service to run as `mediaProjection`. */
        val SCREEN_TIMEOUT = 3.seconds
    }

    /** [CallForeground] by this service. */
    @Singleton
    class Starter
        @Inject
        internal constructor(
            @param:ApplicationContext private val context: Context,
        ) : CallForeground {
            override fun start(withMicrophone: Boolean) {
                val intent = Intent(context, CallService::class.java).putExtra(EXTRA_MICROPHONE, withMicrophone)
                try {
                    ContextCompat.startForegroundService(context, intent)
                } catch (e: IllegalStateException) {
                    // Android 12+ refuses foreground services started from the background (an incoming call while
                    // the app sleeps): the call's notification, which has a full-screen intent, still rings.
                    Log.w(TAG, "Could not start the call service: ${e.javaClass.simpleName}")
                }
            }

            override suspend fun setScreenCapture(on: Boolean): Boolean {
                val running = ScreenCaptureForeground.running
                // Before Android 10 there are no types: the capture needs none.
                if (running.value == on || Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return true
                val reached =
                    try {
                        val intent = Intent(context, CallService::class.java).putExtra(EXTRA_SCREEN, on)
                        ContextCompat.startForegroundService(context, intent)
                        true
                    } catch (e: IllegalStateException) {
                        Log.w(TAG, "Could not reach the call service: ${e.javaClass.simpleName}")
                        false
                    }
                return reached && withTimeoutOrNull(SCREEN_TIMEOUT) { running.first { it == on } } != null
            }
        }
}

/** Whether the call service runs as `mediaProjection` now, which a screen's capture waits for. */
internal object ScreenCaptureForeground {
    val running = MutableStateFlow(false)
}

/**
 * At the ear: the call is under way, its sound comes from the earpiece (or not yet anywhere), and no video shows, which
 * is watched, not held to the ear.
 */
private fun ActiveCall.wantsProximity(): Boolean {
    if (video.camera != null || video.remote != RemoteVideo.Off) return false
    val talking =
        phase == CallPhase.Connecting || phase == CallPhase.Connected || phase == CallPhase.Reconnecting ||
            (isOutgoing && (phase is CallPhase.Ringing || phase == CallPhase.Requesting))
    val route = audio.route?.type
    return talking && (route == null || route == AudioRouteType.Earpiece)
}

/**
 * Whether the camera sends now, in a call or a voice chat, from the first value on: an outgoing video call has it on
 * before the service starts, and the service needs the `camera` type from the start.
 */
internal fun cameraSends(
    call: Flow<ActiveCall?>,
    group: Flow<ActiveGroupCall?>,
): Flow<Boolean> =
    combine(call, group) { oneToOne, voiceChat ->
        oneToOne?.video?.camera != null || voiceChat?.video?.camera != null
    }.distinctUntilChanged()
