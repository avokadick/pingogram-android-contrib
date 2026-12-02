package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.core.domain.model.DeviceLocation
import dev.kyralabs.pingogram.core.domain.model.LocationAccess
import dev.kyralabs.pingogram.core.domain.repository.DeviceLocationRepository
import dev.kyralabs.pingogram.core.domain.repository.MiniAppConsentRepository
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppEvent
import dev.kyralabs.pingogram.feature.miniapp.bridge.RequestAnswers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import javax.inject.Inject

/** What a Mini App's location comes from: the user's answer per bot ([consents]) and the device's [location]. */
internal class MiniAppAccess
    @Inject
    constructor(
        val consents: MiniAppConsentRepository,
        val location: DeviceLocationRepository,
    )

/** Why a page got no location although the user allowed it, which a snackbar says. */
internal enum class NoLocationReason { LocationOff, NoFix }

/**
 * Bot [botUserId]'s page asking for the location (`docs/adr/0044-mini-apps.md` point 6, owner 2026-12-02):
 *
 * - **Checked** (`web_app_check_location`): whether the user was asked for this bot, and allowed it.
 * - **Requested** (`web_app_request_location`): where the user allowed this bot, Android's permission is asked where
 *   Pingogram has none, then one fix ([oneFix]), sent with its accuracy, approximate where that is all Android gives.
 * - **No location** (`available: false`): no answer from the user for this bot yet, or "Don't allow"; Android's
 *   refusal; [stop]; and, each with a snackbar, the location turned off or no fix in time.
 *
 * One lookup at a time: a request during one gets its answer too. [stop] (the Mini App leaving the front) cancels the
 * lookup, and the page still hears no location; nothing searches on.
 */
internal class MiniAppLocation(
    private val botUserId: Long,
    private val access: MiniAppAccess,
    private val scope: CoroutineScope,
    private val screen: Screen,
    private val onEffect: (MiniAppEffect) -> Unit,
) {
    /** What the screen shows for the location. */
    interface Screen {
        /** Asks Android for the location permissions while [asks]. */
        fun askPermission(asks: Boolean)

        /** The snackbar saying why the page got no location. */
        fun noLocation(reason: NoLocationReason)
    }

    private var lookup: Job? = null

    /** The page's requests the running lookup answers. */
    private var waiting = 0

    private var permission: CompletableDeferred<Unit>? = null

    /** Handles [event] where it is about the location; false for any other. */
    fun handle(event: MiniAppEvent): Boolean {
        if (event !is MiniAppEvent.Location) return false
        if (event.request) request() else check()
        return true
    }

    /** Android answered the permission request. */
    fun permissionAnswered() {
        permission?.complete(Unit)
    }

    /** The Mini App left the front: stops looking, and the page waiting hears there is no location. */
    fun stop() {
        lookup?.cancel()
    }

    private fun check() {
        scope.launch {
            val answered = access.consents.locationAccess(botUserId)
            onEffect(MiniAppEffect.Answer(RequestAnswers.locationChecked(answered)))
        }
    }

    private fun request() {
        waiting++
        if (lookup != null) return
        lookup =
            scope.launch {
                var fix: DeviceLocation? = null
                try {
                    fix = find()
                } finally {
                    lookup = null
                    repeat(waiting) { onEffect(MiniAppEffect.Answer(RequestAnswers.locationRequested(fix))) }
                    waiting = 0
                }
            }
    }

    private suspend fun find(): DeviceLocation? {
        val allowed = access.consents.locationAccess(botUserId)
        val device = access.location
        return when {
            allowed != true || !hasPermission() -> null
            !device.isLocationEnabled() -> null.also { screen.noLocation(NoLocationReason.LocationOff) }
            else -> oneFix(device::locate).also { if (it == null) screen.noLocation(NoLocationReason.NoFix) }
        }
    }

    /** Whether Android lets Pingogram know the location, asking it first where it does not. */
    private suspend fun hasPermission(): Boolean {
        if (access.location.access() != LocationAccess.None) return true
        val asked = CompletableDeferred<Unit>().also { permission = it }
        screen.askPermission(true)
        try {
            asked.await()
        } finally {
            permission = null
            screen.askPermission(false)
        }
        return access.location.access() != LocationAccess.None
    }
}
