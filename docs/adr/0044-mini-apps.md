# 0044 — Mini Apps: bots' web apps in a WebView, behind a switch

Status: **accepted** (owner, 2026-11-29: the scope below, androidx.webkit, the WebView statistics opt-out, Safe
Browsing on) · Date: 2026-11-28 ·
Milestone: v2.7.0, platform (owner decision 2026-11-28, `docs/ROADMAP.md`)

## Context

A Mini App is a bot's own website that Telegram's apps open inside the app, with a JavaScript bridge that lets the page
use the app's buttons, theme and a few account actions. Today Pingogram opens none: the menu button, Mini App buttons in
keyboards and inline results, and the bot profile's "Open app" say in a snackbar that Pingogram cannot open them yet
(`docs/DESIGN_SYSTEM.md`, Bot buttons, Bot keyboard, Composer, Bot profile; `ChatEffect.MiniAppsUnsupported`).

### What TDLib offers (pinned `TdApi`, checked with `javap`; descriptions from `td_api.tl`)

The server builds the page's URL, with the user's data already in its fragment; the client only opens it. Each entry
point has its own function:

| Entry point | TDLib |
|---|---|
| Inline keyboard button (`inlineKeyboardButtonTypeWebApp`), the bot's menu button (`botMenuButton`) | `openWebApp(chat_id, bot_user_id, url, topic_id, reply_to, parameters)` → `webAppInfo(launch_id, url)`; `closeWebApp(launch_id)` when it closes; `updateWebAppMessageSent(launch_id)`: "the Web App needs to be closed". TDLib keeps the launch alive (Telegram's `prolongWebView` every 60 s) until `closeWebApp`. "The Web App can't be opened in secret chats." |
| Reply keyboard button (`keyboardButtonTypeWebApp`), inline results' button (`inlineQueryResultsButtonTypeWebApp`) | `getWebAppUrl(bot_user_id, url, parameters)` → `webAppUrl`; a keyboard button's app may answer once with `sendWebAppData(bot_user_id, button_text, data)` |
| The bot's main Mini App (`userTypeBot.has_main_web_app`, "Open app" on its profile), `t.me/bot?startapp` (`internalLinkTypeMainWebApp`) | `getMainWebApp(chat_id, bot_user_id, start_parameter, parameters)` → `mainWebApp(url, mode)` |
| `t.me/bot/app` links (`internalLinkTypeWebApp`) | `searchWebApp(bot_user_id, short_name)` → `foundWebApp(web_app, request_write_access, skip_confirmation)`, then `getWebAppLinkUrl(chat_id, bot_user_id, short_name, start_parameter, allow_write_access, parameters)` |
| Attachment and side menu (`attachmentMenuBot`) | Telegram offers it "only to major advertisers on the Telegram Ad Platform" (https://core.telegram.org/bots/webapps) |

`webAppOpenParameters(theme, application_name, mode)` carries the client's colors (`themeParameters`, 15 colors) and
the platform name the page sees (`tgWebAppPlatform`); `webAppOpenMode` is compact, full size or full screen.
`webAppUrl.require_same_origin`: "events from the Web App must be accepted only from the same origin as the URL".
Functions behind the page's requests: `sendWebAppCustomRequest` (its own calls to the bot's backend through Telegram),
`canBotSendMessages` and `allowBotToSendMessages` (write access), `checkWebAppFileDownload`,
`getPreparedInlineMessage`, `toggleBotCanManageEmojiStatus` and `setEmojiStatus`, `getInternalLinkType` (Telegram
links the page opens).

What TDLib asks of the client:

- `openWebApp`: "For each bot, a confirmation alert about data sent to the bot must be shown once."
- `internalLinkTypeWebApp` and `internalLinkTypeMainWebApp`: for a bot that can be added to the attachment or side
  menu and is not yet, "show a disclaimer about Mini Apps being third-party applications, ask the user to accept their
  terms of service" first; for the others "a confirmation dialog if needed" (`foundWebApp.skip_confirmation`, ignored
  when the link was hidden behind other text, https://core.telegram.org/api/bots/webapps).
