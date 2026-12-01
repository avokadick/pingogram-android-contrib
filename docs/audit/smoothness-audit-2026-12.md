# Smoothness and Material 3 Expressive audit, December 2026

Date: 2026-12-01 · Code at `83949a583` (`main`) · Read-only: no code, test, golden, budget or baseline was changed.

Scope: everything that stops Pingogram from looking right and feeling at least as smooth as Telegram's Android app,
in five areas: Material 3 Expressive compliance, drawing and layout, performance in code, the chat / photo / video
open paths, and a measured comparison with Telegram on one phone.

How to read the findings:

- Every finding gives the place (`file:line` or the golden), what is wrong, why it matters, the fix and an estimate
  (S small, M medium, L large).
- Severity: **high** = visible jank, a broken layout or a hard-rule violation; **medium** = noticeable to a careful
  user; **low** = polish.
- "Verified" means the mechanism was read in the code (or seen in the golden, or measured). "Unverified" names what
  would confirm it. A finding whose *mechanism* is verified can still have an unverified *cost*; both are stated.
- Paths are repo-relative. `…/chat/` stands for `feature/chat/src/main/kotlin/dev/kyralabs/pingogram/feature/chat/`,
  and likewise for other modules; `core/ui/…/` for `core/ui/src/main/kotlin/dev/kyralabs/pingogram/core/ui/`;
  `app/…/` for `app/src/main/kotlin/dev/kyralabs/pingogram/`.

## 1. Summary

**Verdict.** The codebase is in good shape: no hard-rule violation was found in production sources, the token,
type, shape and motion rules hold almost everywhere, lists are keyed, UI state is stable, and steady-state scrolling
is fast. On the phone, the non-debug build's chat-list frames take about half as long as Telegram's (P50 6 ms
against 13 ms, P99 11 ms against 18 ms).

Pingogram does **not** yet match Telegram in three places, all of them transitions:

1. **Chat-list scrolling misses more frame deadlines**: 0.76% janky frames against Telegram's 0.15% (5 runs each,
   120 Hz), and above the project's own 0.5% budget.
2. **Opening and closing a chat has longer worst frames**: P99 48 ms / 40 ms against Telegram's 34 ms / 29 ms. The
   code explains both: the messages always compose *during* the enter transition (F1), and the whole chat list is
   composed anew in the first frame of Back (F3).
3. **Opening a photo is rougher through the middle of the animation**: P90 14 ms and P95 22 ms against Telegram's
   9 ms and 12 ms. The viewer's full-size layer hides its own cached placeholder (F2), and closing is slower too
   (P90 20 ms against 14 ms).

The debug build is far worse than the non-debug one (open chat: 20.6% janky frames, P95 97 ms, P99 250 ms), so it
must never be used to judge smoothness.

**Top 10 fixes by impact**

| # | Fix | Finding | Evidence | Est. |
|---|---|---|---|---|
| 1 | Hold the conversation's enter transition until its first messages are ready (or start loading at tap) | F1 | Code; open-chat P99 48 ms vs 34 ms | M |
| 2 | Compose less in the first frame of Back from a chat (or keep the list composed on compact) | F3 | Code; close-chat P99 40 ms vs 29 ms | M–L |
| 3 | Show the bubble's cached photo from the viewer's first frame; no fade on the swap | F2 | Code; open-photo P90/P95 14/22 ms vs 9/12 ms | S |
| 4 | Stop touching WebView at every process start | P1 | Code (cost unverified) | S |
| 5 | Remove path clips from media bubbles | D1 | Code (cost unverified) | M |
| 6 | Trace and remove the chat list's deadline misses; make resting rows transparent elsewhere | P3, D3 | Measured 0.76% vs 0.15%; baseline already over budget | M |
| 7 | Cancel photo downloads that left the screen | P2 | Code | M |
| 8 | Attach the video surface after the viewer's enter; stop resizing the video note's surface per frame | F8, F14 | Code; open-GIF 7.97% janky vs 5.48% | S–M |
| 9 | Fix the layouts that break: group call in landscape, the mentions badge, the "Code" field and truncated buttons at 200% font | D2, D4, D7, D8 | Goldens | S–M |
| 10 | Create the conversation's sheet-only view models lazily; pass state slices instead of the whole `ChatUiState` | F4, F9 | Code | M |

## 2. Area 1: Material 3 Expressive compliance

No high-severity finding. Checked and clean in `feature/*`, `app` and `core:ui` production sources: no Material 2
import, the root is `MaterialExpressiveTheme` with `MotionScheme.expressive()` (`core/ui/…/theme/Theme.kt:83-88,186`),
no literal `Color(…)`, `.sp`, `TextStyle(`, `FontWeight`, `RoundedCornerShape(`, `tween`, `keyframes`, literal
`spring(` or easing outside the token files, no icon-only button with a null description, and `Type.kt:181-305`
matches DESIGN_SYSTEM §3 (15 + 15 styles, `opsz` = size, emphasized = +100 weight and ROND 100, GRAD 0 / 25, slnt).
Versions: material3 `1.5.0-rc01`, Compose BOM `2026.09.00` (`gradle/libs.versions.toml:48,86`).

