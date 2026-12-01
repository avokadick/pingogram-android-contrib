package dev.kyralabs.pingogram.push

import android.app.Application
import android.content.Intent
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_MESSAGE
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_NEW_ENDPOINT
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_REGISTRATION_FAILED
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_TEMP_UNAVAILABLE
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_UNREGISTERED
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_BYTES_MESSAGE
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_ENDPOINT
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_ID
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_REASON
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_TOKEN
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_USE_DISTRIBUTOR
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.MAX_ENDPOINT_BYTES
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.MAX_MESSAGE_BYTES
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A distributor's broadcasts read as [DistributorEvent]s, and those that break the protocol as none. */
@RunWith(RobolectricTestRunner::class)
// A plain Application, as for every test but PingogramApplicationTest: Pingogram's own would start the app's work
// for each test, which outlived it and failed a later one.
@Config(application = Application::class)
class DistributorEventTest {
    @Test
    fun `each of the protocol's broadcasts reads as its event`() {
        assertEquals(
            DistributorEvent.NewEndpoint("t", "https://ntfy.sh/up1", id = "7"),
            DistributorEvent.of(intent(ACTION_NEW_ENDPOINT, EXTRA_ENDPOINT to "https://ntfy.sh/up1", EXTRA_ID to "7")),
        )
        assertEquals(
            DistributorEvent.Unregistered("t", useDistributor = "org.example.other"),
            DistributorEvent.of(intent(ACTION_UNREGISTERED, EXTRA_USE_DISTRIBUTOR to "org.example.other")),
        )
        assertEquals(
            DistributorEvent.RegistrationFailed("t", reason = "NETWORK"),
            DistributorEvent.of(intent(ACTION_REGISTRATION_FAILED, EXTRA_REASON to "NETWORK")),
        )
        assertEquals(DistributorEvent.TempUnavailable("t"), DistributorEvent.of(intent(ACTION_TEMP_UNAVAILABLE)))

        val message = DistributorEvent.of(intent(ACTION_MESSAGE).putExtra(EXTRA_BYTES_MESSAGE, byteArrayOf(1, 2)))
        assertArrayEquals(byteArrayOf(1, 2), (message as DistributorEvent.Message).body)
    }

    @Test
    fun `a broadcast without its token, with an empty id or of another action is none`() {
        assertNull(DistributorEvent.of(Intent(ACTION_TEMP_UNAVAILABLE)))
        assertNull(DistributorEvent.of(intent(ACTION_TEMP_UNAVAILABLE, EXTRA_ID to "")))
        assertNull(DistributorEvent.of(intent("org.example.OTHER")))
    }

    @Test
    fun `an endpoint or a message beyond the protocol's limits is none`() {
        val endpoint = "https://ntfy.sh/" + "a".repeat(MAX_ENDPOINT_BYTES)
        assertNull(DistributorEvent.of(intent(ACTION_NEW_ENDPOINT, EXTRA_ENDPOINT to endpoint)))
        assertNull(DistributorEvent.of(intent(ACTION_MESSAGE).putExtra(EXTRA_BYTES_MESSAGE, ByteArray(0))))
        val tooLong = ByteArray(MAX_MESSAGE_BYTES + 1)
        assertNull(DistributorEvent.of(intent(ACTION_MESSAGE).putExtra(EXTRA_BYTES_MESSAGE, tooLong)))
    }

    private fun intent(
        action: String,
        vararg extras: Pair<String, String>,
    ): Intent =
        Intent(action).putExtra(EXTRA_TOKEN, "t").apply { extras.forEach { (name, value) -> putExtra(name, value) } }
}
