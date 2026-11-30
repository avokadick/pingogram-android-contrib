package dev.kyralabs.pingogram.feature.miniapp.web

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Each account's WebView profile, and which go once their account left the device. */
class MiniAppProfilesTest {
    @Test
    fun `only the Mini App profiles of accounts no longer on the device are deleted`() {
        val names = listOf("Default", profileName(0), profileName(1), profileName(3), "miniapps-x")

        assertEquals(listOf("miniapps-1", "miniapps-x"), leftProfiles(names, slots = setOf(0, 3)))
    }
}
