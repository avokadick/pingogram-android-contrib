package dev.kyralabs.pingogram.core.domain.model

/**
 * The colors a Mini App gets from the app's theme (td_api.tl `themeParameters`), each as ARGB from a color role
 * (`docs/adr/0044-mini-apps.md` point 4); TDLib takes them without alpha.
 */
data class MiniAppTheme(
    val background: Int,
    val secondaryBackground: Int,
    val headerBackground: Int,
    val bottomBarBackground: Int,
    val sectionBackground: Int,
    val sectionSeparator: Int,
    val text: Int,
    val accentText: Int,
    val sectionHeaderText: Int,
    val subtitleText: Int,
    val destructiveText: Int,
    val hint: Int,
    val link: Int,
    val button: Int,
    val buttonText: Int,
)

/** How a Mini App wants to be shown (td_api.tl `webAppOpenMode`). */
enum class MiniAppMode { Compact, FullSize, FullScreen }

/** What a Mini App is opened with: the app's [theme] and the [mode] it opens in. */
data class MiniAppOptions(
    val theme: MiniAppTheme,
    val mode: MiniAppMode = MiniAppMode.FullSize,
)

/**
 * The address a Mini App loads (td_api.tl `webAppUrl`), with the user's data in its fragment, hence never logged; with
 * [requireSameOrigin], the page's events count only from [url]'s origin.
 */
data class MiniAppUrl(
    val url: String,
    val requireSameOrigin: Boolean,
) {
    override fun toString() = "MiniAppUrl(…, requireSameOrigin=$requireSameOrigin)"
}

/** A Mini App opened from a button or the menu (td_api.tl `webAppInfo`): [launchId] until it closes, and its [url]. */
data class MiniAppLaunch(
    val launchId: Long,
    val url: MiniAppUrl,
)

/** A bot's main Mini App (td_api.tl `mainWebApp`): its [url] and the [mode] the bot asks for. */
data class MainMiniApp(
    val url: MiniAppUrl,
    val mode: MiniAppMode,
)

/**
 * The Mini App a `t.me/bot/app` link names (td_api.tl `foundWebApp`): its [shortName], [title] and [description];
 * whether the bot asks to send the user messages ([requestsWriteAccess]); and whether it may open without asking
 * ([skipConfirmation]).
 */
data class FoundMiniApp(
    val shortName: String,
    val title: String,
    val description: String,
    val requestsWriteAccess: Boolean,
    val skipConfirmation: Boolean,
)

/** What a Mini App asks to do for the user with its bot ([MiniAppRepository.actForUser]). */
enum class MiniAppUserAction {
    /**
     * Whether the bot can already send the user messages (td_api.tl `canBotSendMessages`): a failure where it cannot.
     */
    CheckWriteAccess,

    /** Lets the bot send the user messages (`allowBotToSendMessages`). */
    AllowWriteAccess,

    /** Sends the user's own contact (phone number and name) into the bot's chat, as Telegram's apps do. */
    SharePhone,
}