| ID | Sev | Screen / component | Evidence | Problem | Why it matters | Fix | Est. | Status |
|---|---|---|---|---|---|---|---|---|
| M3-01 | Medium | Channel feed, poll in a post card | `…/chats/ui/feed/FeedPostMedia.kt:200-206`; compare `…/chat/ui/content/MessagePoll.kt:161-171`, `core/ui/…/theme/PingogramColors.kt:284` | A plain `LinearProgressIndicator` with `primaryContainer` on `surfaceContainerHighest`; the conversation's poll uses the `pollBar` draw modifier, accent on `pingogramColors.track`, animated on `defaultSpatialSpec` | Two poll looks; both feed roles are container tones, so the bar may miss the 3:1 boundary contrast of §9 | Move `pollBar` to `core:ui` and use it in the feed | S | Code verified. Contrast unverified: needs light and dark goldens or a contrast calculation |
| M3-02 | Medium | Channel feed post card, TalkBack | `…/chats/ui/feed/FeedPostMedia.kt:71,129,164,208-214`; `FeedPostCard.kt:97,112-120` | All media is decorative and the card adds only `selected`; a post without caption reads as channel and time only; the chosen poll option is an unlabelled check icon | §9: merged semantics with the content; state carried by an icon alone | Describe the media kind on the card ("Photo", "Video, 0:14", "Album, 4 items"); add "your vote" | S | Verified in UI code. Unverified whether the mapper substitutes placeholder text |
| M3-03 | Medium | Opacity constants in feature code | 23 private constants applied with `.copy(alpha = …)`: 0.32 scrim (`…/chat/ui/content/MessagePaidMedia.kt:292`, `…/chat/ui/videonote/RoundVideoPreview.kt:184`, `…/media/story/StoryPageParts.kt:145`); 0.38 disabled (`…/chat/ui/BubbleParts.kt:317`, `TypingDots.kt:113`, `…/voice/TrimWaveform.kt:233`, `…/interactions/MessageInteractionsSheet.kt:341`, `…/media/story/StoryChrome.kt:335`, `…/storypost/StoryComposeScreen.kt:262`, `…/settings/ui/profilecolor/ProfileColorScreen.kt:299`); 0.12 container (`…/settings/ui/LogOut.kt:69`, `PrivacyDataCards.kt:274`); 11 more. Grep `const val [A-Z_]*(ALPHA\|TINT\|OPACITY\|DIM)[A-Z_]* = ` under `feature/**/src/main` | Scrim, disabled and tint opacities are redefined per file; one-off values (0.5, 0.6, 0.9) exist | §2.2: extra semantic colors are derived in `pingogramColors()`; the lint rule cannot see these, so they drift | Add scrim, disabled-content and tint tokens to `PingogramColors`; replace the constants; flag `copy(alpha =` in features | M | Verified |
| M3-04 | Medium | Connected single-choice rows | Hand-built in `…/contacts/ui/ContactFormParts.kt:162-190`, `…/chats/ui/create/ConnectedChoices.kt:137-150`, `…/chat/ui/attach/PollFormSettings.kt:186-200`, `…/chat/ui/ai/AiEditorSheet.kt:225-240`, `…/chat/ui/export/ChatExportForm.kt:153-168`, `…/settings/ui/AppearanceItems.kt` | The same `Row` + `ConnectedSpaceBetween` + `ToggleButton` + shapes copied six times; `ContactFormParts.kt:168-170` and `ConnectedChoices.kt:142` play no `SegmentTick` haptic | §5 requires the haptic; a composable used by two features belongs in `core:ui` | One `ConnectedChoiceRow` in `core:ui`; replace the six copies | M | Verified |
| M3-05 | Medium | Feed filter sheet | `…/chats/ui/feed/FeedFilterSheet.kt:136-147`; `docs/DESIGN_SYSTEM.md:516` | `SingleChoiceSegmentedButtonRow` where every other single choice is a connected `ToggleButton` group; §6 "Channel feed" itself prescribes it | Inconsistent control for the same job | Use the row from M3-04 and correct §6 | S | Code verified. Whether segmented buttons are deprecated in Expressive is unverified: the Compose reference does not mark them deprecated, and the m3.material.io page did not render |
| M3-06 | Low | Composer "send options" menu | `…/chat/ui/composer/ComposerButtons.kt:225` | Legacy `DropdownMenu`; 15+ other menus use `DropdownMenuPopup` + `DropdownMenuGroup` | The most-used menu lacks the expressive group shapes | Convert it like `…/chats/ui/feed/FeedPostMenu.kt:155` | S | Verified |
| M3-07 | Low | AI editor language field | `…/chat/ui/ai/AiEditorParts.kt:12,135-158` | Plain `DropdownMenu` inside `ExposedDropdownMenuBox` | The exposed menu matches the anchor's width and focus | Use `ExposedDropdownMenu` | S | API verified; visual effect unverified |
| M3-08 | Low | Clickables without role or label | `…/chats/ui/feed/FeedAdCard.kt:88`; `…/media/stickermaker/StickerDialogs.kt:196`; `…/settings/ui/stickers/create/EmojiChoiceSheet.kt:108`; `…/profile/chatinfo/settings/DiscussionPickerSheet.kt:117`; `…/calls/history/StartCallSheet.kt:170` | Bare `.clickable`; `DiscussionPickerSheet` has no clip, so its ripple is square | §9: roles and labels on custom click targets | `role = Role.Button`, `onClickLabel`; clip the picker row | S | Verified |
| M3-09 | Low | Emoji choice grid | `…/media/stickermaker/StickerDialogs.kt:182-198`; `…/settings/ui/stickers/create/EmojiChoiceSheet.kt:94-110` | The same grid written twice | Shared UI belongs in `core:ui` | Extract `EmojiChoiceGrid` | S | Verified |
| M3-10 | Low | Home-screen widgets | `app/…/widget/ConversationWidgetContent.kt:344-346`, `RecentChatsWidgetContent.kt:280-282`, `UnreadCounterContent.kt:224-226`, `QuickComposeWidget.kt:191` | Four token objects with literal `sp`; label size differs (12 vs 11); `FontWeight.Bold` where the app's emphasis is 500–600 | Avoidable drift (the system font itself is a RemoteViews limit) | One shared `WidgetTokens`; `Medium` for emphasis | S | Verified; the Glance font limit was not checked against its docs |
| M3-11 | Low | `:app` size literals | `app/…/ui/PingogramNavigationBar.kt:403`, `app/…/ui/NewChatButton.kt:235` | Literal dp; `:app` is outside `PingogramHardcodedToken` | Nothing guards these | Move to `MaterialTheme.sizes` or widen the rule to `app/src/main` minus `widget/` | S | Verified |
| M3-12 | Low | Docs: skeletons | `docs/DESIGN_SYSTEM.md:952` vs `:516`; `…/chats/ui/feed/FeedSkeleton.kt:47-80` | §11 forbids skeleton shimmers; §6 specifies pulsing skeleton cards | The doc contradicts itself | Reword §11 or name the feed as the exception | S | Verified |

**What `PingogramHardcodedToken` does not catch** (read from
`build-logic/detekt-rules/src/main/kotlin/dev/kyralabs/pingogram/detekt/PingogramHardcodedToken.kt`): it covers only
`feature/*/src/<non-test>/`; it misses `.copy(alpha = CONST)`, `Modifier.alpha`, `lerp`, `compositeOver`; `TextStyle(…)`,
`FontWeight.*`, `.em`; `RoundedCornerShape(variable)`, `GenericShape`; `Dp(n)`, `CONST.dp`; and no rule bans
`LinearProgressIndicator`, `SegmentedButton` or legacy `DropdownMenu`. There is no `@Suppress("PingogramHardcodedToken")`
and no detekt baseline. Two `@Suppress("PingogramMotionDefault")` exist, both justified (`…/media/ui/zoom/ZoomState.kt:203`,
`app/…/SplashScreenExit.kt:27`).

**Where an Expressive component would clearly help:** only the four above (M3-01, M3-05, M3-06, M3-07). Nowhere is
`LoadingIndicator`, wavy progress, `ButtonGroup`, a split button, a FAB menu or a floating toolbar missing and wanted.

**API status checked** (Compose Material 3 reference and release notes; material3 1.5.0 became stable on 2026-11-18,
the repo pins `1.5.0-rc01`):
`MaterialExpressiveTheme`, `MotionScheme.expressive()` and its six spec accessors, `ButtonGroup`, `ToggleButton`,
`FloatingActionButtonMenu`, `HorizontalFloatingToolbar`, `SegmentedListItem`, flexible top app bars, wavy progress
indicators and the 15 emphasized type styles carry no experimental annotation. `MaterialShapes`, `Morph.toPath` /
`toShape`, `LoadingIndicator` and `ContainedLoadingIndicator` still need `@OptIn(ExperimentalMaterial3ExpressiveApi::class)`.
Two discrepancies between the release notes and the reference are **not** resolved here and must be checked against
the pinned artifact before relying on either: the wavy indicators' names (`LinearWavy…` in the reference, `WavyLinear…`
in the 1.5.0 notes) and whether `SplitButtonLayout` is deprecated in favour of `SplitButton`.

**Not covered:** rendered contrast, behaviour on a device with TalkBack, and a row-by-row check of §6 and §13.

## 3. Area 2: drawing and layout

Coverage: every `Scaffold`, `ListItem` colour, `clip`, `graphicsLayer`, `CompositingStrategy`, `RenderEffect`,
`shadowElevation` and `verticalScroll` in main sources, and 65 of the 3,339 goldens (list in §3.2). The navigation
scaffold, `ContentSheet`, chat-list rows and the wallpaper are deliberately single-layer and clean. No hidden pager
pages, per-row shadows or `blur(` were found.

