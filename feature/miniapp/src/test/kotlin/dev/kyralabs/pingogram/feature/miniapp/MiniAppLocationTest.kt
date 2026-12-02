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
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/**
 * A page asking for the location (`docs/adr/0044-mini-apps.md` point 6): decided by the user's answer for the bot,
 * Android's permission only after "Allow", one lookup at a time, only in front, and no location wherever it cannot be
 * given (Robolectric for `org.json`).
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class MiniAppLocationTest {
    private val consents = FakeMiniAppConsentRepository()
    private val device = FakeDeviceLocationRepository()
    private val effects = mutableListOf<MiniAppEffect>()
    private val screen = FakeScreen()

    private fun TestScope.location(scope: CoroutineScope = backgroundScope) =
        MiniAppLocation(BOT, MiniAppAccess(consents, device), scope, screen) { effects += it }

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
    fun `the answer kept for the bot decides - Allow looks up one fix, Don't allow is no location`() =
        runTest {
            consents.locationAnswers[BOT] = true
            location().request()
            val fix = found()
            consents.locationAnswers[BOT] = false
            location().request()
            runCurrent()

            assertEquals(listOf(answer(fix), answer(null)), effects)
            assertEquals(1, device.searches)
            assertEquals(0, device.searching)
        }

    @Test
    fun `with no answer for the bot yet, the page hears no location and nothing is looked up`() =
        runTest {
            location().request()
            runCurrent()

            assertEquals(listOf(answer(null)), effects)
            assertEquals(0, device.searches)
            assertTrue(screen.permissions.isEmpty())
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
    fun `until stopped, a lookup and a permission request run on, as through a rotation`() =
        runTest {
            consents.locationAnswers[BOT] = true
            device.access = LocationAccess.None
            val location = location()
            location.request()
            advanceTimeBy(GIVE_UP_MILLIS)
            assertEquals(listOf(true), screen.permissions)

            device.access = LocationAccess.Precise
            location.permissionAnswered()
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
    fun `stopped, Android's permission request closes, and the page hears there is no location`() =
        runTest {
            consents.locationAnswers[BOT] = true
            device.access = LocationAccess.None
            val location = location()
            location.request()
            runCurrent()

            location.stop()
            runCurrent()

            assertEquals(listOf(true, false), screen.permissions)
            assertEquals(listOf(answer(null)), effects)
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

    private class FakeScreen : MiniAppLocation.Screen {
        val permissions = mutableListOf<Boolean>()
        val notices = mutableListOf<NoLocationReason>()

        override fun askPermission(asks: Boolean) {
            permissions += asks
        }

        override fun noLocation(reason: NoLocationReason) {
            notices += reason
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
