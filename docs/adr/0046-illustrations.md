# 0046. Illustrations for empty states, sign-in and feature pages

- Status: accepted (owner, 2026-11-29)
- Concerns `docs/DESIGN_SYSTEM.md` §4 (`MaterialShapes` uses), §6 ("Empty states"), §8 (imagery) and `EmptyState`
  (`core:ui`).

## Context

An empty state today is a `MaterialShapes` polygon in a container role with a Material Symbol on it, turning an
eighth of a turn every 6 s (§6). It is used about 60 times. Every empty screen looks the same except for its symbol,
and nothing explains a feature on the page that turns it on.

The owner asked on 2026-11-29 for flat illustrations, static and animated, wherever they help: empty states, sign-in,
and the pages that explain a feature. The owner had 49 scenes drawn from a brief, in three sets, in
`art/illustrations/`: our own artwork (CLAUDE.md rule 9).

- **Set 1:** 01–12, with sign-in as 10a, 10b and 10c. The main empty states, Welcome and sign-in.
- **Set 2:** 13–29. The tool pages' empty states, with 29 (the GIF and sticker panels) at the small size.
- **Set 3:** 30–47. Feature explainers at 120 × 120.

The style has three parts:

- **One focal object.** The dart from the logo, or one object, in the primary color.
- **Container-colored supporting shapes.** The `MaterialShapes` family: soft burst, cookies, pills.
- **A 2 px line in the on-surface color.** It is broken once, and its fill sits a little off the outline.

The artwork has no text: titles stay in the app, translated.

## Decision

1. **Illustrations replace the polygon and symbol.**
   - Every `EmptyState` shows a scene.
   - Welcome and three sign-in steps get a hero scene.
   - The feature pages in point 8 get an explainer at their top.
2. **The SVGs in `art/illustrations/` are the source**, like the logo in `art/` (§8):
   - One file per scene, its still frame.
   - `motion-spec.json` for every scene's motion.
   - `README.txt` with the export rules.
   - The app's code is generated from them by a script in `tools/illustrations/` into `core:ui`, never edited by
     hand. Changing an illustration means changing its SVG and generating again.
3. **Colors come from seven slots, each a color role**, so dynamic color, dark, AMOLED and high contrast follow on
   their own. No literal color is in the art or the code.

   | Slot | Role |
   |---|---|
   | `slot-primary` | `primary` (the focal object; never a person) |
   | `slot-primary-container` | `primaryContainer` (the soft shape behind the scene) |
   | `slot-secondary-container` | `secondaryContainer` |
   | `slot-tertiary-container` | `tertiaryContainer` |
   | `slot-surface-high` | `surfaceContainerHigh` |
   | `slot-line` | `onSurface` |
   | `slot-accent` | `tertiary` (sparkles, dots) |

4. **How it is drawn (`docs/PERFORMANCE.md`):**
   - Each scene's paths are parsed once (`PathParser`) and kept.
   - A scene is drawn in the draw phase, group transforms and path alphas read inside the draw block, so no frame
     recomposes. The colors are read from the scheme there too.
   - Fixed size: 240 × 180 dp, 320 × 200 dp for Welcome and sign-in, 120 × 120 dp for explainers. It is never wider
     than that, and shrinks, keeping its proportions, to a third of the height it has (landscape, 200% font scale).
   - Decorative: screen readers skip it, as the title says what it shows.
   - Mirrored in right-to-left layouts, except 16 (a clock) and 37 (a restore arrow): time keeps its direction.
5. **Motion (`motion-spec.json`, §5):**
   - The entrance is a spring, the motion scheme's `defaultSpatialSpec`.
   - Then the scene's loop plays twice and it rests on its still frame. Nothing moves forever, and an idle screen
     draws no frames.
   - The loops' easings are Material 3's easing tokens (emphasized, emphasized decelerate, standard, standard
     decelerate), defined once in `core:ui`'s `Motion.kt`, as `PredictiveBackEasing` is. The durations come from the
     file and follow the animator duration scale.
   - With reduced motion, the still frame shows at once, with no entrance.
   - The polygon's slow turn (§6) goes.
6. **Size:** together at most 0.5 MB of the APK (the SVGs are 163 KB), each scene at most 40 paths and 12 KB of
   source. The first implementation pull request measures the arm64-v8a APK before and after.