| ID | Sev | Screen | Evidence | Golden | Problem | Why it matters | Fix | Est. | Status |
|---|---|---|---|---|---|---|---|---|---|
| D1 | High | Conversation: media bubbles | `…/chat/ui/MessageBubble.kt:560` (`.clip(shape)`), `:528` (`mediaCorners`); `…/chat/ui/content/MessagePhoto.kt:84`, `MessageVideo.kt:134`, `MediaAlbum.kt:107,126`, `MessagePaidMedia.kt:155,169`; shapes `core/ui/…/theme/BubbleShapes.kt:25-31`, `…/chat/ui/BubbleParts.kt:329-338` | n/a | Media bubbles clip to shapes with unequal corners (grouped bubbles; squared top or bottom under a header or above a caption), and the bubble clip and media clip are nested. Compose hands a non-uniform round rect to Android as a path, which Android 13+ rasterises as a mask on every draw (`core/ui/…/component/ContentSheet.kt:98-104`) | `docs/PERFORMANCE.md:369` forbids path clips on scrolling content; the same mechanism cost the chat list about half its frame time before `SheetShape` | Draw the media pre-rounded (as `AvatarMask` does) or clip with a uniform round rect that overshoots the square side; drop the outer clip where the inner one suffices | M | Code path verified. Cost unverified: Perfetto scroll trace of a media-heavy chat (RenderThread "Texture upload") |
| D2 | Medium | Group call, phone landscape | `…/calls/ui/GroupCallScreen.kt:225-270` (one `Column`, no compact-height branch) vs `…/calls/ui/CallScreen.kt:277-279,398-408` | `GroupCallScreenshotTest.videosLandscape.png`, `.connectedLandscape.png` | The docked controls take about half the height; the video tile is cut off behind them | Barely usable when rotated to watch video | Reuse the call screen's compact-height rule: controls in a side card | M | Verified (golden viewed, code read) |
| D3 | Medium | Contacts, Recent calls, New chat, Saved tags, voice-chat participants, locked row | `…/contacts/ui/ContactRow.kt:208`; `ContactSyncItems.kt:203,222`; `…/calls/history/RecentCallRow.kt:233`; `…/chats/ui/NewChatScreen.kt:193`; `LockedChatsRow.kt:36`; `ChatListItem.kt:146`; `…/chat/ui/saved/SavedTagsScreen.kt:269`; `…/calls/ui/GroupCallScreen.kt:676,710` on the Surface at `:129` | `ContactsScreenScreenshotTest.light.png` | Rows paint an opaque container identical to the sheet under them; the chat list already avoids this (`ChatListItem.kt:187-190,217`) | One extra full-row fill per row per frame (`docs/PERFORMANCE.md:380-385`) | Transparent resting container, as `ForwardSheetParts.kt:201`; goldens must not change | S | Code verified. Overdraw depth unverified: Debug GPU overdraw |
| D4 | Medium | Chats tab header, 200% font | `…/chats/ui/ChatListHeaderStatus.kt:241-252`; same pattern `ChatListTopBar.kt:322-333` | `ChatListScreenScreenshotTest.contentWithFolders.fontScale200.png` | The mentions badge grows with the font, covers most of the @ icon and is cut by the window edge | Count and icon unreadable at the accessibility font size | Cap the badge's font scale or anchor it inside the button | S | Verified (golden viewed) |
| D5 | Medium | Contacts tab, medium and expanded | `…/contacts/ui/ContactsHeaderParts.kt:125-130` (no max width) vs `ContactsScreen.kt:276-277,331`, `core/ui/…/component/TabHeader.kt:92` | `ContactsScreenScreenshotTest.expanded.png` | Invite / My QR / Scan stretch to about 790 dp while the rest sits in a 560 dp column | Edges line up with nothing | `widthIn(max = sizes.contentMaxWidth)`, centred | S | Verified. §13.8 sets no cap, so confirm the intent |
| D6 | Medium | Chats and Contacts headers, medium+ | `core/ui/…/component/TabHeader.kt:76,92-93` vs `…/chats/ui/ChatListScreen.kt:512`, `ChatListItem.kt:169-183` | `ChatListScreenScreenshotTest.content.medium.png`, `ChatListAdaptiveScreenshotTest.expandedLight.png` | Title and subtitle start 8 dp right of the rows' avatars (24 dp against 16 dp in the same column) | DESIGN_SYSTEM §7 (779-782) says they line up | Do not add `extraMargin` once the column is capped | S | Verified |
| D7 | Medium | Sign-in phone number, 200% font | `core/ui/…/phone/PhoneNumberFields.kt:114-119` | `AuthAdaptiveScreenshotTest.phoneNumberFontScale200.png` | "Code" wraps mid-word as "Co / de"; the two fields end at different heights | A broken word on the first screen of the app | Minimum width that fits the label, or stack the fields at large scales | S | Verified (golden viewed) |
| D8 | Medium | Settings account card; Recent calls, 200% font | `…/settings/ui/home/AccountCard.kt:197-211`; `…/calls/history/RecentCallRow.kt` | `SettingsHomeScreenshotTest.fontScale200.png`; `RecentCallsScreenshotTest.callsFontScale200.png` | "Edit pro…", "Outgoing vid…" are ellipsized | Truncated text at the accessibility font size | Stack or wrap at 150%+; two lines for the call row | S | Verified in goldens; the Recent calls line is not pinned |
| D9 | Low | Sign-in flow, Make sticker | `…/auth/ui/AuthRoute.kt:216` + `…/auth/ui/components/AuthBars.kt:100`; `…/media/stickermaker/MakeStickerScreen.kt:86` | n/a | Scaffold paints `background` over a window that already paints it (`app/…/MainActivity.kt:417-418`); the top bar adds a third layer | Breaks "one opaque full-screen layer" (`docs/PERFORMANCE.md:380-383`); static screens, small cost | Transparent container and top bar | S | Verified for the dynamic and AMOLED schemes only |
| D10 | Low | Settings pages with account-sized lists | `…/settings/ui/SettingsComponents.kt:265-273`; rows from `…/privacy/exceptions/PrivacyExceptionsScreen.kt:140`, `…/lockedchats/LockedChatsScreen.kt:166`, `…/shownfirst/ChatsShownFirstScreen.kt:123`, `…/websites/ConnectedWebsitesScreen.kt:167`, `…/personal/PersonalChannelScreen.kt:123` | n/a | Lists of account data composed in full inside `Column` + `verticalScroll` | Everything composes and loads images on open (`docs/PERFORMANCE.md:391-392`) | Keyed `LazyColumn`, as the Stickers page | M | Unverified: no cap on list size was found; confirm with 200+ entries |
| D11 | Low | Composer, 200% font | `…/chat/ui/composer/ComposerField.kt:221,199-207` | `ChatScreenScreenshotTest.groupChat.fontScale200.png`, `PinnedMessagesScreenshotTest.many.fontScale200.png` | The placeholder sits about 8 dp above the icons' centre line | Off-centre field in the most used control | Centre the icons on the last text line | S | Misalignment verified; cause is a reading of the code |
| D12 | Low | Button rows with unequal heights | `…/settings/ui/AboutHero.kt:82-84`; `…/contacts/ui/ContactFormParts.kt:162-184` | `SettingsListDetailScreenshotTest.pageOpenLight.png`; `ContactFormScreenshotTest.newContactFontScale200.png` | When one label wraps, the buttons differ in height | Looks broken in the narrow detail pane at normal font size | `height(IntrinsicSize.Max)` + `fillMaxHeight()`, or stack | S | Verified |

### 3.1 Checked and dropped

The composer being narrower than the message column on wide windows (specified, §6); the chat-list empty state cut
in phone landscape (it scrolls); RTL goldens with reordered numbers (English strings in a forced RTL layout);
`alpha(0f)` button labels that hold a width during progress; the `fadingEdges` and `AvatarSelection` layers (small,
transient).

### 3.2 Goldens viewed

