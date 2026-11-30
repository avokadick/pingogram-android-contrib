package dev.kyralabs.pingogram.feature.miniapp

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.kyralabs.pingogram.core.common.ApplicationScope
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.LinkTarget
import dev.kyralabs.pingogram.core.domain.model.MiniAppOptions
import dev.kyralabs.pingogram.core.domain.model.MiniAppTheme
import dev.kyralabs.pingogram.core.domain.model.MiniAppUrl
import dev.kyralabs.pingogram.core.domain.repository.LinkRepository
import dev.kyralabs.pingogram.core.domain.repository.MiniAppRepository
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.feature.miniapp.bridge.MiniAppEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * A bot's Mini App (`REQUIREMENTS.md` FR-X30, `docs/adr/0044-mini-apps.md`), opened as [route] says: the address is
 * asked for once the screen gives the app's colors, and only an HTTPS page shows. A launch from a button
 * ([MiniAppSource.Button]) is closed with `closeWebApp` however the screen ends: closed by the user, after the page
 * sent its message, or left (the view model cleared), on [applicationScope] so that leaving does not cancel it. What
 * the page posts and the user presses change the screen around it ([after], [afterBack]) and answer the page.
 */
@HiltViewModel
class MiniAppViewModel internal constructor(
    private val route: MiniAppRoute,
    private val repository: MiniAppRepository,
    private val links: LinkRepository,
    private val applicationScope: CoroutineScope,
) : ViewModel() {
    @Inject
    internal constructor(
        savedStateHandle: SavedStateHandle,
        repository: MiniAppRepository,
        links: LinkRepository,
        @ApplicationScope applicationScope: CoroutineScope,
    ) : this(savedStateHandle.toRoute<MiniAppRoute>(), repository, links, applicationScope)

    private val source =
        checkNotNull(MiniAppSource.entries.firstOrNull { it.name == route.source }) { "No source ${route.source}" }

    /** The bot's name, the screen's title. */
    val title: String = route.botName

    private val mutableUiState = MutableStateFlow(MiniAppUiState())
    val uiState: StateFlow<MiniAppUiState> = mutableUiState.asStateFlow()

    private val effectChannel = Channel<MiniAppEffect>(Channel.BUFFERED)
    val effects: Flow<MiniAppEffect> = effectChannel.receiveAsFlow()

    private var theme: MiniAppTheme? = null
    private var launchId: Long? = null
    private var loading: Job? = null

    init {
        viewModelScope.launch { repository.messageSent.collect { if (it == launchId) close() } }
    }

    fun onEvent(event: MiniAppScreenEvent) {
        when (event) {
            is MiniAppScreenEvent.Start -> {
                if (theme == null) load(event.theme)
            }

            MiniAppScreenEvent.Retry -> {
                theme?.takeIf { uiState.value.page.canRetry }?.let(::load)
            }

            MiniAppScreenEvent.Close -> {
                apply(uiState.value.chrome.afterCloseRequest())
            }

            MiniAppScreenEvent.ConfirmClose -> {
                close()
            }

            MiniAppScreenEvent.Back -> {
                apply(uiState.value.chrome.afterBack())
            }

            is MiniAppScreenEvent.Page -> {
                val link = event.event as? MiniAppEvent.OpenTelegramLink
                if (link != null) openTelegramLink(link.pathFull) else apply(uiState.value.chrome.after(event.event))
            }

            is MiniAppScreenEvent.Press -> {
                apply(uiState.value.chrome.afterPress(event.button))
            }

            is MiniAppScreenEvent.PopupClosed -> {
                apply(uiState.value.chrome.afterPopupClosed(event.buttonId))
            }
        }
    }

    private fun apply(update: PageUpdate) {
        mutableUiState.update { it.copy(chrome = update.chrome) }
        update.effects.forEach(effectChannel::trySend)
        if (update.closes) close()
    }

    /**
     * A Telegram link the page opened (`https://t.me` + [path]) is resolved with [LinkRepository.resolve], which only
     * reads: a target the app opens goes above the Mini App; anything else, invoices and Stars purchases included, is
     * a snackbar (ADR 0044 point 6).
     */
    private fun openTelegramLink(path: String) {
        if (!path.startsWith("/")) return
        viewModelScope.launch {
            val target = (links.resolve(TELEGRAM + path) as? Outcome.Success)?.value
            val effect =
                when (target) {
                    null, is LinkTarget.Unsupported, is LinkTarget.NotFound -> MiniAppEffect.LinkUnavailable
                    else -> MiniAppEffect.OpenTarget(target)
                }
            effectChannel.trySend(effect)
        }
    }

    private fun load(theme: MiniAppTheme) {
        this.theme = theme
        loading?.cancel()
        mutableUiState.update { it.copy(page = MiniAppPage.Loading) }
        loading =
            viewModelScope.launch {
                val page =
                    when (val address = address(MiniAppOptions(theme))) {
                        is Outcome.Success -> page(address.value)
                        is Outcome.Failure -> MiniAppPage.Failed(address.error)
                    }
                mutableUiState.update { it.copy(page = page) }
            }
    }

    private suspend fun address(options: MiniAppOptions): Outcome<MiniAppUrl> =
        when (source) {
            MiniAppSource.Button -> {
                when (val launch = repository.open(route.chatId, route.botUserId, route.url, options)) {
                    is Outcome.Success -> Outcome.Success(launch.value.url).also { launchId = launch.value.launchId }
                    is Outcome.Failure -> launch
                }
            }

            MiniAppSource.Keyboard -> {
                repository.url(route.botUserId, route.url, options)
            }

            MiniAppSource.Main -> {
                when (val main = repository.mainApp(route.chatId, route.botUserId, options, route.startParameter)) {
                    is Outcome.Success -> Outcome.Success(main.value.url)
                    is Outcome.Failure -> main
                }
            }

            MiniAppSource.Link -> {
                with(route) {
                    repository.linkUrl(chatId, botUserId, shortName, options, startParameter, allowWriteAccess)
                }
            }
        }

    /** The page at [url]; an address that is not HTTPS ends its launch instead (ADR 0044 point 5). */
    private fun page(url: MiniAppUrl): MiniAppPage {
        if (url.url.startsWith(HTTPS, ignoreCase = true)) return MiniAppPage.Shown(url)
        endLaunch()
        return MiniAppPage.Insecure
    }

    private fun close() {
        endLaunch()
        effectChannel.trySend(MiniAppEffect.Close)
    }

    private fun endLaunch() {
        val id = launchId ?: return
        launchId = null
        applicationScope.launch { repository.close(id) }
    }

    override fun onCleared() = endLaunch()
}

private val MiniAppPage.canRetry get() = this is MiniAppPage.Failed || this == MiniAppPage.Insecure

private const val HTTPS = "https://"

/** Where `web_app_open_tg_link`'s `path_full` leads. */
private const val TELEGRAM = "https://t.me"
