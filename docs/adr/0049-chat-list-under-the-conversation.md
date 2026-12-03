# 0049. The chat list under the conversation

- Status: accepted (owner, 2026-12-02)
- Concerns `app` (the Chats tab, `ChatsListDetail`, the navigation that opens chats), `core:ui` (a pane layer that
  keeps what it covers composed), `docs/PERFORMANCE.md` §4 and the smoothness audit's finding F3
  (`docs/audit/smoothness-audit-2026-12.md`).

## Context

On compact windows a chat opened from the chat list is a destination of its own (`composable<ChatRoute>`,
`ChatNavigation.kt`), pushed on the shared axis X. Navigation keeps only the saved state of the entry below, so Back
composes the whole Chats tab again (header, folder tabs, story rings, the visible rows) in the first frame of the pop or
of the predictive back gesture (F3; `docs/PERFORMANCE.md` §4 says so). On the owner's Galaxy S24 Ultra the first frames
of Back take 26–47 ms on today's code, all of them missing their deadline (comments on #1187); the audit measured
close chat at P95/P99 18/40 ms against Telegram's 15/29. Trimming that first frame (deferring rings and tabs by a frame)
measured 23–42 ms, not clearly better, and was dropped. The owner chose (2026-12-02) to keep the chat list composed
under the conversation instead, the option the audit names ("host the compact conversation so the list stays composed,
as was done for the viewer").

What exists today:

- The media viewer is an overlay destination (`core:ui` `OverlayNavigator`, drawn by `OverlayHost` above the
  `NavHost`). The entry below stays STARTED and composed, and is measured but not placed once the overlay is opaque
  (`CoverBelow`). Navigation's saved back stack restores it.
- On expanded windows the Chats tab is a `NavigableListDetailPaneScaffold` (`ChatsListDetail.kt`): the conversation is
  its detail pane, beside the list, with predictive back through the pane navigator, and threads step inside the pane
  (`rememberSeekableSteps`). Links can already open a chat "beside the list" by writing a request to the Chats entry's
  `SavedStateHandle` (`ChatsPaneNavigation.kt`). On compact and medium windows (one pane) the pane opener pushes
  `ChatRoute` instead.
- Everything opened from a conversation (profile, chat info and its pages, pinned messages, scheduled messages, threads
  in one pane, Mini Apps, the story viewer) is a `NavHost` destination; sheets are dialogs; only the viewer is an
  overlay.
- Chats are opened from about twenty places: the list (through `ChatTap`, which reads the messages ahead, #1178/#1179),
  notifications, conversation shortcuts and widgets (`navigateToChatAboveList`, which pops to the start and pushes),
  links, share targets, search, contacts, archive, profile, reminders, locked chats, the viewer's "Show in chat", and
  the conversation itself (another chat, the next channel).

## Decision

1. **The conversation opened from the Chats tab is its detail pane on every width.** On one pane, compact and medium
   windows alike (owner, 2026-12-02), the pane is drawn **over** the list rather than instead of it: `ChatsListDetail`
   lays the list and the conversation in a `core:ui` layer pair (working name `CoveringPanes`) in place of the
   scaffold's single-pane layout; on expanded windows nothing changes. The conversation is not an overlay destination:
   an overlay is drawn above the whole `NavHost`, so the profile, chat info, pinned messages and every other page pushed
   from a conversation would land under it, and the shell (which skips floating entries) would show the navigation bar
   over it. As a pane of the Chats destination, everything pushed from it is pushed above the Chats entry as today, and
   Back from those pages returns to the conversation with the list still under it.

2. **What covers what.**
   - `ChatTap` and the list's pane opener open the pane instead of pushing `ChatRoute` on one pane (the prefetch stays:
     the pane opens once the messages are ready, at most 150 ms).
   - Requests that today open "above the list" (notifications, conversation shortcuts, chat widgets, share targets, a
     link from outside the app) go to the Chats entry's pane, through the request `ChatsPaneNavigation` already writes
     for links beside the list, generalised to one pane. A chat opened this way at a cold start composes the list under
     it after the conversation's first frame, not with it nor only when Back starts, so the notification's open is not
     slower and its Back composes nothing either (owner, 2026-12-02).
   - Chats opened from anywhere else (search, contacts, archive, profile, reminders, locked chats, a chat from a chat,
     the next channel, the viewer's "Show in chat") stay pushed `ChatRoute` destinations: Back from them goes where the
     user came from, and none has the list below it.
   - A thread or topic opened in the conversation steps inside the pane, as on expanded windows today.
   - The floating navigation bar hides while the pane covers the list (`PingogramApp` follows the Chats entry's pane
     state as it follows the screen entry now).

3. **Back stack, predictive back, restore.**
   - Back with the pane open closes the pane (the pane navigator's `PopUntilCurrentDestinationChange`, as on expanded
     windows); a second Back leaves the Chats tab as today.
   - Predictive back is the conversation's own gesture: from its start the list is placed again and the conversation
     follows `predictiveBackPopExit` (90% and a fade on the slow effects spring) in a graphics layer, seeking with the
     gesture; a cancelled gesture covers the list again.
   - Process death restores the pane from the pane navigator's saved state (the chat id and its place), with the list's
     saved scroll position under it, as the expanded detail pane restores today; the conversation's view model is
     scoped to the pane entry as there.
   - A width change keeps the open chat: compact → expanded shows it beside the list, expanded → compact over it,
     without a navigation (today a pushed chat stays pushed on expanded windows). `rememberChatBesideList` and
     `twoPanes` then read the same breakpoint.

4. **The covered list costs no work** while the pane fully covers it:
   - **No layout or drawing**: the list layer keeps its last size and is neither measured nor placed (stronger than
     `CoverBelow`, which still measures), and its semantics and focus are cleared, as `OverlayHost`'s covered screen.
   - **No updates**: the list layer gets its own `LifecycleOwner`, held at CREATED while covered (owner, 2026-12-02; not
     STARTED, which would keep it current at the cost of work under the conversation), so its
     `collectAsStateWithLifecycle` collections stop; the view models' `WhileSubscribed(5_000)` flows then stop their
     upstreams and keep their last value. The layer returns to STARTED, and is placed, from the frame Back starts (the
     gesture or the button), so the rows catch up while the conversation still covers most of the list.
   - **Memory kept**: the list's composition (the visible rows, about 12–20, and the lazy list's prefetched ones), the
     header, folder tabs and story rings, and the bitmaps Coil already caches. Expected a few MB of heap; measured,
     not assumed (see Measurement), against `docs/PERFORMANCE.md` §1's 120 MB PSS budget.

5. **Enter and Back.**
   - Enter: the conversation slides in over the list on the shared axis X values the push uses now (`defaultSpatialSpec`
     and the effects fade), and the list does the matching outgoing part, both in graphics layers, so nothing
     recomposes per frame; the list stops being placed once the pane is fully in.
   - Back: the list is already composed; Back places it, the conversation leaves on `predictiveBackPopExit` (gesture)
     or the pop of the shared axis X (button), and the list's rows do not move or recompose. Target: no frame of Back
     composes the Chats tab.

6. **`docs/PERFORMANCE.md` §4** changes its rule from "coming back from a pushed screen composes the tab anew" to
   name this exception, as it names the viewer's overlay; `docs/ARCHITECTURE.md` (Navigation) describes the Chats
   tab's covering pane.

## Steps (each PR under about 400 changed lines)

1. **This ADR** (docs only).
2. **Measure first**: a `closeChat` trace section (Back pressed or gesture committed, to the list's first drawn frame)
   and a `CloseChatBenchmark` (frame timing and the section, both compilation modes) on today's code, so the change is
   measured against a baseline. Budgets and baselines (`benchmark/budgets.json`, `benchmark/baselines/`) are the
   owner's: the PR proposes none, and the owner records the S24 baseline.
3. **`core:ui` `CoveringPanes`**: the layer pair, the covered layer's lifecycle and its no-measure, no-place state, the
   enter and seekable exit in graphics layers; unit and Robolectric tests (the covered layer composes once, is not
   measured or placed while covered, is CREATED while covered and STARTED from Back's first frame, takes no focus).
4. **The Chats tab on one pane**: `ChatsListDetail` uses it, `ChatTap` and the pane opener open the pane, the
   navigation bar hides; tests: Back composes nothing in the list (`RecompositionCounter`, as
   `MediaViewerTransitionTest`), no row moves, a second tap is ignored, the tab's saved state survives a configuration
   change.
5. **Entry points and restore**: notifications, shortcuts, widgets, share targets and outside links open the pane;
   process-death restore and width-change tests; the cold-start deferral of the list.
6. **Docs and clean-up**: `docs/PERFORMANCE.md` §4, `docs/ARCHITECTURE.md`, the pushed path's leftovers on one pane.
7. **Re-measure** on the S24 (below) and report; if the targets are not met, the steps are reverted rather than kept.

## Measurement

- **The audit's framestats** on the S24 Ultra, non-debug build: `dumpsys gfxinfo reset`, open a chat from the list and
  Back with the button and with the gesture, five runs each, the frames of Back (today 26–47 ms, all missing their
  deadline). Success: Back's frames within their deadline in at least four of five runs, and close-chat P99 at or below
  Telegram's 29 ms.
- **`OpenChatBenchmark`**: `openChatSumMs` and its frame metrics no worse than 10% (`CLAUDE.md` rule 4c), as the list
  now stays under the opening conversation.
- **`CloseChatBenchmark`** (step 2): the `closeChat` section and frame timing against the step 2 baseline, idle and
  busy (below).
- **A busy case**: the same Back, framestats and `CloseChatBenchmark`, while messages arrive in other chats during the
  open conversation (a scripted sender, or a test account in active groups), so the covered list has updates to catch
  up on; the cost of that catch-up in Back's first frames is measured, not assumed, against the same deadlines.
- **Memory**: `ChatListIdleMemoryBenchmark`'s metrics (RssAnon, HeapSize) with a chat open over the list against the
  list alone, and `dumpsys meminfo` PSS within the 120 MB budget; the difference is reported in step 7.

## Consequences

- Back from a chat opened from the list stops composing the Chats tab; the list keeps its exact scroll position and
  state because it never left.
- The Chats destination grows: one pane now has the two layers expanded windows have side by side, and the navigation
  bar follows a pane as well as the back stack.
- The list's data stops while covered and catches up from Back's first frame: an unread count changed meanwhile can
  update during the Back animation instead of before it.
- Opening a chat from somewhere other than the list is unchanged, so two ways of showing a conversation remain (pane
  and pushed), as they do on expanded windows today.
- If the measurement does not show the gain, the change is reverted (step 7), as the trimming was.
