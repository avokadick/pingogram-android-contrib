package dev.kyralabs.pingogram

import android.app.Application
import android.content.ComponentName
import dev.kyralabs.pingogram.push.RaiseToForegroundService
import dev.kyralabs.pingogram.push.UnifiedPushProtocol
import dev.kyralabs.pingogram.push.UnifiedPushReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * The foss flavor's "Push through UnifiedPush" in the merged manifest (`docs/adr/0043-unifiedpush-for-foss.md`): the
 * distributor apps it looks for, and the receiver and raise service the protocol needs exported, with no permission.
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class UnifiedPushManifestTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun `looks for the distributor apps' register receivers`() {
        val queried = mergedManifest().elements("queries").flatMap { it.elements("action") }

        assertTrue(queried.any { it.androidAttribute("name") == UnifiedPushProtocol.ACTION_REGISTER })
    }

    @Test
    fun `the receiver is exported for exactly the distributor's broadcasts`() {
        val receiver =
            context.packageManager.getReceiverInfo(ComponentName(context, UnifiedPushReceiver::class.java), 0)
        val declared =
            mergedManifest().elements("receiver").single {
                it.androidAttribute("name").endsWith(".UnifiedPushReceiver")
            }

        assertTrue(receiver.exported)
        assertEquals(null, receiver.permission)
        assertEquals(
            listOf(
                UnifiedPushProtocol.ACTION_NEW_ENDPOINT,
                UnifiedPushProtocol.ACTION_MESSAGE,
                UnifiedPushProtocol.ACTION_UNREGISTERED,
                UnifiedPushProtocol.ACTION_REGISTRATION_FAILED,
                UnifiedPushProtocol.ACTION_TEMP_UNAVAILABLE,
            ),
            declared.elements("action").map { it.androidAttribute("name") },
        )
    }

    @Test
    fun `the raise service is exported for the distributor to bind, and is no foreground service`() {
        val service =
            context.packageManager.getServiceInfo(ComponentName(context, RaiseToForegroundService::class.java), 0)
        val declared =
            mergedManifest().elements("service").single {
                it.androidAttribute("name").endsWith(".RaiseToForegroundService")
            }

        assertTrue(service.exported)
        assertEquals(null, service.permission)
        assertEquals(0, service.foregroundServiceType)
        assertEquals(
            listOf("org.unifiedpush.android.connector.RAISE_TO_FOREGROUND"),
            declared.elements("action").map { it.androidAttribute("name") },
        )
    }
}
