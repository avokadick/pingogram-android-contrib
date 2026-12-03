# Testing

## Pyramid

| Level | Tool | Where | Required for |
|---|---|---|---|
| Unit (JVM) | JUnit 5, MockK, Turbine, `kotlinx-coroutines-test` | every `core:*` and `feature:*` | Every repository, use case, ViewModel, mapper |
| Screenshot | Roborazzi (Robolectric) | `feature:*`, `core:ui` | Every `Screen` state × light/dark; run in CI, PNGs committed under `src/test/snapshots` |
| Compose UI (JVM) | `createComposeRule` + Robolectric | `feature:*` | Interaction-heavy screens (composer, code entry, swipe) |
| Instrumented | Espresso/Compose on emulator, test DC | `:app` `androidTest` | Smoke: launch → login on test DC → open a chat (nightly, not per PR) |
| Macrobenchmark | `benchmark/` | release build | Startup, chat-list scroll, conversation scroll; generates Baseline Profile |
| Static | ktlint, detekt (+ `PingogramHardcodedToken`, `PingogramMotionDefault`, the banned names below), Android Lint (`abortOnError = true`, `warningsAsErrors = true`) | all | Every PR |

## Rules

- A ViewModel without a test does not merge. Tests cover: initial state, each event, each
  error path (`FloodWait`, `Network`, `Unauthorized`), process-death restoration via `SavedStateHandle`.
- Use `FakeTdlibClient` (`core:testing`) — never MockK the TDLib `Client` directly.
- Fixtures: `TdApiFixtures.chat(id = …)`, `.user(…)`, `.message(…)` builders in `core:testing`.
- Use `StandardTestDispatcher` with `runTest`; inject dispatchers; no `Thread.sleep`, no
  `delay` longer than 1 ms in tests.
- Screenshot tests: `@Config(qualifiers = "w411dp-h891dp-xxhdpi")` compact phone, plus one
  `w840dp` expanded variant for adaptive screens. Record with `./gradlew recordRoborazziDebug`,
  verify with `verifyRoborazziDebug` in CI.
  - The `pingogram.android.roborazzi` convention plugin sets them up (Robolectric native graphics,
    JUnit 4 tests on the JUnit Platform through the vintage engine). `pingogram.android.feature`
    applies it; other modules add it next to `pingogram.android.compose`.
  - Write `@RunWith(RobolectricTestRunner::class)` tests that call
    `captureRoboImage { PingogramTheme(dynamicColor = false) { … } }`: brand colors, so goldens do
    not depend on a wallpaper. Example: `core/ui/.../ThemeShowcaseScreenshotTest.kt`.
  - A capture without a test clock draws whatever frame an animation has reached, which varies from run to run.
    Wrap such captures in `LocalIllustrationStill provides true` (`core:ui`), so illustrations record their still
    frame (`docs/adr/0046-illustrations.md`); each feature's `ScreenshotTheme` does. A screen with an indeterminate
    indicator is captured on the paused test clock instead (`mainClock.autoAdvance = false`, then a fixed
    `advanceTimeBy`), as `ProgressLineScreenshotTest` does. Never re-record around a moving frame.
  - Goldens: `src/test/snapshots/<package>.<TestClass>.<test>.png`. Record them with
    `./gradlew :<module>:recordRoborazziDebug` and commit them; `./gradlew check` fails on any
    difference (it runs `verifyRoborazziDebug`). A plain `testDebugUnitTest` skips the captures.
    Record on Linux like CI: other platforms rasterize text slightly differently.
  - Robolectric runs API 34 by default (`PingogramAndroid.ROBOLECTRIC_SDK`): its API 35+ runtimes
    need JDK 21 and the build uses JDK 17. A test that needs a newer API sets
    `@Config(sdk = [...])` and must run on JDK 21.
- Accessibility assertions: `assertHasClickAction`, `assertContentDescriptionEquals` on icon
  buttons, and `assertAccessible()` (`core:testing`) on every screen's content: each control has a name and a 48 dp
  touch target, in every window (`<Module>AccessibilityChecksTest`, `docs/audit/accessibility.md`). Google's
  Accessibility Test Framework (`ui-test-junit4-accessibility`) turns itself off under Robolectric, so it is not used;
  Accessibility Scanner on a device covers the rest. Color contrast of every theme: `ThemeContrastTest` (`core:ui`).
