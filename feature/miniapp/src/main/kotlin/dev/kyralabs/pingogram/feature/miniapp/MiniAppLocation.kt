package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.core.common.result.Outcome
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
 * - **Requested** (`web_app_request_location`): where never answered for this bot, the user is asked, and "Allow" or
 *   "Don't allow" kept. A dismissal answers this request only; after one, the question shows again in this Mini App
 *   only within 10 seconds of the user's tap in the page ([taps]), so a page cannot show it over and over. Only after
 *   "Allow", Android's permission is asked where Pingogram has none. Then one fix ([oneFix]), sent with its accuracy,
 *   approximate where that is all Android gives.
 * - **Settings** (`web_app_open_location_settings`, and the ⋮ menu's "Location", [change]): the user changes the
 *   answer; from the page only within 10 seconds of the user's tap, otherwise ignored.
 * - **No location** (`available: false`): "Don't allow", Android's refusal, another question showing, [stop], and,
 *   each with a snackbar, the location turned off or no fix in time.
 *
 * One lookup at a time: a request during one gets its answer too. [stop] (the Mini App leaving the front) cancels the
 * lookup, an open question included, and the page still hears no location; nothing searches on.
 */
internal class MiniAppLocation(
    private val botUserId: Long,
    private val access: MiniAppAccess,
    private val scope: CoroutineScope,
    private val screen: Screen,
    private val taps: MiniAppTaps,
    private val onEffect: (MiniAppEffect) -> Unit,
) {
    /** What the screen shows for the location. */
    interface Screen {
        /** Shows the location question; false where another question shows. */
        fun showQuestion(): Boolean

        fun hideQuestion()

        /** Asks Android for the location permissions while [asks]. */
        fun askPermission(asks: Boolean)

        /** The snackbar saying why the page got no location. */
        fun noLocation(reason: NoLocationReason)

        /** The bot asked for the location, now or before: the ⋮ menu's "Location" shows from now on. */
        fun asked()
    }

    private var lookup: Job? = null

    /** The page's requests the running lookup answers. */
    private var waiting = 0

    private var changing: Job? = null

    /** Whether the user dismissed the question in this Mini App. */
    private var dismissed = false

    private var answer: CompletableDeferred<Boolean?>? = null
    private var permission: CompletableDeferred<Unit>? = null

    init {
        scope.launch { if (access.consents.locationAccess(botUserId) != null) screen.asked() }
    }

    /** Handles [event] where it is about the location; false for any other. */
    fun handle(event: MiniAppEvent): Boolean {
        when {
            event is MiniAppEvent.Location && event.request -> request()
            event is MiniAppEvent.Location -> check()
            event == MiniAppEvent.OpenLocationSettings -> if (taps.recent()) change()
            else -> return false
        }
        return true
    }

    /** The user changes the bot's answer (the ⋮ menu's "Location"); a dismissal keeps it. */
    fun change() {
        if (changing != null) return
        changing =
            scope.launch {
                try {
                    askUser()
                } finally {
                    changing = null
                }
            }
    }

    /** The user's answer to the location question: true "Allow", false "Don't allow", null dismissed. */
    fun answered(yes: Boolean?) {
        answer?.complete(yes)
    }

    /** Android answered the permission request. */
    fun permissionAnswered() {
        permission?.complete(Unit)
    }

    /** The Mini App left the front: stops looking and asking, and the page waiting hears there is no location. */
    fun stop() {
        lookup?.cancel()
        changing?.cancel()
    }

    private fun check() {
        scope.launch {
            val answered = access.consents.locationAccess(botUserId)
            onEffect(MiniAppEffect.Answer(RequestAnswers.locationChecked(answered)))
        }
    }

    private fun request() {
        screen.asked()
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
        val allowed =
            access.consents.locationAccess(botUserId)
                ?: if (dismissed && !taps.recent()) null else askUser()
        val device = access.location
        return when {
            allowed != true || !hasPermission() -> null
            !device.isLocationEnabled() -> null.also { screen.noLocation(NoLocationReason.LocationOff) }
            else -> oneFix(device::locate).also { if (it == null) screen.noLocation(NoLocationReason.NoFix) }
        }
    }

    /** The user's answer, kept where given; null where dismissed ([dismissed]), or where another question shows. */
    private suspend fun askUser(): Boolean? {
        if (!screen.showQuestion()) return null
        val asked = CompletableDeferred<Boolean?>().also { answer = it }
        val given =
            try {
                asked.await()
            } finally {
                answer = null
                screen.hideQuestion()
            }
        dismissed = given == null
        given?.let { allowed ->
            val kept = access.consents.setLocationAccess(botUserId, allowed)
            if (kept is Outcome.Failure) onEffect(MiniAppEffect.Failed(kept.error))
        }
        return given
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