`PingogramAppScreenshotTest` (compactLight, expandedLight, landscapeLight, narrowLargeFontLight);
`ChatsListDetailScreenshotTest` (chatOpenLight, threePanesProfileLight); `SettingsListDetailScreenshotTest.pageOpenLight`;
`PingogramNavigationBarScreenshotTest.narrowFontScale200`; `AccountMenuScreenshotTest.fontScale200`;
`VoiceChatBarScreenshotTest.fontScale200`; `ChatListScreenScreenshotTest` (contentWithFolders light / fontScale200 /
amoled, content.rtl, content.medium); `ChatListAdaptiveScreenshotTest.expandedLight`; `SearchScreenScreenshotTest.resultsExpanded`;
`ChatScreenScreenshotTest.groupChat` (light, fontScale200, medium, rtl, highContrast); `PinnedMessagesScreenshotTest.many`
(light, fontScale200); `MessageActionsMenuScreenshotTest.incoming.fontScale200`; `ComposerScreenshotTest.withText.fontScale200`;
`MessageContentScreenshotTest.voicePlaying.fontScale200`; `MediaViewerScreenshotTest` (photo light / fontScale200, video
light / fontScale200, allActions.expanded); `StoryViewerScreenshotTest.photo.fontScale200`; `ProfileScreenScreenshotTest`
(light, idShownFontScale200, expanded, rtl); `ChatInfoScreenshotTest.groupExpanded`; `SettingsHomeScreenshotTest` (light,
fontScale200); `SettingsScreenScreenshotTest.medium`; `SettingsPagesScreenshotTest` (appearanceFontScale200, privacyLight);
`LockScreenScreenshotTest` (landscapeLight, fontScale200); `ContactsScreenScreenshotTest` (light, syncOnFontScale200,
expanded); `ContactFormScreenshotTest.newContactFontScale200`; `AuthAdaptiveScreenshotTest` (phoneNumberFontScale200,
phoneNumberLandscape, welcomeFontScale200, qrCodeLandscape); `CallScreenshotTest` (connectedFontScale200,
connectedLandscape); `GroupCallScreenshotTest` (connectedFontScale200, connectedLandscape, videosLandscape);
`RecentCallsScreenshotTest.callsFontScale200`; `FeedbackScreenshotTest.fontScale200Light`;
`MiniAppScreenshotTest.contentFontScale200`; `QrScannerScreenshotTest.deviceLoginFontScale200`.

Not sampled: widgets, stories other than the viewer, the sticker maker, most settings sub-pages, most chat content
types, and the dark and high-contrast variants of most screens. About 2% of the goldens were viewed.

## 4. Area 3: performance in code

Checked and clean: strong skipping is on (Kotlin 2.4.21); the stability config marks `core.domain.model.**` stable;
no `GlobalScope`, `Thread.sleep` or polling loop (`runBlocking` only on non-main threads); no animated value read in
composition; TDLib `send` is a cancellable suspension; one `ImageLoader` with hardware bitmaps; `Application.onCreate`
only injects and launches; every lazy `items` call has a key.

**Stability reports** were generated for `:feature:chat`, `:feature:chats` and `:core:ui` with a Gradle init script
kept outside the repo (nothing committed):

| Module | Restartable composables | Non-skippable | Unstable arguments | Unstable classes |
|---|---|---|---|---|
| `feature:chat` | 2,734 | 0 | 262 of 32,569 | 109 |
| `feature:chats` | 973 | 0 | 90 of 11,553 | 36 |
| `core:ui` | 281 | 0 | 50 of 3,517 | 32 |

All unstable classes are view models, mappers, players and helpers; no UiState or item model is unstable. The other
feature modules and `app` were not compiled with reports (static scan only: unverified).

| ID | Sev | Area | Evidence | Problem | Why it matters | Fix | Est. | Status |
|---|---|---|---|---|---|---|---|---|
| P1 | High | Start-up, memory | `…/miniapp/web/MiniAppProfiles.kt:45-47,51-53`; started from `app/…/PingogramApplication.kt:246` | `start()` collects the accounts flow on `Dispatchers.Main` in every process; its first emission calls `WebViewFeature.isFeatureSupported(MULTI_PROFILE)`, `ProfileStore.getInstance()` and `allProfileNames`, which load the WebView provider on the main thread at cold start, in push-started processes too | Slower cold start and WebView memory in a process that may never open a Mini App; contradicts `docs/adr/0044-mini-apps.md:164` ("No effect on start-up"). Landed 2026-11-30, after the last baseline | Record the slots that left and delete their profiles when a Mini App next opens (in `use()`) | S | Call path verified. Cost unverified: cold-start Perfetto trace (`WebViewFactory.getProvider` on main) and `StartupBenchmark` before and after. The phone's log had rolled over, so it could not be confirmed there |
| P2 | Medium | Downloads, data, battery | `core/ui/…/image/TdlibFileFetcher.kt:77-82`; `…/chat/ui/content/MediaImage.kt:60-81`; `…/chat/ui/ChatAutoDownloads.kt:55,76-80` | Photos download through the Coil fetcher at visible priority; when Coil cancels the request nothing calls `cancelDownload` (`cancelStarted` covers only the files it started) | A fling through a photo-heavy chat leaves many downloads competing with what is on screen, and they continue after leaving. PERFORMANCE §3 requires the cancel | Track fetcher-started files per screen, ref-counted so a viewer is not cut off, and cancel unfinished ones | M | Code verified; extends W3 of `performance-review-2026-11.md`. Impact unverified: active downloads after a fling |
| P3 | Medium | Budgets vs baseline | `benchmark/budgets.json`; `benchmark/baselines/galaxy-s24-ultra.json`; `tools/benchmark/compare.py:121-134` | The committed baseline already misses budgets on a flagship: chat-list `over32msFrames` 1 (budget 0); `CompilationNone` P90 9.33 ms (budget 8) and 4 frames over 32 ms; `openChatCompilationNone` 198 ms (budget 150) | The gate is red or ignored. §6 of this report measured 0.76% janky frames on the same phone | Decide whether budgets cover `CompilationNone` (split the keys if not); trace the over-32 ms frame | S–M | Verified from the files. A budget change is the owner's |
| P4 | Low | Main-thread mapping | `…/media/story/StoryViewerViewModel.kt:231,252-262`; `…/settings/ui/lockedchats/LockedChatsViewModel.kt:130,149-156,242-244`; `…/shownfirst/ChatsShownFirstViewModel.kt:134,152-154,251-253`; `…/privacy/exceptions/PrivacyExceptionsViewModel.kt:107-109`; `…/folders/ChatFolderEditViewModel.kt:99-103,349-350`; `…/chats/ui/keyword/KeywordAlertChats.kt:64` | State pipelines without `flowOn` map the whole chat list on Main; the story viewer runs one store collector per poster | Dropped frames on large accounts | `.flowOn(dispatcher)`; use `chatRepository.chats(ids)` | S | Code verified; impact unverified (1000+ chat account) |
| P5 | Low | Images | `…/chats/ui/feed/FeedPostMedia.kt:69`; `FeedAdCard.kt:125`; `…/settings/ui/wallpaper/WallpaperGridItems.kt:143`; `…/media/stickermaker/AddToSetSteps.kt:106`; `…/chats/ui/create/ChatPhotoButton.kt:146`; `…/media/storypost/StoryPickParts.kt:114` | `AsyncImage` without an explicit size | Breaks §4/§10; decode bounded by constraints, not the shown size | Remembered requests with the pixel size | S | Code verified |
| P6 | Low | Composition | `…/chat/ui/content/MessagePoll.kt:401`; `…/chats/ui/CommunityEntryRow.kt:143`; `…/chat/ui/content/SpeedChip.kt:93`; `…/chat/ui/poll/PollVotersSheet.kt:174`; `…/chat/ui/composer/MessageChannelButton.kt:56`; `…/calls/ui/comments/GroupCallCommentsPane.kt:153`; `…/calls/ui/GroupCallScreen.kt:542`; `…/profile/chatinfo/ChatInfoSections.kt:269,317`; `ChatBoostScreen.kt:93,194`; `…/chat/ui/bookmarks/BookmarksPageParts.kt:53`; `…/media/ui/PlaybackSpeed.kt:37` | `NumberFormat.get*Instance()` in composable bodies without `remember` | An allocation per recomposition | `remember(locale)` or format in the mapper | S | Verified |
| P7 | Low | Draw allocations | `…/media/story/StoryChrome.kt:146`; `createOutline` in `drawBehind` at `…/chats/ui/ChatRow.kt:297`, `ArchiveRow.kt:148`, `DraggedRowContainer.kt:18`, `…/chat/ui/voice/RecordButton.kt:249`, `…/auth/ui/components/AuthComponents.kt:162`, `…/settings/ui/SessionSwipe.kt:116`, `…/reminders/ReminderSwipe.kt:134`, `…/passcode/PasscodeEntryParts.kt:115,150`, `…/wallpaper/WallpaperPageScreen.kt:192` | Brush or outline rebuilt per draw | Garbage during animations and swipes | `drawWithCache` | S | Verified |
| P8 | Low | Flows | `…/settings/ui/BlockedUsersViewModel.kt:81`; `…/privacy/exceptions/PrivacyExceptionsViewModel.kt:104`; `…/folders/ChatFolderEditViewModel.kt:90` | `SharingStarted.Eagerly` over TDLib-fed flows | Mapping continues off-screen | `WhileSubscribed(STOP_TIMEOUT_MILLIS)` | S | Verified |
| P9 | Low | Main thread | `core/ui/…/image/BlurredMinithumbnail.kt:45,77-84` | Minithumbnail decode and blur in composition on a cache miss | A fraction of a millisecond per new media bubble in a fling | Pre-blur in the mapper | S | Verified; previously noted |
| P10 | Low | Battery (by design) | `core/notifications/…/ShareTargetShortcuts.kt:137-151`; `core/data/…/repository/TdlibChatRepository.kt:94-104,502-507` | The always-on share shortcuts keep the main list subscribed and re-sorted in the background for 8 targets | Background CPU | Top N without a full sort, or foreground only | S | Documented design; cost unverified |
| P11 | Low | Lazy lists | `…/chats/ui/SearchPeople.kt:57`; `…/feed/FeedSearch.kt:187`; `…/media/story/StoryViewersSheet.kt:233`; `…/storyalbum/StoryAlbumPickerScreen.kt:195`; `…/settings/ui/folders/FolderPickerSheet.kt:119,125,142`; `…/chat/ui/panel/PanelSections.kt:144`; 17 more | `items(...)` with `key` but no `contentType` (23 of 110 calls) | Less efficient slot reuse; §10 asks for both | Add `contentType` | S | Verified |
| P12 | Low | Profiles, hygiene | `app/src/main/generated/baselineProfiles/startup-prof.txt`; repo-root `dev.kyralabs.pingogram-primary.prof.txt` | The startup profile holds 14,052 app rules, including 729 from `feature/settings`; the root file is a 10 MB untracked dump that is not git-ignored | Diluted dex layout; the dump could be committed by accident | Recheck at the next regeneration; delete or ignore the dump | S | Counts verified |
| P13 | Low | Lifecycle | `…/settings/ui/lockedchats/ChatUnlock.kt:54` | `collectAsState()` | Collects while stopped | `collectAsStateWithLifecycle()` | S | Verified |