- A bot restricted for the user: "show an error instead of calling the method".
- `botInfo.privacy_policy_url`: "If empty, then the /privacy command must be used if supported by the bot."

### The JavaScript bridge (https://core.telegram.org/api/web-events, https://telegram.org/js/telegram-web-app.js)

- The page calls `window.TelegramWebviewProxy.postEvent(eventType, eventDataJson)` (the SDK looks for exactly that
  name); the client answers with `window.Telegram.WebView.receiveEvent(eventType, eventData)`.
- Events without TDLib: the main, secondary, back and settings buttons; header, background and bottom bar colors;
  expand, full screen, orientation lock, closing confirmation and swipe behavior; haptics; popups; the theme, viewport
  and safe areas. Events with TDLib: close, data, custom methods, write access, the user's phone number (sent as the
  user's contact into the bot's chat, as Telegram's apps do: not `sharePhoneNumber`, which is for contacts' action
  bars), Telegram links, inline query switches, prepared messages, file downloads, emoji status. Device features: the
  QR scanner, clipboard (only for attachment-menu or Telegram-listed bots), location, biometry, device and secure
  storage, motion sensors, home screen shortcuts, sharing to a story. Each unsupported one has a documented failure
  answer (`…_failed { error: "UNSUPPORTED" }`, `home_screen_checked { status: "unsupported" }`,
  `location_checked { available: false }`, `biometry_info_received { available: false }`), as Telegram Desktop sends.
