package dev.kyralabs.pingogram.feature.miniapp.web

import android.webkit.WebView
import dev.kyralabs.pingogram.core.domain.repository.AccountGraph
import dev.kyralabs.pingogram.core.domain.repository.AccountRepositories
import dev.kyralabs.pingogram.core.testing.FakeAccountGraphs
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.lang.reflect.Proxy

/**
 * Each account's WebView profile, and which go once their account left the device, without loading WebView as the
 * process starts (`docs/adr/0044-mini-apps.md` point 7; smoothness audit 2026-12, P1).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MiniAppProfilesTest {
    private val store = RecordingStore()
    private val accounts = FakeAccountGraphs(accounts(0, 1))

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.started() =
        MiniAppProfiles(accounts, backgroundScope, store).apply {
            start()
            runCurrent()
        }

    @Test
    fun `nothing of WebView runs as the process starts, the accounts there are included`() =
        runTest {
            store.names += listOf(profileName(0), profileName(1), profileName(5))
            started()

            accounts.accountList.value = accounts(0, 1)
            runCurrent()

            assertEquals(emptyList<String>(), store.calls)
        }

    @Test
    fun `an account that leaves has its profile deleted then`() =
        runTest {
            store.names += listOf(profileName(0), profileName(1))
            started()

            accounts.accountList.value = accounts(0)
            runCurrent()

            assertEquals(listOf(profileName(1)), store.deleted)
        }

    @Test
    fun `a profile in use as its account left goes when a Mini App next opens, before a new account in its slot`() =
        runTest {
            store.names += listOf(profileName(0), profileName(1))
            store.busy += profileName(1)
            val profiles = started()
            accounts.accountList.value = accounts(0)
            runCurrent()
            assertTrue(store.deleted.isEmpty())

            store.busy.clear()
            accounts.accountList.value = accounts(0, 1)
            accounts.active.value = 1
            runCurrent()

            assertEquals(profileName(1), profiles.profileToUse())
            assertEquals(listOf(profileName(1)), store.deleted)
        }

    @Test
    fun `profiles of accounts that left while Pingogram was not running go when a Mini App opens`() =
        runTest {
            store.names += listOf("Default", profileName(0), profileName(2), "miniapps-x")
            val profiles = MiniAppProfiles(accounts, backgroundScope, store)

            assertEquals(profileName(0), profiles.profileToUse())
            assertEquals(listOf(profileName(2), "miniapps-x"), store.deleted)
        }

    @Test
    fun `without profiles, closing clears the one store`() =
        runTest {
            store.isSupported = false
            val profiles = started()

            profiles.closed()

            assertEquals(listOf("supported", "clear"), store.calls)
        }

    @Test
    fun `only Mini App profiles of slots that left, or without a slot, are deleted`() {
        val names = listOf("Default", profileName(0), profileName(1), profileName(3), "miniapps-x")

        assertEquals(listOf("miniapps-1", "miniapps-x"), leftProfiles(names) { it == 1 })
    }

    /** The accounts in [slots], whose repositories are never used. */
    private fun accounts(vararg slots: Int) = slots.map { AccountGraph(it, UNUSED_REPOSITORIES) }.toImmutableList()

    /** WebView's profiles in memory: [calls] records every call, [busy] ones are in use and are not deleted. */
    private class RecordingStore : MiniAppProfileStore {
        var isSupported = true
        val names = mutableListOf<String>()
        val busy = mutableSetOf<String>()
        val deleted = mutableListOf<String>()
        val calls = mutableListOf<String>()

        override val supported: Boolean get() = isSupported.also { calls += "supported" }

        override fun names(): List<String> = names.toList().also { calls += "names" }

        override fun delete(name: String): Boolean {
            calls += "delete $name"
            if (name in busy) return false
            names -= name
            deleted += name
            return true
        }

        override fun use(
            webView: WebView,
            name: String,
        ) {
            calls += "use $name"
        }

        override fun clear() {
            calls += "clear"
        }
    }

    private companion object {
        val UNUSED_REPOSITORIES =
            Proxy.newProxyInstance(
                AccountRepositories::class.java.classLoader,
                arrayOf(AccountRepositories::class.java),
            ) { self, method, args ->
                when (method.name) {
                    "equals" -> self === args?.firstOrNull()
                    "hashCode" -> System.identityHashCode(self)
                    "toString" -> "AccountRepositories"
                    else -> error("Not used: ${method.name}")
                }
            } as AccountRepositories
    }
}