Still open from `performance-review-2026-11.md`, not re-verified line by line: M3–M5, M7, W4, W5.

## 5. Area 4: chat opening, image opening, video playback

Stack: Navigation Compose 2.10.2, Coil 3.6.3, Media3 1.11.1.

### 5.1 Opening a chat

1. Row tap → `ChatListEvent.ChatClicked` (`…/chats/ui/ChatRow.kt:126`) → effect through a channel
   (`ChatListViewModel.kt:575-579`, `ChatListRoute.kt:275-277`) → `navigate(ChatRoute)` (`app/…/navigation/PingogramNavHost.kt:223`).
2. The `NavHost` runs shared-axis X on `defaultSpatialSpec` with fades (`PingogramNavHost.kt:128-134,151-173`). Both
   screens stay composed for the transition; there is no shared element between list and conversation.
3. **First conversation frame:** `ConversationRoute` creates 20 Hilt view models (`…/chat/ui/ChatRoute.kt:181-240`);
   `ChatViewModel`'s constructor builds its collaborators and a 25-stage `combine` on the main thread
   (`ChatViewModel.kt:500-1218`); the state is always `ChatUiState()` with `content = Loading` (`ChatUiState.kt:72-73`).
4. Work starts after that frame (`ChatViewModel.kt:1232-1254`): `window.open()` picks the target and loads local first
   (`GetChatHistory(onlyLocal = true)`, `core/data/…/repository/HistoryLoads.kt:176-189,204`), page size 50.
5. Items are mapped on `Default` with per-item reuse (`ChatViewModel.kt:1191-1218`).
6. **Content frame:** a reversed, keyed, typed `LazyColumn` (`ChatScreen.kt:559-589`); each visible bubble's
   `AnnotatedString` is built in composition from a per-screen cache that is cold on every open (`BubbleTheme.kt:297-335`).
   The anchor is placed in the first measure (`MessageJumpState.kt:158-201,263-311`): no visible jump.
7. **During the transition:** the content frame; then pinned bar, roles, scheduled bar and sponsored messages each emit
   a new `ChatUiState`.
8. **Close:** predictive back scales the conversation to 90% and fades it (`PingogramNavHost.kt:132-134`); the chat
   list is composed anew, because Navigation keeps only its saved state.

Done well: local-first history off the main thread; anchor in the first measure; mapping off the main thread; no
loading indicator before 200 ms; transfer and playback progress kept out of `uiState`.

### 5.2 Opening a photo

1. Tap (`…/chat/ui/content/MessagePhoto.kt:57-62`) → the bubble readies its side one frame early
   (`core/ui/…/transition/SharedMedia.kt:131-136,200-219`) → the viewer opens as an overlay destination in the same
   window (`core/ui/…/navigation/OverlayNavigator.kt:113-166`); the conversation stays composed underneath.
2. The overlay composes hidden and its enter is postponed until the state is not `Loading`, 500 ms at most
   (`…/media/ui/MediaViewerScreen.kt:112`).
3. Container transform with `sharedBounds` on both sides; the bubble side scales, the viewer side remeasures to the
   bounds with a clip morphing in the draw phase (`SharedMedia.kt:209-219,339-389,495-543`).
4. Layers on the page: blurred minithumbnail, a "preview" (the largest non-full size on the device), the full size
   (`…/media/ui/MediaPage.kt:274-304`). Full size decodes at up to twice the window's longer side, capped at 2,048 px
   when shown smaller (`MediaImages.kt:97-116`).
5. `HorizontalPager` with the default `beyondViewportPageCount` of 0 (`MediaViewerScreen.kt:331-337`).
6. Zoom, pan, drag-dismiss and predictive back all run in `graphicsLayer`.

Done well: the overlay (closing composes nothing below); one transition for both sides; capped decode; draw-phase
gestures; the bottom bar deferred until the enter settles.

### 5.3 Starting a video

1. Nothing autoplays inline; a tap opens the viewer as in §5.2. `focus()` calls `playback.show(target)` as soon as the
   first page loads (`…/media/ui/MediaViewerViewModel.kt:342-346,647-674`).
2. One `ExoPlayer` per viewer view model, built on a dedicated thread (`…/media/ui/player/ExoVideoPlayer.kt:195-235`).
3. Streaming through `TdlibDataSource`, which blocks only the player's loading thread, with no sleep loop
   (`core/ui/…/media/TdlibDataSource.kt:104,113-134,153`).
