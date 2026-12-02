package dev.kyralabs.pingogram.feature.miniapp

import dev.kyralabs.pingogram.core.domain.model.DeviceLocation
import dev.kyralabs.pingogram.core.domain.model.Location
import dev.kyralabs.pingogram.core.testing.FakeDeviceLocationRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** One fix for a Mini App (ADR 0044 point 6): within 50 m at once, else the best in 10 s, else the first until 30 s. */
@OptIn(ExperimentalCoroutinesApi::class)
class MiniAppLocationFixTest {
    private val device = FakeDeviceLocationRepository()

    private fun fix(meters: Float?) = DeviceLocation(Location(LATITUDE, LONGITUDE), meters)

    private fun TestScope.lookUp() = async { oneFix(device::locate) }

    /** Sends a fix of [meters] after [seconds] more. */
    private suspend fun TestScope.after(
        seconds: Long,
        meters: Float?,
    ) {
        advanceTimeBy(seconds * MILLIS)
        runCurrent()
        device.send(fix(meters))
        runCurrent()
    }

    @Test
    fun `a fix within 50 meters is taken at once, and the search stops`() =
        runTest {
            val found = lookUp()
            runCurrent()

            after(seconds = 2, meters = 30f)

            assertEquals(fix(30f), found.await())
            assertEquals(2 * MILLIS, currentTime)
            assertEquals(0, device.searching)
        }

    @Test
    fun `without one, the most accurate found within 10 seconds`() =
        runTest {
            val found = lookUp()
            runCurrent()
            after(seconds = 1, meters = 300f)
            after(seconds = 2, meters = 120f)
            after(seconds = 2, meters = null)
            after(seconds = 2, meters = 500f)

            assertEquals(fix(120f), found.await())
            assertEquals(10 * MILLIS, currentTime)
            assertEquals(0, device.searching)
        }

    @Test
    fun `with nothing in 10 seconds, the first fix that comes until 30`() =
        runTest {
            val found = lookUp()
            runCurrent()

            after(seconds = 20, meters = 900f)

            assertEquals(fix(900f), found.await())
            assertEquals(0, device.searching)
        }

    @Test
    fun `none in 30 seconds is no fix, and the search stops`() =
        runTest {
            val found = lookUp()

            assertNull(found.await())
            assertEquals(30 * MILLIS, currentTime)
            assertEquals(0, device.searching)
        }

    @Test
    fun `no provider is no fix at once`() =
        runTest {
            device.hasProvider = false

            assertNull(lookUp().await())
            assertEquals(0L, currentTime)
        }

    @Test
    fun `cancelling the lookup stops the search`() =
        runTest {
            val found = lookUp()
            runCurrent()
            assertEquals(1, device.searching)

            found.cancel()
            runCurrent()

            assertEquals(0, device.searching)
        }

    private companion object {
        const val LATITUDE = 52.52
        const val LONGITUDE = 13.405
        const val MILLIS = 1_000L
    }
}