- Payments: `web_app_open_invoice { slug }` (and Telegram links to invoices or Stars purchases) open Telegram's payment
  form; the page waits for `invoice_closed { slug, status }`, status `paid`, `cancelled` ("closed this invoice without
  paying"), `failed` or `pending`. No document says what a client without payments answers.

### Android's WebView

- `addJavascriptInterface` exposes the object "to all of a WebView's frames" with "no mechanism … to verify the origin"
  (https://developer.android.com/privacy-and-security/risks/insecure-webview-native-bridges). androidx.webkit's
  `WebViewCompat.addWebMessageListener(webView, name, allowedOriginRules, listener)` tells the listener each message's
  `sourceOrigin` and `isMainFrame`, and `addDocumentStartJavaScript` can define `TelegramWebviewProxy` before the
  page's scripts run, forwarding to that listener. Both are WebView features to check at run time
  (`WebViewFeature.WEB_MESSAGE_LISTENER`, `DOCUMENT_START_SCRIPT`).
- `WebSettings` defaults: JavaScript and DOM storage off; file access off from API 30; **content access and
  geolocation on**; mixed content never; Safe Browsing on. Geolocation, the file chooser and camera or microphone reach
  the app only through `WebChromeClient` callbacks it may refuse.
- Android System WebView can upload its own usage and crash statistics where the user allowed Google's diagnostics;
  `<meta-data android:name="android.webkit.WebView.MetricsOptOut" android:value="true"/>` in the manifest opts the
  app's WebViews out.
- There is no Compose WebView in AndroidX (Accompanist's is deprecated): it is a platform `WebView` in `AndroidView`.
- androidx.webkit 1.18.0 (2026-10-21) is the latest stable: Apache-2.0, minSdk 24, no network of its own. **Its size
  is not measured** (not downloaded for this record; measured in the first PR, before anything else).

### Telegram's terms

Telegram's API terms for clients (https://core.telegram.org/api/terms) say nothing about Mini Apps, web views or
payments: a client is neither required nor forbidden to offer them. The Mini Apps terms (https://telegram.org/tos/mini-apps)
are between the user and Telegram, and name Mini App developers as separate "Service Providers"; the Bot Developer
Terms (https://telegram.org/tos/bot-developers) bind the bots. What applies to Pingogram is TDLib's per-bot data
notice and disclaimer above, and its own rules: no purchases (`REQUIREMENTS.md` §1.2), nothing acting for the user, and
nothing sent anywhere but Telegram without the user knowing (§5.10, §6.2, `PRIVACY.md`).

### Other open-source clients

Telegram X does not open Mini Apps ("Mini apps are not implemented: their links show as unsupported", its threat
model); Unigram (TDLib, Windows) implements most events, calls `closeWebApp` when the window closes and answers
sensors `UNSUPPORTED`; Telegram Desktop accepts events only from the launch origin when `require_same_origin` is set.
Their behavior informs this record; no code is taken from them.

## Decision

1. **A switch, off by default**: Settings → Chats → "Mini Apps" (`REQUIREMENTS.md` §5.10, a new FR-X), in settings
   search and backed up (`bots.mini_apps`). Off, every entry point keeps today's snackbar, which gains "Settings" to
   turn it on.
2. **Entry points**: the menu button, Mini App buttons in inline keyboards, reply keyboards and inline results, "Open
   app" on a bot's profile (where `has_main_web_app`), and `t.me/bot/app` and `?startapp` links, through
   `LinkRepository` as every link (ADR 0013). Not the attachment and side menus (Telegram's advertisers only): a link
   to a bot that wants to be added there opens after TDLib's disclaimer and is added as TDLib describes, with no menu
   in Pingogram. Not in secret chats (TDLib refuses).
3. **Before the first open of each bot's Mini App, per account**: a dialog (once, kept on the phone with the account's
   local data) saying that it is the bot's own website, made by the bot's developer and not by Telegram or Pingogram;
   which site it loads (the URL's host); that Telegram gives it the user's name, username, photo, language and
   Telegram id; and that what it does with them is the bot's privacy policy (`privacy_policy_url`, or sending
   `/privacy` to the bot), with Telegram's Mini App terms linked. "Cancel" / "Open". A link's confirmation and write
   access share this dialog (a checkbox row "Allow @bot to send me messages", as the login button's dialog).
4. **The screen**: a new `:feature:miniapp` module (in `settings.gradle.kts` and a group of
   `tools/ci/check-shards.json`), a full-window route with a top bar (the bot's name, close, and a menu with "Reload",
   the bot's settings button when it has one, and "Privacy policy"), the page, and the page's main and secondary
   buttons as Material 3 Expressive buttons in a bottom bar. Compact and full-size modes both open as this screen;
   full screen hides the top bar on request. The system back press goes to the page while it shows its back button,
   else asks before closing when the page asked for that, else closes. Closing calls `closeWebApp`. The header and
   background colors a page sets are its data, as a wallpaper's are (ADR 0041), with text colors chosen for contrast;
   `themeParameters` and `theme_changed` come from the app's color roles. The platform name is `android`, which names
   the system, not the client (Pingogram identifies itself to Telegram in `setTdlibParameters`).
5. **The bridge**: `TelegramWebviewProxy` defined by a document-start script and forwarded to a web message listener;
   events accepted only from the main frame, and only from the launch URL's origin when `require_same_origin`. Pages
   only over HTTPS. A WebView without both features does not open Mini Apps (a snackbar asks to update Android System
   WebView). Event parsing is plain Kotlin in the feature, unit-tested against the documented payloads; the ViewModel
   maps events to a `MiniAppRepository` (`core:domain`, TDLib in `core:data`); composables never call TDLib.
6. **What it must not allow**:
   - **Payments**: `web_app_open_invoice` answers `invoice_closed` with `cancelled` and a snackbar that Pingogram does
     not offer payments; invoice and Stars links the page opens are refused the same way (§1.2).
   - **Files**: no file or content access in the WebView; a page's file input opens Android's Photo Picker where it
     takes only photos or videos, otherwise the document picker (no permission; a file extension in its `accept`, which
     neither filters by, lets the user pick any file), and only the files the user picks reach it. No save dialog. File
     downloads (`checkWebAppFileDownload`) come later.
   - **Location** (owner, 2026-12-02): the WebView's geolocation off; `web_app_request_location` asks the user in
     Pingogram's dialog, "Allow" or "Don't allow", and both answers are kept per bot and account beside the first-open
     consent (gone at logout), so `location_checked` reports `access_requested` and `access_granted` as they are. A
     dismissal answers no location and keeps nothing; after one, the dialog shows again in that Mini App only for a
     request within 10 s of a tap in the page, otherwise the page hears `available: false` at once. Once the bot has
     asked, the Mini App's ⋮ menu has "Location" to change the answer; `web_app_open_location_settings` opens the same
     choice only within 10 s of a tap in the page, and is ignored otherwise. Only after "Allow", Android's two location
     permissions are asked together as sharing a location asks (ADR 0006, no new permission); refused, the page hears
     `available: false`, and with approximate access only, the approximate fix is sent. One fix through
     `DeviceLocationRepository.locate()`: the first within 50 m, else the best within 10 s; none within 30 s, or the
     location turned off, answers `available: false` with a snackbar saying why. The fix's own horizontal accuracy goes
     with it. One lookup at a time per Mini App (a request during one gets its result), only while the Mini App is in
     front: closing it or leaving the app cancels the lookup or the open question, and the page still hears
     `available: false`; a configuration change (rotation, dark mode, resize) cancels nothing. Never continuous, never
     in the background. Camera and microphone requests from the page are refused; the QR scanner popup answers closed.
   - **Clipboard**: reading always answers empty (Pingogram's bots are not on Telegram's list).
   - **Links**: Telegram links go through `getInternalLinkType` with the Mini App kept open; other links open in the
     browser only after the user tapped in the page, `https` and `http` only.
   - **Acting for the user**: the phone number, write access and a prepared message each wait for the user's tap in
     Pingogram's own dialog or sheet, and an inline query switch only fills a composer; a page cannot send a message
     by itself except the keyboard button's one answer, which Telegram shows as a service message. Write access is the one exception
     (owner, 2026-12-01): where `canBotSendMessages` says the bot can already message the user, the page hears
     "allowed" without a dialog, as nothing changes; where the bot cannot, or the check fails, the user is asked.
   - **An inline query switch** (`web_app_switch_inline_query`; owner, 2026-12-02): where the bot has inline mode
     (`userTypeBot.is_inline`), the Mini App closes and "@bot query" goes into a composer, never sent, for the user
     to edit, clear or send: that of the chat it was opened from where the page names no chat types; otherwise, or
     where it was not opened from a chat (the bot's profile, a link, its main Mini App), that of the chat the user
     picks in the switch-inline button's picker, of the kinds the page names. The bridge has no answer for this event:
     a page learns of inline mode from `tgWebAppBotInline`, and telegram-web-app.js throws before sending it without.
     So for a bot without inline mode the page hears nothing; a snackbar says so once a Mini App, the Mini App stays
     open, nothing is inserted, and the page's further switches are ignored.
   - **A prepared message** (`web_app_send_prepared_message`; owner, 2026-12-02): `getPreparedInlineMessage` gives
     the bot's inline result and the chat types it may go to, not the message it becomes, which the bot writes when
     `sendInlineQueryResultMessage` sends it. So the sheet above the Mini App previews the inline result in the inline
     results' own tile, only shown, and names the bot ("via Pizza Bot") rather than drawing a bubble; the user picks
     one chat of those types in the share sheet's list and taps "Send". One sheet at a time; how it ended answers the
     page: sent, `prepared_message_sent`; dismissed, `prepared_message_failed` with `USER_DECLINED`; a failed read or
     send, Telegram's error text (`MESSAGE_SEND_FAILED` without one) and the error's snackbar on the Mini App; a
     result Pingogram cannot show yet, the sheet closes at once with nothing sent, `MESSAGE_SEND_FAILED`, and a
     snackbar says Pingogram can't show this message yet, so the user knows why nothing happened.
   - Biometry, device and secure storage, motion sensors, home screen shortcuts, emoji status and sharing to a story
     answer unsupported until each gets its own decision.
7. **Accounts and storage**: one WebView profile per account (`WebViewFeature.MULTI_PROFILE`), so accounts never share
   a bot's cookies or storage; where profiles are missing, a Mini App's cookies and storage are cleared when it
   closes. Logging out deletes the account's profile; one still in use then, or left by an account that went while
   Pingogram was not running, is deleted when a Mini App next opens or closes, before a new account in the same slot
   gets one. Nothing of WebView runs as the process starts (smoothness audit 2026-12, P1: profiles were first
   checked at every start, loading WebView on the main thread in every process).
8. **Privacy**: `PRIVACY.md` and `REQUIREMENTS.md` §6.2 gain that a Mini App, when the user opens one, is the bot's
   website: it loads from the bot's servers and whatever they load, gets the profile data Telegram passes, and sees
   what the user types into it; Pingogram sends it nothing else and sees nothing of it. The WebView's statistics are
   opted out in the manifest (`android.webkit.WebView.MetricsOptOut`). **Safe Browsing stays on** (WebView's
   default): where the phone has Play services, Android checks the addresses a Mini App loads against Google's list by
   sending short hash prefixes of them to Google; without Play services it is inactive. `PRIVACY.md` says so.
9. **Order of work**, after UnifiedPush (ADR 0043), each PR under the size limit: (1) androidx.webkit in the version
   catalog, its size measured (merged by the owner); (2) the switch, the repository and the bridge's parser with its
   tests; (3) the screen with the buttons, theme, viewport, popups, haptics and links; (4) the entry points and the
   first-open dialog; (5) data, custom methods, write access, the phone number, inline switches and prepared messages;
   (6) location and the file picker. The manifest's statistics opt-out is its own PR, merged by the owner.

## Consequences

- Mini Apps bring third-party web content into Pingogram for the first time; the switch, the per-bot dialog and the
  privacy texts make it the user's choice, bot by bot.
- A platform `WebView` inside `AndroidView` is an exception to "Compose only": there is no Compose WebView. Everything
  around it is Compose and Material 3 Expressive.
- No effect on start-up: the WebView loads only when a Mini App opens or closes, or an account that used one logs out
  (its first load costs Android a few hundred milliseconds); `MiniAppProfilesTest` pins that starting touches none of
  it. The APK grows by androidx.webkit only.
- `docs/ARCHITECTURE.md` (bots), `docs/DESIGN_SYSTEM.md` (the Mini App screen and the rows that say "not yet"),
  `REQUIREMENTS.md`, `PRIVACY.md` and `CHANGELOG.md` change with the PRs that build it.

## Sources

- TDLib `td_api.tl`: https://github.com/tdlib/td/blob/master/td/generate/scheme/td_api.tl (functions checked in the
  pinned `TdApi` with `javap`)
- Telegram, Mini Apps for clients: https://core.telegram.org/api/bots/webapps ; events: https://core.telegram.org/api/web-events ;
  for bots: https://core.telegram.org/bots/webapps ; the SDK: https://telegram.org/js/telegram-web-app.js
- Telegram's terms: https://core.telegram.org/api/terms , https://telegram.org/tos/mini-apps ,
  https://telegram.org/tos/bot-developers
- Android: https://developer.android.com/privacy-and-security/risks/insecure-webview-native-bridges ,
  https://developer.android.com/reference/androidx/webkit/WebViewCompat ,
  https://developer.android.com/reference/android/webkit/WebSettings ,
  https://developer.android.com/develop/ui/views/layout/webapps/managing-webview ,
  https://developer.android.com/jetpack/androidx/releases/webkit
- Telegram X's threat model: https://github.com/TGX-Android/Telegram-X/blob/main/.oss-scanner/threat_model.md ;
  Unigram: https://github.com/TelegramMessenger/Unigram ; Telegram Desktop: https://github.com/telegramdesktop/tdesktop