4. Surface: Media3 `PlayerSurface` with a `TextureView` (`…/media/ui/MediaViewerRoute.kt:127-133`), covered by the
   thumbnail until `onRenderedFirstFrame` (`MediaPage.kt:318-330`): no black flash by construction.
5. Position: a 32 ms ticker writing snapshot floats read in the draw phase (`MediaPlayback.kt:318-345`).
6. Round video notes play inline on their own `HandlerThread` (`…/chat/ui/player/ExoAudioPlayer.kt:156-191`).

Done well: the player built off the main thread; the thumbnail kept until the first frame; no polling; no autoplay
decoders in the list.

### 5.4 Likely lag sources

| ID | Sev | Path | Evidence | Problem | Why it matters | Fix | Est. | Status |
|---|---|---|---|---|---|---|---|---|
| F1 | High | Chat | `…/chat/ui/ChatUiState.kt:73`; `ChatViewModel.kt:1232,1252`; `ChatWindow.kt:78-97`; `app/…/navigation/PingogramNavHost.kt:128` | The first frame is always `Loading`; nothing postpones the enter, so every visible bubble composes, lays out text and starts image requests in the middle of the slide | The heaviest frame coincides with the spring | Postpone the enter until first content or a short timeout, as `PostponeOverlayEnter` does for the viewer (`core/ui/…/navigation/OverlayNavigator.kt:364-372`), or start the load at tap | M | Code verified. Measured: open-chat P99 48 ms, worst run 65 ms (Telegram 34 / 36), §6 |
| F2 | High (visual) | Photo | `…/media/ui/MediaImages.kt:61,73,121-124`; `MediaPage.kt:278,303,423-429`; `…/chat/ui/content/MediaSize.kt:48-60` | The full image's alpha starts at 0 and wraps the whole `AsyncImage`, so its `placeholderMemoryCacheKey` placeholder is never visible. The preview layer excludes the full file, and on a 3× phone the bubble usually shows the full file (the 1,280 px size) | The viewer side shows only the blurred minithumbnail until the full file is decoded again, while the sharp bubble side fades out: the animation dips to blur | When a cached copy of the full file exists, start the alpha at 1 and swap without a fade | S | Mechanism verified in code. Whether Coil misses the memory cache for the viewer's size rests on the repo's own comment (`MediaImages.kt:63-64`). Confirm with a 120 fps screen recording. Measured: open-photo P90/P95 14/22 ms (Telegram 9/12) |
| F3 | High | Chat | `docs/PERFORMANCE.md` §4; `app/…/ui/ChatsListDetail.kt:134-312`; `PingogramNavHost.kt:132-134` | Back composes the whole Chats tab (header, folder tabs, story rings, rows) in the first frame of the pop or gesture | A hitch at the start of the back gesture | Defer rings, tabs and non-visible panes by a frame, or host the compact conversation so the list stays composed, as was done for the viewer | M–L | Code verified. Measured: close-chat P95/P99 18/40 ms (Telegram 15/29) |
| F4 | Medium | Chat | `…/chat/ui/ChatRoute.kt:181-240`; `ChatViewModel.kt:500-1218` | 20 view models and `ChatViewModel` constructed in frame 1; most serve sheets that are closed | Delay between tap and the first transition frame | Create the sheet-only view models when first opened | M | Code verified; cost: main-thread slice of the first frame after the tap |
| F5 | Medium | Chat (photo wallpapers) | `…/chat/ui/wallpaper/ChatWallpaperViewModel.kt:68-78`; `core/ui/…/theme/WallpaperColorsTheme.kt:39-56`; `…/chat/ui/BubbleTheme.kt:345-351` | The wallpaper seed map starts empty on every open, so the scheme snaps in a later frame and invalidates every cached `AnnotatedString` | Whole-screen recomposition and a colour flash mid-transition | Seed the initial value synchronously from a process-level cache | S | Code verified |
| F6 | Medium | Chat | `core/data/…/repository/HistoryLoads.kt:108-113,183-188` | "Newest" accepts any non-empty local page | A never-opened chat can show one message, then re-lay-out when the server page lands | Accept the local page only if it fills about a viewport | S | Unverified: depends on how often TDLib has a single local message; log the first content's item count |
| F7 | Medium | Photo | `…/media/ui/MediaPage.kt:287,428`; `MediaViewerViewModel.kt:250-256` | The preview layer waits for a `files` map that starts empty | Frames with the minithumbnail only | Show the memory-cached copy whatever the file state | S | Unverified: `statesOf` was not read |
| F8 | Medium | Video | `…/media/ui/MediaPage.kt:128-134,317`; `MediaViewerRoute.kt:127-133`; `core/ui/…/transition/SharedMedia.kt:346` | The `TextureView` is created, and its `SurfaceTexture` resized every frame, inside the box the transform remeasures, while the codec starts | Surface work plus codec start during the animation | Compose the surface once the enter has settled (`rememberEnterSettled` exists), or scale it with `graphicsLayer` | S | Code verified. Measured: open-GIF 7.97% janky (Telegram 5.48%) |
| F14 | Medium | Video note | `…/chat/ui/content/MessageVideoNote.kt:86-96,112,189-201` | The circle grows by layout every frame with the external surface inside | The list remeasures and the surface resizes as playback starts | Reserve the final size once; animate with `graphicsLayer` scale | M | Code verified |
| F9 | Medium/low | Chat | `…/chat/ui/ChatScreen.kt:194,294,535`; `MessagesArea.kt:22`; `ChatRoute.kt:245-254` | The whole `ChatUiState` is passed down; each late bar recomposes the spine | Extra recompositions during the transition | Pass slices | M | Code verified |
| F10 | Medium/low | Photo | `…/media/ui/MediaViewerScreen.kt:331-337` | Neighbour pages are neither composed nor decoded ahead | The first swipe decodes while dragging | `beyondViewportPageCount = 1` after the enter, or pre-enqueue | S | Code verified |
| F11 | Low | Photo | `…/media/ui/MediaViewerScreen.kt:101-102` | The whole viewer state is passed down | Recompositions mid-transform | Split the parameters | S | Code verified |
| F12 | Low | Chat | `…/chats/ui/ChatListViewModel.kt:578`; `ChatListRoute.kt:275` | The tap goes through a channel and a `LaunchedEffect` | Up to one dispatch before `navigate` | Call the navigation callback directly | S | Code verified |
| F13 | Low | Photo | `core/ui/…/image/TdlibFileImage.kt:46-51`; `…/media/ui/MediaImages.kt:55` | Memory-cache keys scanned on the main thread per image | A small cost in the viewer's first frame | Index by file id | S | Code verified |
| F15 | Low | Video | `…/media/ui/player/PlayerModule.kt`; `ExoVideoPlayer.kt:195-235,257-261` | A new player and codec per viewer open | Repeated codec set-up | Keep one player briefly after close | M | Do only if a trace shows codec set-up dominating |

## 6. Area 5: smoothness against Telegram

### 6.1 How Telegram is known to do it (public sources)

No code was copied; each point is a description with its source. Paths are under
`github.com/DrKLO/Telegram/blob/master/TMessagesProj/src/main/java/org/telegram/`.

