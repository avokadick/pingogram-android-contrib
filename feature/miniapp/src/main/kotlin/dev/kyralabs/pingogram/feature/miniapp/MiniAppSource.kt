package dev.kyralabs.pingogram.feature.miniapp

/** How a Mini App was opened, which decides how its address is asked for (`docs/adr/0044-mini-apps.md` point 2). */
enum class MiniAppSource {
    /** An inline keyboard button or the bot's menu button: a launch TDLib keeps until it closes (`openWebApp`). */
    Button,

    /** A reply keyboard button or an inline results' button (`getWebAppUrl`). */
    Keyboard,

    /** The bot's main Mini App: "Open app" on its profile, a `?startapp` link (`getMainWebApp`). */
    Main,

    /** A `t.me/bot/app` link to the Mini App it names (`getWebAppLinkUrl`). */
    Link,
}
