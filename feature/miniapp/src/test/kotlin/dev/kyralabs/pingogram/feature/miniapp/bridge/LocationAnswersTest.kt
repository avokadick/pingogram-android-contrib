package dev.kyralabs.pingogram.feature.miniapp.bridge

import dev.kyralabs.pingogram.core.domain.model.DeviceLocation
import dev.kyralabs.pingogram.core.domain.model.Location
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** What a page hears about the location (https://core.telegram.org/api/web-events; Robolectric for `org.json`). */
@RunWith(RobolectricTestRunner::class)
class LocationAnswersTest {
    @Test
    fun `the check says whether the user was asked for this bot and allowed it`() {
        fun checked(answer: Boolean?) = JSONObject(RequestAnswers.locationChecked(answer).json)

        for ((answer, requested, granted) in listOf(
            Triple(null, false, false),
            Triple(false, true, false),
            Triple(true, true, true),
        )) {
            val json = checked(answer)
            assertEquals("location_checked", RequestAnswers.locationChecked(answer).eventType)
            assertTrue(json.getBoolean("available"))
            assertEquals(requested, json.getBoolean("access_requested"))
            assertEquals(granted, json.getBoolean("access_granted"))
        }
    }

    @Test
    fun `a fix goes with its own accuracy, what Android does not measure null`() {
        val answer =
            RequestAnswers.locationRequested(
                DeviceLocation(Location(LATITUDE, LONGITUDE), accuracyMeters = 1500f),
            )
        val json = JSONObject(answer.json)

        assertEquals("location_requested", answer.eventType)
        assertTrue(json.getBoolean("available"))
        assertEquals(LATITUDE, json.getDouble("latitude"), 0.0)
        assertEquals(LONGITUDE, json.getDouble("longitude"), 0.0)
        assertEquals(1500.0, json.getDouble("horizontal_accuracy"), 0.0)
        for (key in listOf("altitude", "course", "speed", "vertical_accuracy", "course_accuracy", "speed_accuracy")) {
            assertTrue(key, json.isNull(key) && json.has(key))
        }
    }

    @Test
    fun `no fix is no location, and nothing else`() {
        assertEquals("""{"available":false}""", RequestAnswers.locationRequested(null).json)
    }

    private companion object {
        const val LATITUDE = 52.52
        const val LONGITUDE = 13.405
    }
}