| Interaction | Telegram | Pingogram | Gap |
|---|---|---|---|
| Chat-list scroll | Each row is one custom View that paints text, counters and avatar onto the Canvas from text layouts built ahead of drawing (`ui/Cells/DialogCell.java`); the list subclasses RecyclerView and pauses "heavy operations" while scrolling (`ui/Components/RecyclerListView.java`) | Compose rows, keyed and typed, with cached text layouts and single-layer drawing | Pingogram's frames are shorter; it misses more deadlines (§6.3). Nothing pauses background work during a fling |
| Open chat | A fragment stack with two alternating containers and a short slide (`ui/ActionBar/ActionBarLayout.java`). Fields there suggest the open animation is deferred until the screen is ready: inferred, not read | The enter starts at once and the messages arrive mid-transition (F1) | Deferring the enter is the missing piece |
| Open photo | An in-house image pipeline: `ImageReceiver` draws into the host Canvas, applies a memory-cache hit immediately and crossfades thumbnail to full with an alpha ramp (`messenger/ImageReceiver.java`, `messenger/ImageLoader.java`); stripped thumbnails come inline with the message (core.telegram.org/api/files#stripped-thumbnails). The viewer's transition from the thumbnail's bounds was **not verified** from source | `sharedBounds` container transform; minithumbnail, preview and full layers | The cached copy is hidden behind alpha 0 (F2) |
| Start video | Media3 ExoPlayer rendering to a `TextureView` or `SurfaceView`; a custom `DataSource` reads the partially downloaded file (`ui/Components/VideoPlayer.java`, `messenger/FileStreamLoadOperation.java`); streaming since 4.8 (telegram.org/blog/android-streaming); small videos autoplay muted (telegram.org/blog/autoplay) | The same architecture: Media3, `TextureView`, a blocking `DataSource`, thumbnail until first frame | The surface is created and resized during the transform (F8). Telegram's GIF was already playing inline, so its viewer has a frame at once |

Also public: Telegram measures a three-level device class and gates effects on it (`messenger/SharedConfig.java`) and
says it tested 200+ device types for power-saving defaults (telegram.org/blog/power-saving). No official statement on
120 Hz and no engineering write-up of the Android rendering architecture was found. TDLib equivalents exist for each
technique: `minithumbnail`, `downloadFile` with `priority` / `offset`, `localFile.downloaded_prefix_size`, and
`getChatHistory` with `only_local` (core.telegram.org/tdlib/docs).

### 6.2 Method

- Phone: Samsung Galaxy S24 Ultra (SM-S928B), Android 17, 1440 × 3120, 120 Hz (active mode 120 Hz, adaptive 10–120),
  on USB power, battery 35–38 °C, battery saver off.
- Apps: Telegram 13.4.0 (`org.telegram.messenger`); Pingogram non-debug (`dev.kyralabs.pingogram`, installed
  2026-11-30, versionName `0.0.0-dev`, exact commit not known); Pingogram debug (`dev.kyralabs.pingogram.debug`,
  `fossDebug` built from `83949a583` and installed for this audit).
- Per run: `dumpsys gfxinfo <package> reset`, the gesture by `adb shell input`, a fixed wait, then
  `dumpsys gfxinfo <package> framestats`. Five runs per interaction and app. Percentiles are pooled from the runs'
  frame-time histograms.
- Gestures: scroll = six fast upward flings and five back, 0.7 s apart; open chat = tap Saved Messages, 2 s; close =
  Back, 1.5 s; photo = tap, 2 s; GIF = tap, 3 s.
- "Janky" is HWUI's deadline-based count; "legacy janky" is its older rule (total time over one frame interval).
  Telegram's legacy figure for scrolling is 93% because its frames take about 13 ms from intended vsync to completion
  yet still meet their deadline; the two rules must not be compared across apps.
- At 120 Hz a frame has 8.33 ms; at 60 Hz, 16.67 ms.

### 6.3 Results

Frame times in ms. The comparison that matters is Telegram against Pingogram non-debug.

| Interaction | App | Frames | Janky % (per-run range) | P50 | P90 | P95 | P99 | Worst-run P99 |
|---|---|---|---|---|---|---|---|---|
| Chat-list scroll | Telegram | 7,335 | 0.15 (0.1–0.4) | 13 | 16 | 16 | 18 | 20 |
| | Pingogram non-debug | 6,597 | 0.76 (0.6–0.9) | 6 | 9 | 9 | 11 | 12 |
| | Pingogram debug | 6,357 | 3.08 (1.7–7.6) | 7 | 12 | 15 | 29 | 48 |
| Open chat | Telegram | 376 | 10.37 (6.3–13.6) | 10 | 13 | 16 | 34 | 36 |
| | Pingogram non-debug | 347 | 8.65 (6.3–10.9) | 8 | 14 | 19 | 48 | 65 |
| | Pingogram debug | 365 | 20.55 (18.1–25.0) | 9 | 44 | 97 | 250 | 300 |
| Close chat (Back) | Telegram | 252 | 8.33 (4.9–21.2) | 6 | 12 | 15 | 29 | 42 |
| | Pingogram non-debug | 313 | 7.35 (3.5–14.0) | 6 | 10 | 18 | 40 | 40 |
| | Pingogram debug | 172 | 20.93 (17.1–32.4) | 10 | 36 | 101 | 109 | 113 |
| Open photo | Telegram | 534 | 5.99 (3.7–9.2) | 6 | 9 | 12 | 36 | 109 |
| | Pingogram non-debug | 572 | 4.72 (3.4–6.0) | 5 | 14 | 22 | 34 | 81 |
| | Pingogram debug | 575 | 7.48 (4.3–11.6) | 8 | 20 | 29 | 44 | 46 |
| Close photo | Telegram (4 runs) | 344 | 9.59 (4.6–15.1) | 8 | 14 | 17 | 21 | 26 |
| | Pingogram non-debug | 469 | 5.33 (4.2–6.4) | 10 | 20 | 24 | 32 | 38 |
| | Pingogram debug | 468 | 5.98 (5.3–6.4) | 10 | 25 | 31 | 48 | 61 |
| Open GIF | Telegram | 785 | 5.48 (2.5–15.2) | 5 | 9 | 10 | 14 | 21 |
| | Pingogram non-debug | 690 | 7.97 (4.3–12.3) | 5 | 10 | 11 | 21 | 22 |
| | Pingogram debug | 657 | 5.48 (4.5–6.9) | 7 | 9 | 16 | 42 | 57 |
| Close GIF | Telegram | 274 | 5.11 (3.7–5.6) | 8 | 13 | 16 | 23 | 27 |
| | Pingogram non-debug | 481 | 2.49 (2.1–3.1) | 10 | 18 | 19 | 34 | 42 |
| | Pingogram debug | 447 | 2.68 (1.1–4.5) | 9 | 12 | 17 | 48 | 101 |

Reading them:

- **Scroll.** Pingogram's frames are about twice as fast, but it misses five times as many deadlines (50 of 6,597
  against 11 of 7,335) and exceeds the 0.5% budget. This matches the committed baseline's over-32 ms frame (P3).
- **Open and close chat.** The janky share is similar; Pingogram's worst frames are longer (P99 48 and 40 ms against
  34 and 29 ms). F1 and F3 are the code-level causes.
- **Open and close photo.** Pingogram is slower through the body of both animations (P90 14 and 20 ms against 9 and
  14 ms). F2 and the per-frame remeasure of the viewer side are the candidates.
- **GIF.** Pingogram drops more frames on open (7.97% against 5.48%) and has longer frames on close (P90 18 ms
  against 13 ms). F8 is the candidate.
- **Debug build.** Unusable as a yardstick: one frame in five is janky when opening a chat, with frames up to 300 ms.
  It also bundles LeakCanary.

### 6.4 Limits of these numbers

- Five runs each; the per-run ranges overlap for the open, close and GIF janky shares, so only the scroll deadline
  misses and the percentile gaps named above are differences to act on.
- `adb` input, not a finger; `gfxinfo` counts only frames the UI toolkit drew, and each window includes idle frames
  after the animation, which dilutes percentages.
