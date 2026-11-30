package dev.kyralabs.pingogram.push

import android.app.PendingIntent
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_MESSAGE_ACK
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_REGISTER
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_ID
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_PI
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_TOKEN
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** [AndroidDistributorChannel]'s broadcasts on Robolectric, before Android 14, where a registration carries `pi`. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AndroidDistributorChannelTest {
    private val application = RuntimeEnvironment.getApplication()
    private val channel = AndroidDistributorChannel(application)

    @Test
    fun `a registration goes to the distributor only and identifies Pingogram with an immutable PendingIntent`() {
        channel.send("io.heckel.ntfy", ACTION_REGISTER, mapOf(EXTRA_TOKEN to "token"), identify = true)

        val intent = shadowOf(application).broadcastIntents.single()
        assertEquals(ACTION_REGISTER, intent.action)
        assertEquals("io.heckel.ntfy", intent.`package`)
        assertEquals("token", intent.getStringExtra(EXTRA_TOKEN))
        assertTrue(requireNotNull(intent.getParcelableExtra(EXTRA_PI, PendingIntent::class.java)).isImmutable)
    }

    @Test
    fun `an acknowledgement carries no identity`() {
        channel.send("io.heckel.ntfy", ACTION_MESSAGE_ACK, mapOf(EXTRA_TOKEN to "t", EXTRA_ID to "1"), identify = false)

        val intent = shadowOf(application).broadcastIntents.single()
        assertEquals("1", intent.getStringExtra(EXTRA_ID))
        assertFalse(intent.hasExtra(EXTRA_PI))
    }
}
