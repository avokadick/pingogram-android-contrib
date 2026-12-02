package dev.kyralabs.pingogram

import android.app.Application
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The gms flavor does not declare Android Auto (owner, 2026-12-02). Google Play's review of an app that declares it
 * asks for two accounts its reviewers can sign in to, which a Telegram client cannot give (docs/ANDROID_AUTO.md).
 * Declaring it again is the owner's decision; foss declares no Google name at all (`GoogleFreeManifestTest`).
 */
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class AndroidAutoManifestTest {
    @Test
    fun `the app does not declare Android Auto`() {
        val application = mergedManifest().elements("application").single()
        val auto =
            application.elements("meta-data").filter {
                it.androidAttribute("name") == "com.google.android.gms.car.application"
            }
        assertEquals(emptyList<Any>(), auto)
    }
}