- No busy group chat was opened: the owner allowed Saved Messages only. A media-heavy group is the harder case and
  remains untested.
- A GIF (MPEG-4 animation) stood in for a video: no regular video was within reach in Saved Messages. Telegram was
  already playing it inline; Pingogram was not.
- The photo differed between the apps (different messages), and Telegram reopened Saved Messages at a saved position
  while Pingogram opened at the newest message.
- The two Pingogram builds use different settings (the debug app shows two-line rows and the Feed tab).
- In Telegram, five photo runs and one more were discarded: the taps had landed on a text message (its context menu)
  and on a sticker (its pack sheet). Both were dismissed with Back; nothing was selected, sent or changed.
- No Perfetto trace and no macrobenchmark was run, so no finding's *cause* is confirmed by measurement; the numbers
  show where the gaps are, the code shows why.
- Raw `framestats` dumps and the two scripts are in the session's scratch folder, not in the repo.

### 6.5 Repeating and extending the runs

```
adb shell dumpsys gfxinfo <package> reset
# perform one interaction
adb shell dumpsys gfxinfo <package> framestats > run.txt
```

Read `Total frames rendered`, `Janky frames`, and the 50th / 90th / 95th / 99th percentile lines. Parse the per-frame
table by header name, not position: the column set changed across Android versions.

What counts as smooth, as a working target (there is no official threshold for slow frames beyond Android vitals'
16 ms and 700 ms definitions):

| | 60 Hz | 120 Hz |
|---|---|---|
| Frame budget | 16.67 ms | 8.33 ms |
| Scroll: janky frames | ≤ 0.5% (the project's budget) | ≤ 0.5%, and no worse than Telegram on the same phone |
| Transition: P95 | ≤ 16 ms | ≤ 12 ms (Telegram's measured 12–17 ms) |
| Any interaction: P99 | ≤ 32 ms | ≤ 32 ms; no frame over 64 ms |

Next measurements, in order of value:

1. A Perfetto trace of open chat and Back in the non-debug build, to confirm F1 and F3 (frames between the `openChat`
   begin and end slices; the first frame of the pop).
2. A 120 fps screen recording of opening a 1,280 px photo, stepped frame by frame, to confirm F2.
3. `tools/perfetto/startup.ps1` and `StartupBenchmark` before and after P1.
4. `ChatListScrollBenchmark` with a trace of the frame over 32 ms (P3).
5. The same four interactions in a busy, media-heavy group the owner names, and with a regular video.
6. A scroll trace of a media-heavy chat for D1.

## 7. Fix plan

One PR per row, each under about 400 changed lines, in priority order. Titles follow Conventional Commits.

| # | Title | Modules | Findings | Notes |
|---|---|---|---|---|
| 1 | `fix(miniapp): delete left profiles when a Mini App opens` | `feature:miniapp`, `app` | P1 | Update `docs/adr/0044-mini-apps.md` if the behaviour differs from it |
| 2 | `perf(media): show the cached photo from the viewer's first frame` | `feature:media` | F2, F7, F13 | |
| 3 | `perf(chat): hold the conversation's enter until its messages are ready` | `feature:chat`, `core:ui`, `app` | F1 | Reuses the overlay's postpone; a timeout keeps a slow load from blocking the tap |
| 4 | `perf(chat): create sheet view models when their sheet opens` | `feature:chat` | F4 | |
| 5 | `perf(chats): compose less in the first frame of back from a chat` | `feature:chats`, `app` | F3 | The trimming first; hosting the conversation as an overlay is a separate, larger decision for the owner |
| 6 | `perf(chat): draw media bubbles without path clips` | `feature:chat`, `core:ui` | D1 | Goldens must not change beyond anti-aliasing |
| 7 | `perf(ui): cancel photo downloads that left the screen` | `core:ui`, `feature:chat` | P2 | |
| 8 | `perf(media): attach the video surface after the viewer's enter` | `feature:media` | F8, F10, F11 | |
| 9 | `perf(chat): grow the video note without resizing its surface` | `feature:chat` | F14 | |
| 10 | `perf(chat): pass state slices to the message list` | `feature:chat` | F9, F5, F12 (chats part separately) | |
| 11 | `fix(calls): put group call controls beside the video in landscape` | `feature:calls` | D2 | New goldens |
| 12 | `fix(chats): keep the header badge inside its button at large fonts` | `feature:chats`, `core:ui` | D4, D6 | |
| 13 | `fix(ui): fit the calling code field's label at large fonts` | `core:ui` | D7 | |
| 14 | `fix(settings): wrap account card buttons at large fonts` | `feature:settings` | D8, D12 (settings part) | Contacts and calls parts as their own small PRs |
| 15 | `perf(contacts): leave resting list rows transparent` | `feature:contacts` | D3 | One PR per module: also `calls`, `chats`, `chat` |
| 16 | `fix(contacts): cap the header actions at the content width` | `feature:contacts` | D5 | Confirm the intent first (§13.8) |
| 17 | `refactor(ui): add one connected choice row` | `core:ui`, then one PR per feature that adopts it | M3-04, M3-05 | |
| 18 | `refactor(ui): add opacity tokens for scrims and disabled content` | `core:ui`, then per feature | M3-03 | Follow with `build(detekt): flag alpha copies in feature code` |
| 19 | `fix(chats): use the conversation's poll bar in the feed` | `core:ui`, `feature:chats` | M3-01, M3-02 | |
| 20 | `refactor(chat): use the grouped menu for send options` | `feature:chat` | M3-06, M3-07 | |
| 21 | `perf(settings): map picker lists off the main thread` | `feature:settings` | P4, P8, P13, D10 | Split the lazy-list change if it passes 400 lines |
| 22 | `perf(chat): remember number formatters` | `feature:chat` (then `calls`, `profile`) | P6, P7, P11 | |
| 23 | `fix(settings): label custom click targets` | per module | M3-08, M3-09 | |
| 24 | `refactor(widget): share one set of widget tokens` | `app` | M3-10, M3-11 | |
| 25 | `docs(design): settle skeletons and segmented buttons` | docs | M3-05, M3-12 | |
| 26 | `chore(benchmark): split budgets by compilation mode` | `benchmark` | P3 | Touches `benchmark/budgets.json`: the owner's decision, not self-mergeable |
| 27 | `chore(app): ignore profile dumps in the repo root` | repo | P12 | |

PRs 1–3 are the three with a measured or start-up effect and should go first. Each performance PR should carry the
measurement that confirms its finding (§6.5) before and after.

## 8. Sources

- Compose Material 3 reference: https://developer.android.com/reference/kotlin/androidx/compose/material3/package-summary
  and release notes https://developer.android.com/jetpack/androidx/releases/compose-material3
- Material 3: https://m3.material.io/styles/motion/overview/how-it-works ·
  https://m3.material.io/styles/shape/overview-principles · https://m3.material.io/styles/typography/overview ·
  https://m3.material.io/foundations/usability/overview
- Telegram: https://telegram.org/blog/android-streaming · https://telegram.org/blog/autoplay ·
  https://telegram.org/blog/power-saving · https://core.telegram.org/api/files · the repository paths named in §6.1
- TDLib: https://core.telegram.org/tdlib/docs (classes `minithumbnail`, `downloadFile`, `localFile`, `getChatHistory`,
  `openChat`, `loadChats`)
- Frame timing: https://developer.android.com/tools/dumpsys#test-ui-performance ·
  https://developer.android.com/topic/performance/vitals/render ·
  https://developer.android.com/topic/performance/benchmarking/macrobenchmark-metrics ·
  https://perfetto.dev/docs/data-sources/frametimeline · AOSP `libs/hwui/JankTracker.cpp` and `FrameInfo.cpp` (the
  definitions of "Janky frames" and the current column set exist only in source)