- Test names in backticks describing behaviour. One assertion concept per test.

## Static analysis

`./gradlew check` runs ktlint, detekt and Android Lint on every module (convention plugins
`pingogram.ktlint`, `pingogram.detekt`, `pingogram.android.lint`) and the build-logic tests. There are
no baselines: fix the finding, or suppress a single occurrence with `@Suppress("RuleId")` and a comment
saying why.

- ktlint: `ktlint_official` style from `.editorconfig`. `./gradlew ktlintFormat` fixes most findings,
  build-logic included.
- detekt: `config/detekt/detekt.yml` on top of detekt's default config; the stable detekt CLI runs in
  its own JVM, reports land in `<module>/build/reports/detekt/` (HTML, SARIF).
- `PingogramHardcodedToken` (`build-logic/detekt-rules`) fails `:feature:*` production code that uses
  literal colors, `sp`/`dp` values (except `0.dp`), corner shapes or animation specs instead of the
  `MaterialTheme` tokens (`docs/DESIGN_SYSTEM.md` §1). Test sources and `core`/`app` are not checked.
- `PingogramMotionDefault` (`build-logic/detekt-rules`) fails `:feature:*` and `:app` production code that leaves an
  animation's spec to Compose's defaults (an `AnimatedVisibility` without enter and exit, an `AnimatedContent` without
  its `transitionSpec`, a transition or `animate*AsState` without a spec, a default `spring()`, a loop without a
  commented suppression, a lazy item's `animateItem()` without its three specs (`core:ui`'s
  `animateItem(scope, rememberItemMotion())`), a `SizeTransform`, a pager's `animateScrollToPage` or an
  `AnimatedPane` without its spec, Coil's `crossfade`, an animated value read in composition rather than in a
  lambda…), and `:app` and `core:ui` code with literal tweens, durations or easings (`docs/DESIGN_SYSTEM.md` §5 and
  §5.1, `docs/plans/motion-expressive-plan.md` §4). Every check is on; `config/detekt/detekt.yml` lists them.
