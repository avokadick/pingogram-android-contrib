package dev.kyralabs.pingogram.feature.miniapp.web

import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.webkit.ProfileStore
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import dev.kyralabs.pingogram.core.common.ApplicationScope
import dev.kyralabs.pingogram.core.domain.repository.AccountGraphs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * One WebView profile per account (`docs/adr/0044-mini-apps.md` point 7), so accounts never share a bot's cookies or
 * storage: a Mini App opens in the active account's, and an account's is deleted once it leaves the device. Where
 * WebView has no profiles, the one store is cleared each time a Mini App closes instead.
 *
 * Nothing of WebView runs as the process starts (it would load WebView on the main thread at every cold start, push
 * started processes too): [start] only notes the accounts there are. An account that leaves afterwards has its profile
 * deleted then, at logout; one still in use then, or left by an account that went while Pingogram was not running, is
 * deleted when a Mini App next opens ([use]) or closes ([closed]). All on the main thread, as WebView asks.
 */
@Singleton
class MiniAppProfiles internal constructor(
    private val accounts: AccountGraphs,
    private val scope: CoroutineScope,
    private val store: MiniAppProfileStore,
) {
    @Inject
    constructor(
        accounts: AccountGraphs,
        @ApplicationScope scope: CoroutineScope,
    ) : this(accounts, scope, WebViewProfileStore)

    /** The slots whose accounts left while the process ran and whose profiles may still be there. */
    private val left = mutableSetOf<Int>()

    /** Puts [webView] in the active account's profile, before it loads anything, once the left ones are deleted. */
    fun use(webView: WebView) {
        if (store.supported) store.use(webView, profileToUse())
    }

    /** The active account's profile, once the profiles of the slots that left are deleted. */
    internal fun profileToUse(): String {
        deleteLeft()
        return profileName(accounts.activeSlot.value)
    }

    /** A Mini App closed: without profiles, its cookies and storage go; with them, a left one still in use goes. */
    fun closed() {
        if (store.supported) deleteLeft() else store.clear()
    }

    /**
     * Follows the accounts on the device, touching nothing of WebView: the first answer is where they are, and only an
     * account that leaves after it has its profile deleted, then.
     */
    fun start() {
        scope.launch(Dispatchers.Main) {
            var known: Set<Int>? = null
            accounts.accounts.collect { graphs ->
                val slots = graphs.map { it.slot }.toSet()
                val gone = known?.minus(slots).orEmpty()
                known = slots
                if (gone.isNotEmpty()) {
                    left += gone
                    if (store.supported) deleteLeft()
                }
            }
        }
    }

    /**
     * Deletes the profiles of the slots that left, a reused one's too (before its new account's is made), and of slots
     * no account has; one still in use stays to be deleted next time.
     */
    private fun deleteLeft() {
        val names = store.names()
        val doomed = leftProfiles(names) { slot -> slot in left || accounts.repositories(slot) == null }
        left.retainAll { profileName(it) in doomed }
        for (name in doomed) {
            if (store.delete(name)) slotOf(name)?.let { left -= it }
        }
    }
}

/** WebView's profiles, as [MiniAppProfiles] needs them; each call loads WebView. */
internal interface MiniAppProfileStore {
    /** Whether WebView keeps profiles apart (`MULTI_PROFILE`). */
    val supported: Boolean

    fun names(): List<String>

    /** Deletes profile [name]; false while a WebView still uses it. */
    fun delete(name: String): Boolean

    /** Puts [webView] in profile [name], made if it is not there. */
    fun use(
        webView: WebView,
        name: String,
    )

    /** Clears the one store's cookies and storage, without profiles. */
    fun clear()
}

/** [MiniAppProfileStore] on androidx.webkit's `ProfileStore`; each call checks the feature itself, as lint asks. */
internal object WebViewProfileStore : MiniAppProfileStore {
    override val supported: Boolean get() = WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)

    override fun names(): List<String> {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return emptyList()
        return ProfileStore.getInstance().allProfileNames
    }

    override fun delete(name: String): Boolean {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return false
        return try {
            ProfileStore.getInstance().deleteProfile(name)
        } catch (_: IllegalStateException) {
            false
        }
    }

    override fun use(
        webView: WebView,
        name: String,
    ) {
        if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return
        ProfileStore.getInstance().getOrCreateProfile(name)
        WebViewCompat.setProfile(webView, name)
    }

    override fun clear() {
        CookieManager.getInstance().removeAllCookies(null)
        WebStorage.getInstance().deleteAllData()
    }
}

private const val PREFIX = "miniapps-"

/** The profile of the account in [slot]. */
internal fun profileName(slot: Int) = "$PREFIX$slot"

/** The slot of Mini App profile [name]; null for any other profile, or one without a slot. */
private fun slotOf(name: String): Int? = name.takeIf { it.startsWith(PREFIX) }?.removePrefix(PREFIX)?.toIntOrNull()

/**
 * Of the profiles [names], the Mini App profiles to delete: those whose slot [isLeft] says left, and any without a
 * slot.
 */
internal fun leftProfiles(
    names: List<String>,
    isLeft: (slot: Int) -> Boolean,
): List<String> =
    names.filter { name ->
        name.startsWith(PREFIX) && slotOf(name).let { it == null || isLeft(it) }
    }