7. **Empty states.** Each screen takes its scene, and screens without one of their own take a shared one:

   | Scene | Screen (title string) |
   |---|---|
   | 01 | Chats tab, no chats (`chat_list_empty_title`) |
   | 02 | A conversation without messages (`chat_empty_title`); the chats' empty detail pane; a channel's direct messages with nobody writing (`direct_empty_title`) |
   | 03 | No search results, a filter that leaves nothing, a search hint; the settings' empty detail pane; a chat that is not found (`chat_not_found_title`); no pinned messages (`pinned_empty_title`); a profile's shared media tab with nothing of its kind (`profile_media_empty_*`) |
   | 04 | Contacts tab, no contacts (`contacts_empty_title`); a group without members to show (`chat_info_members_empty`) |
   | 05 | Waiting for network, where a screen shows it as its state |
   | 06 | Every error state ("Something went wrong", with "Try again"): the dart against a soft `Cookie4Sided`; media that is no longer available (`media_unavailable_title`); a Mini App page that failed or is not secure (`miniapp_failed_title`, `miniapp_insecure_title`) |
   | 07 | An empty chat folder (`chat_list_folder_empty_title`) |
   | 08 | Empty archive (`chat_list_archive_empty_title`) |
   | 11 | Catch-up done (`catch_up_empty_title`); a finished chat export |
   | 12 | Mentions & replies (`mentions_empty_title`) |
   | 13 | Drafts · 14 Unanswered · 15 Bookmarks · 16 Reminders · 17 Scheduled messages · 18 Birthdays |
   | 19 | Channel feed (`feed_empty_title`) · 20 Forum topics · 21 Snippets · 22 Keyword alerts · 23 Focus profiles |
   | 24 | Blocked users · 25 Notification exceptions · 26 Bookmark tags · 27 Recent calls |
   | 28 | Stories: a profile's stories and an empty story album, or none to pick; a story that cannot be shown (the story viewer's notices) |
   | 29 | The GIF and sticker panels, empty (`panel_gifs_empty_title`, `panel_stickers_empty_title`); Settings → Stickers and emoji's empty lists of sticker sets, emoji sets and masks |
   | 41 | A chat that cannot be exported (`chat_export_not_allowed_title`), besides the secret chat intro (point 8) |

   `EmptyState` keeps its title, body and action, and takes a scene in place of the polygon, symbol and colors.
8. **Welcome, sign-in and explainers.**
   - **Welcome:** 09 takes the mark's place. The wordmark stays. This changes board 23's Welcome, so the owner
     confirms it with this ADR.
   - **Sign-in:** 10a (phone number), 10b (code) and 10c (password) replace those steps' `Gem` badges. The other
     steps keep their badges, and the QR step keeps its frame.
   - **Explainers (120 × 120):** first on the feature's own page, centred above its first group, with the page's
     description under it where the page has one. The pages are:
     - 30 Privacy screen, 31 Muted words, 32 Notes and names on this phone, 33 Daily digest;
     - 34 Cleanup suggestions, 35 Listen to posts, 36 Proxies, 37 Backup and restore;
     - 38 Incognito keyboard, 39 Clean links, 40 Typing status, 42 Passcode lock;
     - 43 Two-step verification, 44 Active sessions, 45 Contacts sync, 46 Keep connected;
     - 47 Mini Apps (once ADR 0044's page exists);
     - 41: the secret chat's intro card, in place of its lock.
   - An explainer shows each time its page opens. It is no dismissable card: it explains the page, and costs about
     two rows' height.
   - Not placed yet (owner, 2026-11-30): 30, 32, 33, 35, 38, 39, 40, 45 and 46, whose features are switch rows or
     groups on another page rather than pages of their own, and 47. They wait for a later decision on a "What's
     this?" sheet for switch rows; until then nothing shows them.

## Consequences

- `docs/DESIGN_SYSTEM.md` changes with the code, each pull request for what it moves:
  - The first: §4's last `MaterialShapes` use becomes the shapes inside the illustrations, §6's "Empty states" row
    describes the scene and its motion, and §8 adds the illustrations to the owner's artwork, with the slots of
    point 3.
  - The others: the §6 and §13 rows that name a polygon and a symbol for their screen's empty state name its scene.
- One renderer, one generated file of path data and one set of easing tokens join `core:ui`. Golden tests cover every
  scene in light, dark and right to left, and the motion timeline gets unit tests.
- The work lands in small pull requests, each under the size limit:
  1. The generator, the renderer, the easing tokens and `EmptyState` taking a scene, with 03, 05 and 06.
  2. Set 1's screens.
  3. Set 2's screens.
  4. Welcome and sign-in.
  5. The explainers.
  6. Removing the polygon form of `EmptyState`.
- A new scene follows `art/illustrations/README.txt` (the export rules) and this ADR's slots. A screen that gets no
  scene of its own takes a shared one from point 7, never the old polygon.
