# 0045. Theme and wallpaper as one look

- Status: proposed (owner decisions 2026-11-29, `REQUIREMENTS.md` FR-X28)
- Builds on `docs/adr/0016-color-themes.md` (the color themes) and `docs/adr/0041-chat-colors-from-the-wallpaper.md`
  (a conversation's colors from its wallpaper).

## Context

Today the app has two sources of color that never meet. The color theme (ADR 0016) colors every screen: either the
phone's wallpaper colors (Android 12+) or one of 13 generated themes. A conversation with a wallpaper takes its own
scheme from that wallpaper's seed (ADR 0041), so the chat list and settings stay blue while the chats behind them are
warm. The owner asked, after v2.4.0, for one look: the app taking its colors from the chat wallpaper too.

What is already there: the Kotlin port of Material Color Utilities (MCU) in `core:ui`, which builds a `SchemeContent`
scheme from any seed at every contrast level, on every Android version; the seed of each photo wallpaper, computed
once and kept by background id (`WallpaperSeedRepository`); a fill's seed taken from its colors; the account's
wallpaper for light and for dark theme (`updateDefaultBackground(for_dark_theme)`, `docs/TDLIB.md` "Backgrounds").

## Decision

1. **A third choice on the Theme page.** Settings → Appearance → Theme offers "Chat wallpaper colors" beside the
   wallpaper colors and "Basic colors". Today's "Wallpaper colors" is renamed "Phone wallpaper colors" (Android 12+
   only, as now). The three exclude each other. Choosing chat wallpaper colors is the switch §5.10 asks for: nothing
   changes until the user picks it, and picking a basic color or phone wallpaper colors turns it off. The choice is
   stored in the appearance settings as a color source (basic, phone wallpaper, chat wallpaper). The existing dynamic
   color flag reads as phone wallpaper, so nothing changes for people who upgrade. The source goes into backups with
   the other appearance settings, and settings search finds "Chat wallpaper colors".
2. **The active account's wallpaper for the current mode.** In light theme the seed is the account's light wallpaper,
   in dark theme its dark one: a photo's kept seed (ADR 0041 §4), a fill's colors. A chat's own wallpaper still colors
   that chat alone, as now. A conversation whose wallpaper is the account's draws the app's scheme as it is, so the
   chat and the screens around it are the same colors.
3. **The scheme of ADR 0041.** The same `SchemeContent` palettes (spec 2021), with containers at the standard tones (30
   in dark, 90 in light), so a seed gives one scheme everywhere. All three contrast levels on every Android version,
   because the port computes them (phone wallpaper colors before Android 14 can't). AMOLED applies on top, as to every
   scheme. Contrast still follows the system on Android 14+.
4. **A fallback when there is no seed.** A pattern (drawn in the theme's colors), no wallpaper, a photo whose seed is
   not computed yet, or no signed-in account: the app shows the last basic color picked (Pingogram by default), as
   phone wallpaper colors fall back today. When the seed arrives, the colors cross-fade (`animateColorScheme`).
5. **One account at a time.** The colors follow the active account. Switching accounts cross-fades to the other
   account's wallpaper colors.
6. **No cost at start.** The seed in effect for light and for dark is kept with the appearance settings, which are
   read before the first frame (as ADR 0035's switch is). The scheme is built from it on `Dispatchers.Default` while
   the splash screen holds, and cached per seed, mode, contrast and AMOLED (as `WallpaperSchemes` is). The first frame
   therefore never shows the fallback and then fades. The startup benchmark must stay within its budget.
7. **What keeps the basic color.** The splash screen on Android 13+ shows the fallback basic color's splash: it is a
   generated resource theme and cannot carry a seed known only at run time. The home-screen widgets and notifications'
   placeholder avatars also use the fallback basic color. They are drawn outside the app's theme for any account, and
   today they already use the basic color whenever the source is not the phone's wallpaper. The call screen follows
   the app.

## Consequences

- The app, the chat list and every chat without a wallpaper of its own share one scheme, made the way ADR 0041 makes a
  chat's, with Material's contrast guarantees at every level.
- No new dependency and no image analysis at run time: seeds come from what ADR 0041 already computes and keeps.
- `AppearanceSettings` gains the color source and the two kept seeds; the backup format reads older backups as phone
  wallpaper or basic colors, as they were.
- `docs/DESIGN_SYSTEM.md` §2.1 and §6 ("Color theme") describe the choice; `REQUIREMENTS.md` FR-X28 the behavior;
  `docs/PERFORMANCE.md`'s startup budget is measured with the choice on too.
- Built after this ADR is accepted, in pull requests within the size limit: domain and data (the source, the seeds,
  the backup), then the theme root, then the Theme page.
