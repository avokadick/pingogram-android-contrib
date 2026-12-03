package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.core.domain.model.DeviceLocation
import dev.kyralabs.pingogram.core.domain.model.Location
import dev.kyralabs.pingogram.core.domain.model.LocationAccess
import dev.kyralabs.pingogram.core.testing.FakeDeviceLocationRepository
import dev.kyralabs.pingogram.core.testing.FakeMiniAppConsentRepository
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppEvent
import dev.kyralabs.pingogram.feature.miniapp.bridge.RequestAnswers
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

/**
 * A page asking for the location (`docs/adr/0044-mini-apps.md` point 6): one answer kept per bot, a dismissal asked
 * again only right after a tap, Android's permission only after "Allow", one lookup at a time, only in front, and no
 * location wherever it cannot be given (Robolectric for `org.json`).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class MiniAppLocationTest {
    private val consents = FakeMiniAppConsentRepository()
    private val device = FakeDeviceLocationRepository()
    private val effects = mutableListOf<MiniAppEffect>()
    private val screen = FakeScreen()
    private val clock = TestTimeSource()
    private val taps = MiniAppTaps(clock)

    private fun TestScope.location(scope: CoroutineScope = backgroundScope) =
        MiniAppLocation(BOT, MiniAppAccess(consents, device), scope, screen, taps) { effects += it }

    private fun MiniAppLocation.request() = handle(MiniAppEvent.Location(request = true))

    private fun fix(meters: Float) = DeviceLocation(Location(LATITUDE, LONGITUDE), meters)

    private fun answer(fix: DeviceLocation?) = MiniAppEffect.Answer(RequestAnswers.locationRequested(fix))

    /** Sends a fix close enough to be taken at once. */
    private suspend fun TestScope.found(): DeviceLocation {
        runCurrent()
        device.send(fix(PRECISE))
        runCurrent()
        return fix(PRECISE)
    }

    @Test
    fun `the check says whether the user was asked for this bot, and allowed it`() =
        runTest {
            val location = location()
            location.handle(MiniAppEvent.Location(request = false))
            runCurrent()
            consents.locationAnswers[BOT] = true
            location.handle(MiniAppEvent.Location(request = false))
            runCurrent()

            val checked = listOf(RequestAnswers.locationChecked(null), RequestAnswers.locationChecked(true))
            assertEquals(checked.map { MiniAppEffect.Answer(it) }, effects)
        }

    @Test
    fun `never asked, Allow is kept for the bot, and the page gets one fix`() =
        runTest {
            val location = location()
            location.request()
            runCurrent()
            assertTrue(screen.question)

            location.answered(true)
            val fix = found()

            assertEquals(true, consents.locationAnswers[BOT])
            assertFalse(screen.question)
            assertEquals(listOf(answer(fix)), effects)
            assertEquals(0, device.searching)
        }

    @Test
    fun `a kept answer is not asked again - Allow looks up, Don't allow is no location`() =
        runTest {
            consents.locationAnswers[BOT] = true
            location().request()
            val fix = found()
            consents.locationAnswers[BOT] = false
            location().request()
            runCurrent()

            assertEquals(listOf(answer(fix), answer(null)), effects)
            assertEquals(0, screen.shown)
            assertEquals(1, device.searches)
        }

    @Test
    fun `Don't allow is kept and is no location`() =
        runTest {
            val location = location()
            location.request()
            runCurrent()
            location.answered(false)
            runCurrent()

            assertEquals(false, consents.locationAnswers[BOT])
            assertEquals(listOf(answer(null)), effects)
            assertEquals(0, device.searches)
        }

    @Test
    fun `a dismissal is no location and keeps nothing - asked again only within 10 s of a tap`() =
        runTest {
            val location = location()
            location.request()
            runCurrent()
            location.answered(null)
            runCurrent()
            assertNull(consents.locationAnswers[BOT])

            location.request()
            runCurrent()
            taps.tapped()
            clock += 11.seconds
            location.request()
            runCurrent()
            assertEquals(1, screen.shown)

            taps.tapped()
            clock += 10.seconds
            location.request()
            runCurrent()

            assertEquals(2, screen.shown)
            assertEquals(List(3) { answer(null) }, effects)
        }

    @Test
    fun `while another question shows, the page hears no location and nothing is asked`() =
        runTest {
            screen.other = true

            location().request()
            runCurrent()

            assertEquals(0, screen.shown)
            assertEquals(listOf(answer(null)), effects)
            assertNull(consents.locationAnswers[BOT])
        }

    @Test
    fun `the page opens the settings only within 10 s of a tap, the menu always - a dismissal keeps the answer`() =
        runTest {
            consents.locationAnswers[BOT] = false
            val location = location()
            location.handle(MiniAppEvent.OpenLocationSettings)
            taps.tapped()
            clock += 11.seconds
            location.handle(MiniAppEvent.OpenLocationSettings)
            runCurrent()
            assertEquals(0, screen.shown)

            taps.tapped()
            location.handle(MiniAppEvent.OpenLocationSettings)
            runCurrent()
            location.answered(true)
            runCurrent()
            assertEquals(true, consents.locationAnswers[BOT])

            location.change()
            runCurrent()
            location.answered(null)
            runCurrent()

            assertEquals(2, screen.shown)
            assertEquals(true, consents.locationAnswers[BOT])
            assertTrue(effects.isEmpty())
        }

    @Test
    fun `the menu item shows once the bot asked, now or in an earlier Mini App`() =
        runTest {
            location().handle(MiniAppEvent.Location(request = false))
            runCurrent()
            assertEquals(0, screen.asked)

            location().request()
            runCurrent()
            assertEquals(1, screen.asked)

            consents.locationAnswers[BOT] = false
            location()
            runCurrent()
            assertEquals(2, screen.asked)
        }

    @Test
    fun `Android's permission is asked only after Allow, and refused it is no location`() =
        runTest {
            device.access = LocationAccess.None
            consents.locationAnswers[BOT] = false
            location().request()
            runCurrent()
            assertTrue(screen.permissions.isEmpty())

            consents.locationAnswers[BOT] = true
            val location = location()
            location.request()
            runCurrent()
            assertEquals(listOf(true), screen.permissions)
            location.permissionAnswered()
            runCurrent()

            assertEquals(listOf(true, false), screen.permissions)
            assertEquals(listOf(answer(null), answer(null)), effects)
            assertEquals(0, device.searches)
        }

    @Test
    fun `with only approximate access given, the approximate fix is sent with its accuracy`() =
        runTest {
            device.access = LocationAccess.None
            consents.locationAnswers[BOT] = true
            val location = location()
            location.request()
            runCurrent()

            device.access = LocationAccess.Approximate
            location.permissionAnswered()
            runCurrent()
            device.send(fix(APPROXIMATE))
            advanceTimeBy(SETTLE_MILLIS)
            runCurrent()

            assertEquals(listOf(answer(fix(APPROXIMATE))), effects)
        }

    @Test
    fun `the location turned off is no location, with a snackbar saying so`() =
        runTest {
            consents.locationAnswers[BOT] = true
            device.enabled = false

            location().request()
            runCurrent()

            assertEquals(listOf(NoLocationReason.LocationOff), screen.notices)
            assertEquals(listOf(answer(null)), effects)
            assertEquals(0, device.searches)
        }

    @Test
    fun `no fix in 30 seconds is no location, with a snackbar saying so`() =
        runTest {
            consents.locationAnswers[BOT] = true

            location().request()
            advanceTimeBy(GIVE_UP_MILLIS)
            runCurrent()

            assertEquals(listOf(NoLocationReason.NoFix), screen.notices)
            assertEquals(listOf(answer(null)), effects)
            assertEquals(0, device.searching)
        }

    @Test
    fun `one lookup at a time - a request during one gets the same fix`() =
        runTest {
            consents.locationAnswers[BOT] = true
            val location = location()

            location.request()
            runCurrent()
            location.request()
            val fix = found()

            assertEquals(1, device.searches)
            assertEquals(listOf(answer(fix), answer(fix)), effects)
        }

    @Test
    fun `until stopped, an open question and a lookup run on, as through a rotation`() =
        runTest {
            val location = location()
            location.request()
            advanceTimeBy(GIVE_UP_MILLIS)
            assertTrue(screen.question)

            location.answered(true)
            runCurrent()
            advanceTimeBy(SETTLE_MILLIS / 2)
            val fix = found()

            assertEquals(listOf(answer(fix)), effects)
        }

    @Test
    fun `stopped, the lookup ends and every waiting request hears there is no location`() =
        runTest {
            consents.locationAnswers[BOT] = true
            val location = location()
            location.request()
            location.request()
            runCurrent()
            assertEquals(1, device.searching)

            location.stop()
            runCurrent()

            assertEquals(0, device.searching)
            assertEquals(listOf(answer(null), answer(null)), effects)
        }

    @Test
    fun `stopped, an open question or permission request closes, keeps nothing, and the page hears no location`() =
        runTest {
            val location = location()
            location.request()
            runCurrent()
            location.stop()
            runCurrent()
            assertFalse(screen.question)
            assertNull(consents.locationAnswers[BOT])

            consents.locationAnswers[BOT] = true
            device.access = LocationAccess.None
            location.request()
            runCurrent()
            location.stop()
            runCurrent()

            assertEquals(listOf(true, false), screen.permissions)
            assertEquals(listOf(answer(null), answer(null)), effects)
            assertEquals(0, device.searches)
        }

    @Test
    fun `closing the Mini App stops the lookup`() =
        runTest {
            consents.locationAnswers[BOT] = true
            val miniApp = CoroutineScope(backgroundScope.coroutineContext + Job())
            location(miniApp).request()
            runCurrent()

            miniApp.cancel()
            runCurrent()

            assertEquals(0, device.searching)
        }

    /** The screen, with one question at a time; [other] another question showing. */
    private class FakeScreen : MiniAppLocation.Screen {
        var question = false
        var other = false
        var shown = 0
        var asked = 0
        val permissions = mutableListOf<Boolean>()
        val notices = mutableListOf<NoLocationReason>()

        override fun showQuestion(): Boolean {
            if (question || other) return false
            question = true
            shown++
            return true
        }

        override fun hideQuestion() {
            question = false
        }

        override fun askPermission(asks: Boolean) {
            permissions += asks
        }

        override fun noLocation(reason: NoLocationReason) {
            notices += reason
        }

        override fun asked() {
            asked++
        }
    }

    private companion object {
        const val BOT = 20L
        const val LATITUDE = 52.52
        const val LONGITUDE = 13.405
        const val PRECISE = 20f
        const val APPROXIMATE = 1_500f
        const val SETTLE_MILLIS = 10_000L
        const val GIVE_UP_MILLIS = 30_000L
    }
}