- Four rules (`build-logic/detekt-rules`) fail production code, in every module, that uses a name the project bans:
  `PingogramGlobalScope` (`GlobalScope`, CLAUDE.md hard rule 6), `PingogramRunBlocking` (`runBlocking`,
  `.claude/rules/kotlin.md`), `PingogramComposedModifier` (`Modifier.composed {}`, §4 of `docs/PERFORMANCE.md`) and
  `PingogramSubcomposeAsyncImage` (Coil's `SubcomposeAsyncImage`, the same §4). Test source sets are not checked. A
  `runBlocking` whose caller must have the result before it returns is suppressed with the reason: Firebase's push
  worker, a conference call's frame encryption and Media3's reads of a file TDLib is downloading.
- detekt's `ForbiddenImport` (`config/detekt/detekt.yml`) keeps `androidx.compose.material3.ModalBottomSheet` out of
  production code: sheets go through `core:ui`'s `PingogramBottomSheet` (`docs/DESIGN_SYSTEM.md` §6 "Bottom sheets").
- Kotlin compiler warnings fail the build in the modules that apply `pingogram.kotlin.warnings`
  (`allWarningsAsErrors`, main and test sources). The modules without it yet, and their warnings, are listed in
  `docs/audit/v1-readiness.md`; a module applies it once they are fixed.
- Android Lint: every warning is an error; `NewApi`, `UnusedResources` and `ExtraTranslation` are
  fatal, `MissingTranslation` informational (a language ships at 80% translated, `docs/TRANSLATING.md`). Checks that do not fit the project are disabled, each with its reason, in
  `AndroidLintConventionPlugin`.

## Test DC accounts

Telegram provides test phone numbers for the test data center (see
https://core.telegram.org/api/auth#test-accounts). Use them only in `androidTest` with
`useTestDc = true`. Never run automated flows against the production DC.

## CI gates

- PR: `check` (ktlint, detekt, lint, unit, screenshot verify), `assembleFossDebug`.
  - `ci.yml` runs `check` as parallel jobs, one per group of modules (`tools/ci/check-shards.json`), beside the debug
    APK. A new module goes into a group in that file; `tools/ci/check_shards.py` fails CI when a project of
    `settings.gradle.kts` is in no group or in two.
  - The `apk size` job runs the release lint (`:app:lintVitalFossRelease`, the one a release tag runs, over the app
    and all its modules at once, which finds unused resources the per-module lint cannot), then checks the APK size
    budget (`docs/PERFORMANCE.md` §1), beside them.
  - The `build` job passes only when every one of them did, `apk size` included, so pull requests and a merge keep
    waiting for one check.
- Nightly: instrumented smoke on API 26 and API 36 emulators, Macrobenchmark on a Firebase
  Test Lab physical device if the owner configures it (optional).

## Hand tests on a phone

What the automated tests cannot reach: a real WebView, Telegram's servers and Android's own dialogs. Run a feature's
list on a phone before the release that first carries it, with an account you test on, and note the phone and Android
version in the release's pull request.

### Mini Apps (`docs/adr/0044-mini-apps.md`)

Use a bot with a Mini App in each place it can open from; a page you don't know may do anything a website can.

- **The switch**: Settings → Chats → "Mini Apps" is off on a new install, and settings search finds it. Off, a Mini
  App button says in a snackbar that Mini Apps are off, and its "Settings" opens the switch. Restoring a backup keeps
  it.
- **First open**: the first time for each bot, "Open Pizza Bot?" names the site's host, what Telegram gives it, and
  its privacy policy (or `/privacy`); "Privacy policy" and "Mini Apps terms" open in the browser. "Cancel" opens
  nothing; "Open" opens it, and that bot is not asked again on this account, but is on another account.
- **Entry points**: the bot's menu button; a Mini App button in an inline keyboard, a reply keyboard and inline
  results; "Open app" on the bot's profile; a `t.me/bot/app` link and a `?startapp` link. Never in a secret chat.
- **Screen, theme and viewport**: the top bar shows the bot's name, close and ⋮ ("Reload", the bot's "Settings" where
  it has them); the page's main and secondary buttons sit at the bottom. Switch dark mode and rotate the phone: the
  page follows the app's colors and its new size without reloading. Full screen hides the top bar. Back goes to the
  page's back button while it shows one, else asks before closing where the page asked for that, else closes.
- **Popups and haptics**: the page's popup shows its title and up to three buttons, and the page hears which one was
  tapped, or none when dismissed; haptic feedback is felt.
- **Links**: a Telegram link opens above the Mini App, which stays open; a web link opens in the browser only right
  after a tap in the page, never by itself.
- **Write access**: for a bot that can't message you yet, only "Allow" lets it; "Cancel" changes nothing. A bot that
  already can is not asked.
- **Phone number**: only "Share" sends your contact into the bot's chat; "Cancel" sends nothing.
- **Inline switch**: the Mini App closes and "@bot query" waits in the message field, of its chat or of a chat you
  pick, never sent by itself. A bot without inline mode gets a snackbar once, and the Mini App stays open.
- **Prepared message**: the sheet shows the bot's result and "via Pizza Bot"; only the chat you pick gets it, after
  "Send"; dismissing it sends nothing.
- **File picker**: a page asking for photos or videos opens Android's photo picker, anything else the file picker; only
  the files you pick reach the page; cancelling sends none.
- **Location**:
  - The first request for a bot asks "Let Pizza Bot know your location?". "Allow", then Android's permission: the page
    gets your location; choose "Approximate" and it gets the approximate one. Reopened, it isn't asked again.
  - "Don't allow" (on a bot not asked before): the page hears no location, and that is kept.
  - Dismiss the question, then let the page ask again without touching it: no dialog, and the page hears no location.
    Tap the page, then let it ask within 10 seconds: the dialog shows. A page's "location settings" request opens it
    only within 10 seconds of a tap too.
  - Once the bot has asked, ⋮ → "Location" changes the answer.
  - Ask with "Allow", then press Home during the lookup: the page hears no location. Rotate while the question or
    Android's permission dialog is open: it stays, and isn't asked twice.
  - With the phone's location off, a snackbar says so.
