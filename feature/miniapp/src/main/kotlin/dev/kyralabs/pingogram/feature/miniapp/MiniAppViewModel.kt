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
 * asked for once the screen gives the app's colors, after asking the user the first time for this bot and account
 * ([MiniAppAsking], `docs/adr/0044-mini-apps.md` point 3), and only an HTTPS page shows. A launch from a button
 * ([MiniAppSource.Button]) is closed with `closeWebApp` however the screen ends: closed by the user, after the page
 * sent its message, or left (the view model cleared), on [applicationScope] so that leaving does not cancel it. What
 * the page posts and the user presses change the screen around it ([after], [afterBack]) and answer the page. How the
 * sheet of a prepared message ended comes through [savedState], the destination's, where the app leaves it (none in
 * tests that do not need it).
 */
@HiltViewModel
class MiniAppViewModel internal constructor(
    private val route: MiniAppRoute,
    private val repository: MiniAppRepository,
    private val links: LinkRepository,
    private val access: MiniAppAccess,
    bots: MiniAppBots,
    private val applicationScope: CoroutineScope,
    savedState: SavedStateHandle? = null,
) : ViewModel() {
    @Inject
    internal constructor(
        savedStateHandle: SavedStateHandle,
        repository: MiniAppRepository,
        links: LinkRepository,
        access: MiniAppAccess,
        bots: MiniAppBots,
        @ApplicationScope applicationScope: CoroutineScope,
    ) : this(
        savedStateHandle.toRoute<MiniAppRoute>(),
        repository,
        links,
        access,
        bots,
        applicationScope,
        savedStateHandle,
    )

    private val source =
        checkNotNull(MiniAppSource.entries.firstOrNull { it.name == route.source }) { "No source ${route.source}" }

    private val asking = MiniAppAsking(route, source, repository, access.consents, bots)

    /** Whether the user agreed in this screen, and let the bot write to them ([allowsWriteAccess]). */
    private var agreed = false
    private var allowsWriteAccess = false

    /** The bot's name, the screen's title. */
    val title: String = route.botName

    private val mutableUiState = MutableStateFlow(MiniAppUiState())
    val uiState: StateFlow<MiniAppUiState> = mutableUiState.asStateFlow()

    private val effectChannel = Channel<MiniAppEffect>(Channel.BUFFERED)
    val effects: Flow<MiniAppEffect> = effectChannel.receiveAsFlow()

    /** The one question the screen shows, for [requests] and [location]. */
    private val questions = MiniAppQuestions { question -> mutableUiState.update { it.copy(question = question) } }

    /** Data and custom methods; after [effectChannel], whose reference it keeps. */
    private val requests =
        MiniAppRequests(route, repository, viewModelScope, effectChannel::trySend, ::close, questions)

    /** The user's taps in the page, for what the page may do only right after one. */
    private val taps = MiniAppTaps()

    /** The page's location; after [effectChannel] too. */
    private val location =
        MiniAppLocationScreen(questions, mutableUiState) { effectChannel.trySend(it) }.let { screen ->
            MiniAppLocation(route.botUserId, access, viewModelScope, screen, taps) { effectChannel.trySend(it) }
        }

    /** The page's inline query switch, which ends the launch as the Mini App leaves; after [effectChannel] too. */
    private val inlineSwitch =
        MiniAppInlineSwitch(route, bots, viewModelScope, { effectChannel.trySend(it) }) { switch ->
            endLaunch()
            effectChannel.trySend(switch)
        }

    /** The page's prepared messages, whose sheet leaves how it ended in [savedState]; after [effectChannel] too. */
    private val preparedMessages = MiniAppPreparedMessages(route) { effectChannel.trySend(it) }

    private var theme: MiniAppTheme? = null
    private var launchId: Long? = null
    private var loading: Job? = null

    init {
        viewModelScope.launch { repository.messageSent.collect { if (it == launchId) close() } }
        savedState?.let { saved -> viewModelScope.launch { preparedMessages.takeResults(saved) } }
    }

    fun onEvent(event: MiniAppScreenEvent) {
        when (event) {
            is MiniAppScreenEvent.Start -> {
                if (theme == null) load(event.theme)
            }

            is MiniAppScreenEvent.Agree -> {
                agree(event.allowWriteAccess)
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
                when {
                    link != null -> openTelegramLink(link.pathFull)

                    requests.handle(event.event) ||
                        inlineSwitch.handle(event.event) ||
                        preparedMessages.handle(event.event) ||
                        location.handle(event.event) -> Unit

                    else -> apply(uiState.value.chrome.after(event.event))
                }
            }

            is MiniAppScreenEvent.Press -> {
                apply(uiState.value.chrome.afterPress(event.button))
            }

            is MiniAppScreenEvent.Answer -> {
                requests.answer(event.yes == true)
                location.answered(event.yes)
            }

            is MiniAppScreenEvent.ForLocation -> {
                location.on(event, taps)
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
                val options = MiniAppOptions(theme)
                val consent = if (agreed) Outcome.Success(null) else asking.consent(options)
                val asked = (consent as? Outcome.Success)?.value
                val page =
                    when {
                        consent is Outcome.Failure -> {
                            MiniAppPage.Failed(consent.error)
                        }

                        asked != null -> {
                            MiniAppPage.Asking(asked)
                        }

                        else -> {
                            // A link's bot for the attachment menu is added first; a failure opens nothing.
                            val added = asking.addToMenu(allowsWriteAccess)
                            if (added is Outcome.Failure) MiniAppPage.Failed(added.error) else address(options).toPage()
                        }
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
                    repository.linkUrl(chatId, botUserId, shortName, options, startParameter, allowsWriteAccess)
                }
            }
        }

    /** The page Telegram's answer leads to; an address that is not HTTPS ends its launch instead (ADR 0044 point 5). */
    private fun Outcome<MiniAppUrl>.toPage(): MiniAppPage =
        when {
            this is Outcome.Failure -> MiniAppPage.Failed(error)
            this is Outcome.Success && value.url.startsWith(HTTPS, ignoreCase = true) -> MiniAppPage.Shown(value)
            else -> MiniAppPage.Insecure.also { endLaunch() }
        }

    /** The user agreed to open the Mini App: kept for the bot and account (asked again if not saved), then it opens. */
    private fun agree(allowWriteAccess: Boolean) {
        if (uiState.value.page !is MiniAppPage.Asking) return
        agreed = true
        allowsWriteAccess = allowWriteAccess
        viewModelScope.launch { access.consents.confirm(route.botUserId) }
        theme?.let(::load)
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
