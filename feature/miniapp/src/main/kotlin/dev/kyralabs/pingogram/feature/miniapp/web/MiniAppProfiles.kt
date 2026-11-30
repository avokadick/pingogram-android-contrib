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
 */
@Singleton
class MiniAppProfiles
    @Inject
    constructor(
        private val accounts: AccountGraphs,
        @ApplicationScope private val scope: CoroutineScope,
    ) {
        /** Puts [webView] in the active account's profile, before it loads anything. */
        fun use(webView: WebView) {
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return
            val name = profileName(accounts.activeSlot.value)
            ProfileStore.getInstance().getOrCreateProfile(name)
            WebViewCompat.setProfile(webView, name)
        }

        /** A Mini App closed: without profiles, its cookies and storage go. */
        fun closed() {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return
            CookieManager.getInstance().removeAllCookies(null)
            WebStorage.getInstance().deleteAllData()
        }

        /** Deletes the profile of each account that leaves the device, from now on (WebView's calls: main thread). */
        fun start() {
            scope.launch(Dispatchers.Main) {
                accounts.accounts.collect { graphs -> deleteLeft(graphs.map { it.slot }.toSet()) }
            }
        }

        private fun deleteLeft(slots: Set<Int>) {
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return
            val store = ProfileStore.getInstance()
            for (name in leftProfiles(store.allProfileNames, slots)) {
                try {
                    store.deleteProfile(name)
                } catch (_: IllegalStateException) {
                    // In use by a WebView still open: deleted at the next change, or the next start.
                }
            }
        }
    }

private const val PREFIX = "miniapps-"

/** The profile of the account in [slot]. */
internal fun profileName(slot: Int) = "$PREFIX$slot"

/** Of the profiles [names], the Mini App profiles of accounts not among [slots]. */
internal fun leftProfiles(
    names: List<String>,
    slots: Set<Int>,
): List<String> = names.filter { it.startsWith(PREFIX) && it.removePrefix(PREFIX).toIntOrNull() !in slots }
