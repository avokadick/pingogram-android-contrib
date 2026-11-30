# TDLib integration

TDLib (https://github.com/tdlib/td, Boost Software License 1.0) is Telegram's official
cross-platform client library. It implements MTProto, encryption, secret chats, local storage,
file management and notifications. Pingogram never talks to Telegram servers except through it.

## Pinned version

- Pin an exact **commit SHA or tag** of `tdlib/td` in `gradle/libs.versions.toml` under
  `tdlib = "<sha>"` and in `.github/workflows/tdlib.yml` (`TDLIB_COMMIT`).
- Bump only in a dedicated PR titled `chore(tdlib): bump to <sha>` with the diff of `td_api.tl`
  summarized in the description.

## Build strategy

TDLib is not published as a ready-made Android artifact on Maven Central, so we build it once
per pinned commit in CI and reuse the AAR everywhere.

1. `.github/workflows/tdlib.yml` (manual `workflow_dispatch`, also on change of
   `TDLIB_COMMIT`) checks out `tdlib/td` at the pinned commit and runs the official Android
   example scripts in `example/android/` (`check-environment.sh`, `fetch-sdk.sh`,
   `build-openssl.sh`, `build-tdlib.sh`). Verify the exact script arguments against the README
   of the pinned commit; they take the SDK path, NDK version, OpenSSL dir, STL and API level.
2. Build with **NDK r28 or newer** so the 64-bit `.so` files (`arm64-v8a`, `x86_64`) are **16 KB
   page-size aligned** (verify with `llvm-readelf -l libtdjni.so | grep LOAD` → alignment `0x4000`;
   the workflow fails otherwise). `armeabi-v7a` stays 4 KB aligned: 32-bit devices only use 4 KB pages.
3. ABIs: `arm64-v8a`, `armeabi-v7a`, `x86_64`. Minimum API 26.
4. The workflow uploads `tdlib-<sha>.aar` (+ `SHA256SUMS`) as a workflow artifact **and**
   attaches it to a GitHub Release tagged `tdlib-<short-sha>` marked pre-release, so the app
   build can download it deterministically.
5. The build fetches that AAR by itself (`pingogram.tdlib` convention plugin, applied by
   `core/tdlib/build.gradle.kts`; logic in `build-logic/.../PrebuiltAar.kt`, shared with the call engine's AAR, `docs/adr/0015-call-media-engine.md`):
   - The expected SHA-256 is pinned in `gradle/libs.versions.toml` as `tdlibAarSha256` (copy it
     from `SHA256SUMS.txt` of the release). Until a release exists it is `"unpinned"` (version
     catalogs allow no empty value), and the build fails with instructions.
   - When `:core:tdlib` is configured, the AAR is downloaded from
     `https://github.com/kyra-labs/pingogram-android/releases/download/tdlib-<short-sha>/tdlib-<short-sha>.aar`
     if it is missing or does not match the pin, verified, and installed as `org.drinkless:tdlib:<sha>`
     in a file-based Maven repository, `core/tdlib/libs/maven/` (git-ignored; delete it any time).
     `settings.gradle.kts` declares that repository for the group `org.drinkless` only, and
     `:core:tdlib` has it as an `api` dependency. A repository rather than
     `files("libs/tdlib.aar")`, because AGP refuses direct local `.aar` dependencies in library
     modules when it bundles their AAR.
   - The check runs in a Gradle `ValueSource`: with the configuration cache, dependencies are
     resolved while the cache entry is stored, so the AAR must exist at configuration time, and
     Gradle obtains the value again before reusing an entry, so a deleted or modified AAR is
     restored even on a cache hit. Offline (`--offline`) the build fails instead of downloading.
   - `./gradlew :core:tdlib:fetchTdlib` does the same on demand (e.g. before going offline).
   - **Self-built AAR:** set the Gradle property `pingogram.tdlib.aar` to its path (absolute, or
     relative to the repository root), in `~/.gradle/gradle.properties` or with
     `-Ppingogram.tdlib.aar=…`. It is installed as `org.drinkless:tdlib:<sha>-local`, without
     download or checksum. A compile-only AAR without native libraries is enough to build and
     run the unit tests, but not to run the app.
6. Keep `android.useLegacyPackaging = false`; set
   `packaging { jniLibs { useLegacyPackaging = false } }`.

If the owner prefers, the AAR can instead be committed via Git LFS; document the choice in an ADR.

## Kotlin wrapper (`core:tdlib`)

```kotlin
interface TdlibClient {
    val updates: SharedFlow<TdApi.Update>          // every update, in order, never dropped
    val authState: StateFlow<AuthState>            // typed mirror of updateAuthorizationState
    val connectionState: StateFlow<ConnectionState>
    fun start()                                    // non-blocking, idempotent
    suspend fun <T : TdApi.Object> send(function: TdApi.Function<T>): TdResult<T>
}
```

`DefaultTdlibClient` (`@Singleton`, bound by `TdlibModule`) implements it:

- `send` wraps `Client.send` in `suspendCancellableCoroutine` and maps `TdApi.Error` to
  `TdResult.Failure(TdError(code, message))`. Cancelling only stops the wait: TDLib cannot cancel
  a request, and its late answer is dropped. `TdError.retryAfter` reads `FLOOD_WAIT_x` and
  `Too Many Requests: retry after x` for the countdown UI.
- Updates leave TDLib's thread at once: the callback puts them into an unbounded queue, drained
  in order by one coroutine on the `@Dispatcher(Default)` dispatcher. It applies `authState` /
  `connectionState`, then emits to `updates` (`MutableSharedFlow`, `extraBufferCapacity = 4096`):
  `tryEmit`, or, if slow collectors filled the buffer, log and suspend in `emit`. Updates are
  never dropped (losing one corrupts state), and TDLib's thread never blocks: it also delivers
  the answers to `send`, so blocking it while a collector awaits one would deadlock.
- `updates` has no replay: a repository that needs every update subscribes before `start()`.
- `start()` runs `Client.execute(SetLogVerbosityLevel)` before creating the client: 1 in release
  (`REQUIREMENTS.md` §6.2: ≤ 2: errors only), 3 in debug, and `SetLogStream` writes a rotating file
  (`filesDir/tdlib/logs/tdlib.log`; 1 MB in release, 10 MB in debug). It stays on the device: "Send feedback" shows its
  last lines, redacted, in the report the user shares themselves (`docs/TESTING_GUIDE.md`), labelled "errors only"
  only in release builds (`DiagnosticReport.logIsErrorsOnly`). Our own logs never contain `TdApi` objects (their
  `toString()` dumps everything, message text included) or user data; `AuthState.toString()`
  leaves payloads out.
- `org.drinkless.tdlib.Client` sits behind an internal seam (`TdlibNative` / `NativeClient`), so
  JVM unit tests drive `DefaultTdlibClient` without `libtdjni`. `TdApi` classes are plain Java
  and work in JVM tests, except their native `toString()`.
- `PingogramApplication.onCreate()` calls `start()`, so TDLib starts in the background before
  the first frame (`docs/PERFORMANCE.md` §2).
- The first account's client marks each step of its first start with an async trace section (`TdlibStartTrace`:
  `tdlib.create`, `tdlib.parameters`, `tdlib.open`, `tdlib.stepQueued`), which `StartupBenchmark` reports; the
  other accounts' clients, and the instances made after `Closed`, mark none.

## Parameters

Send on `AuthorizationStateWaitTdlibParameters`:

| Field | Value |
|---|---|
| `useTestDc` | `false` |
| `databaseDirectory` | `filesDir/tdlib/db` |
| `filesDirectory` | `filesDir/tdlib/files` (cache-clearable via `optimizeStorage`) |
| `databaseEncryptionKey` | 32 random bytes generated once, wrapped by an Android Keystore AES key, stored in `noBackupFilesDir` (see below) |
| `useFileDatabase`, `useChatInfoDatabase`, `useMessageDatabase` | `true` |
| `useSecretChats` | `true` |
| `apiId` / `apiHash` | `BuildConfig.TELEGRAM_API_ID` / `TELEGRAM_API_HASH` |
| `systemLanguageCode` | `Locale.getDefault().toLanguageTag()` |
| `deviceModel` | `"${Build.MANUFACTURER} ${Build.MODEL}"` |
| `systemVersion` | `"Android ${Build.VERSION.RELEASE}"` |
| `applicationVersion` | `"Pingogram ${BuildConfig.VERSION_NAME}"` |

`TdlibConfig` (api id/hash, version name, debug flag) comes from `:app`'s
`TdlibConfigModule`, which reads `BuildConfig`; `AndroidTdlibParametersProvider` builds the rest.

Each account has its own directories, key file and Keystore key (`AccountSlot`, `docs/adr/0031-multiple-accounts.md`):
the first keeps the names above (`tdlib`, `tdlib_database_key`, the alias `pingogram.tdlib.database_key`), so an
update moves nothing; the second uses `tdlib-1`, `tdlib_database_key_1` and `pingogram.tdlib.database_key.1`, and so
on up to four. `AccountStorage.delete` removes all of a slot's once its client is closed. TDLib's log is the process's,
so it stays in `tdlib/logs` for every account.

### Test servers (removed)

Versions up to 1.0.0 signed Telegram's test accounts in on its test servers for the stores' review (FR-A9 then).
Telegram's test servers no longer sign them in, and the stores' reviewers now use the demo
(`docs/adr/0034-demo-mode-for-store-review.md`), which has no TDLib instance. `AndroidTdlibParametersProvider`
deletes what an earlier version kept for the test servers (`filesDir/tdlib-test`, `noBackupFilesDir/tdlib_test_servers`
and the other slots' `-1`… and `_1`… ones) before it builds the parameters, and `AccountStorage.delete` removes them
with a slot.

### Database encryption key

`KeystoreDatabaseKeyProvider`: 32 random bytes from `SecureRandom`, encrypted with AES-256-GCM by
a key that lives in the Android Keystore (no user authentication, so TDLib can start in the
background) and stored as IV + ciphertext in `noBackupFilesDir/tdlib_database_key`, which is
never backed up or transferred. No crypto library: `security-crypto` is deprecated.

If the stored key can never be decrypted again (Keystore key deleted or permanently
invalidated, unreadable entry, file corrupt or encrypted with another key), a new key is
generated. TDLib cannot open the old database with it, so the database and files directories
are deleted and the user logs in again (secret chats are lost; there is no way around that).
Transient errors (IO, a busy Keystore) are thrown instead and never cost the session. If TDLib
still answers `SetTdlibParameters` with 401 (wrong key), the client discards key and database
once and sends the parameters again.

Options set via `setOption`:

- `notification_group_count_max` = 25 (TDLib's maximum) and `notification_group_size_max` = 10 (TDLib's default),
  by `TdlibNotificationRepository` at every `AuthorizationStateReady`. TDLib's notification engine stays off until the
  first is set; TDLib keeps both in its database, so from the next start on it restores the active notifications with
  `updateActiveNotifications` before any other notification update. 25 groups and a summary stay within the 50
  notifications Android shows per app.

Other useful options: `ignore_inline_thumbnails` (false), `use_quick_ack`, `prefer_ipv6`, `language_pack_id`.

### Secret chats

TDLib does all of their cryptography and accepts the secret chats other users start by itself: td_api.tl has no
function to accept one (`toggleSessionCanAcceptSecretChats` only lets a session refuse them all), so an incoming one
arrives pending, not outbound, and turns ready once the key is agreed. `createNewSecretChat(user_id)` starts one,
`closeSecretChat` ends it for both sides, and the self-destruct timer is `setChatMessageAutoDeleteTime`, which takes
any number of seconds in a secret chat (other chats: whole days up to a year). `secretChat.key_hash` is 36 bytes: two
bits per pixel, low bits first, for a 12 × 12 image of four colors, or its first 32 bytes as hexadecimal.

### Push notifications (`gms` only)

`registerDevice(deviceTokenFirebaseCloudMessaging(token, encrypt = true), [])` at every login and start while logged
in, and for each new FCM token; `processPushNotification(payload)` for each push (it may come before TDLib is fully
started). TDLib keeps the token, re-registers it at every start by itself and answers an unchanged registration
locally; it does not unregister on `logOut`, so the app deletes the FCM token instead. Telegram sends the pushes only
with the FCM credentials uploaded for the `api_id` at my.telegram.org, and only on the production DC
(`docs/adr/0004-push-delivery.md`).

With several accounts (`docs/adr/0031-multiple-accounts.md`), each account registers the one token with the other
signed-in accounts' user ids as `other_user_ids` and keeps the `pushReceiverId` it answers. A push goes to the account
whose id `getPushReceiverId(payload)` returns, asked of any account's client, or to every account when none matches
(before the registrations of a new process came back); the token is deleted only when the last account logs out.

### Reaction and poll-vote notifications

The pinned version cannot notify of reactions or poll votes, which is why Pingogram shows none (owner decision
2026-11-19: on hold until TDLib handles Telegram's reaction pushes; `setReactionNotificationSettings` still serves the
account's other apps):

- No notification for them: `NotificationType` is only `notificationTypeNewMessage`, `…NewSecretChat`, `…NewCall` and
  `…NewPushMessage`, and `NotificationGroupType` only messages, mentions, secret chat and calls, so
  `updateNotificationGroup` never carries a reaction or a vote.
- No push for them: no `PushMessageContent` is a reaction, a story reaction or a poll vote, and TDLib refuses
  Telegram's reaction pushes (`REACT_*`), so in `gms` nothing reaches the app while it is not connected.
- Only while connected (`foss` with Keep connected, `gms` while the app runs): `updateMessageUnreadReactions` (the
  chat, the message and each `unreadReaction`: its type, sender and `is_big`) and `updateMessageContainsUnreadPollVotes`
  (a count, not who voted). These are the unread badges' updates; nothing shows that the account's Everyone /
  My contacts / Nobody choice (`reactionNotificationSettings`) filters them.
- Nothing at all for reactions to the user's stories.

### Push notifications (`foss`, UnifiedPush)

With "Push through UnifiedPush" on (`docs/adr/0043-unifiedpush-for-foss.md`), each account registers
`registerDevice(deviceTokenWebPush(endpoint, p256dhBase64url, authBase64url), [])` with its own distributor endpoint
and key pair: no `other_user_ids`, so a push wakes only its account. An empty endpoint unregisters it, at logout or
when the switch turns off. A push is not decrypted or passed to `processPushNotification`: it only starts the account's
client, which connects and catches up (`connectionState` ready, no `hasPendingNotifications`) within the receiver's
9 s, or in expedited work after. `FLOOD_WAIT` on `registerDevice` waits and retries, a few times at most.

## Profile stories and story albums

What the pinned TDLib (`TdApi.java`, checked 2026-11-20) offers for a profile's Stories tab
(`StoryAlbumRepository`, `TdlibStoryAlbumRepository`):

| Need | Call | Returns |
|---|---|---|
| The stories a chat keeps on its profile | `getChatPostedToChatPageStories(chatId, fromStoryId, limit)` | `stories`: `totalCount`, `stories`, `pinnedStoryIds` (pinned first, then newest first; `fromStoryId` 0 for the first page) |
| The owner's other stories, not on the profile | `getChatArchivedStories(chatId, fromStoryId, limit)` | `stories` (the owner's own chats only; not used) |
| Pin stories at the top of the profile | `setChatPinnedStories(chatId, storyIds)` | `ok` (not used) |
| Put a story on the profile or take it off | `toggleStoryIsPostedToChatPage(storyPosterChatId, storyId, isPostedToChatPage)` | `ok` (not used) |
| A chat's albums | `getChatStoryAlbums(chatId)` | `storyAlbums`: `storyAlbum` (`id`, `name`, `photoIcon` or `videoIcon`) |
| An album's stories | `getStoryAlbumStories(chatId, storyAlbumId, offset, limit)` | `stories` with `totalCount`; also how an album's count is read (`limit` 1), as `storyAlbum` has none |
| Create an album | `createStoryAlbum(storyPosterChatId, name, storyIds)` | `storyAlbum` |
| Add stories to an album, or take them out | `addStoryAlbumStories` / `removeStoryAlbumStories(chatId, storyAlbumId, storyIds)` | `storyAlbum` |
| Rename an album | `setStoryAlbumName(chatId, storyAlbumId, name)` | `storyAlbum` |
| Reorder an album's stories, or the albums | `reorderStoryAlbumStories(chatId, storyAlbumId, storyIds)`, `reorderStoryAlbums(chatId, storyAlbumIds)` | `storyAlbum`, `ok` (not used) |
| Delete an album | `deleteStoryAlbum(chatId, storyAlbumId)` | `ok`; its stories stay |

A `story` says which albums hold it (`albumIds`) and whether it may join one (`canBeAddedToAlbum`).
`userFullInfo.hasPostedToProfileStories` and `supergroupFullInfo.hasPinnedStories` say whether a profile has
stories without reading them. td_api.tl sends no update for albums or profile stories: each screen reads them
when it opens, and again after the user changes them.

## Authorization state machine

```
WaitTdlibParameters ─▶ WaitPhoneNumber ─▶ WaitCode ─▶ WaitPassword? ─▶ Ready
          │                  │                 └──▶ WaitRegistration ─▶ Ready
          │                  ├──▶ WaitOtherDeviceConfirmation (QR) ─▶ WaitPassword? ─▶ Ready
          │                  └──▶ WaitEmailAddress ─▶ WaitEmailCode ─▶ WaitCode …
          └── LoggingOut ─▶ Closing ─▶ Closed (recreate Client, clear caches, go to Welcome)
```

- Modelled as a sealed `AuthState` in `core:tdlib`: one entry per `AuthorizationState` of the
  pinned TDLib version (some carry TdApi payloads for `core:data` to map), plus `Initializing`
  until TDLib reports its first state. `feature:auth` renders one screen per state. A TDLib bump
  that adds a state fails `TdApiFixturesTest` until `AuthState` and the fixtures cover it.
- `WaitTdlibParameters` is handled inside `TdlibClient`: it sends the parameters itself.
- On `AuthorizationStateClosed` the client creates a new `Client` (which starts again at
  `WaitTdlibParameters`) and resets `connectionState`. Repositories wipe their in-memory caches
  when they see `UpdateAuthorizationState(AuthorizationStateClosed)` in `updates` (`authState` is
  conflated and may skip `Closed`).
- Rate limits during auth (`FLOOD_WAIT_N`, `PHONE_NUMBER_FLOOD`) show a countdown screen.

## Updates we must handle from day one

`updateAuthorizationState`, `updateConnectionState`, `updateOption`,
`updateNewChat`, `updateChatPosition`, `updateChatLastMessage`, `updateChatReadInbox/Outbox`,
`updateChatUnreadMentionCount`, `updateChatDraftMessage`, `updateChatPermissions`, `updateChatMessageSender`, `updateChatNotificationSettings`,
`updateChatHasScheduledMessages`, `updateChatFolders`, `updateUser`, `updateUserStatus`, `updateBasicGroup`, `updateSupergroup`,
`updateSecretChat`, `updateNewMessage`, `updateMessageSendSucceeded/Failed`,
`updateMessageContent`, `updateMessageEdited`, `updateDeleteMessages`,
`updateMessageInteractionInfo`, `updateChatAction`, `updateFile`, `updateFileDownloads`,
`updateNotificationGroup`, `updateNotification`, `updateActiveNotifications`, `updateHavePendingNotifications`,
`updateUnreadMessageCount`, `updateUnreadChatCount`, `updateScopeNotificationSettings`,
`updateDefaultReactionType`, `updateContactCloseBirthdays`, `updateAvailableMessageEffects`, `updateStickerSet`,
`updateInstalledStickerSets`, `updateRecentStickers`, `updateSavedAnimations`, `updateMessageIsPinned` (pinned
messages), `updateForumTopicInfo`, `updateForumTopic` (forum topics, while a forum is observed),
`updateDefaultBackground`, `updateChatBackground` (wallpapers, "Backgrounds" below).

Unknown updates are ignored but counted in debug logs.

## Backgrounds

Chat wallpapers are the account's, synced to its other apps (owner decision 2026-11-20; `WallpaperRepository`,
`TdlibWallpaperRepository`). In the pinned TDLib:

- `background`: `id`, `is_default`, `is_dark` (suggested for dark theme), `name`, `document` (null only for fills and
  chat themes) and `type`, one of
  - `backgroundTypeWallpaper(is_blurred, is_moving)`: a JPEG; a blurred one is drawn downscaled to fit 450 × 450 and
    box-blurred with radius 12, by the app;
  - `backgroundTypePattern(fill, intensity, is_inverted, is_moving)`: a PNG or a vector pattern (MIME type
    `application/x-tgwallpattern`, a gzipped subset of SVG) over `fill`, `intensity` 0–100, `is_inverted` for dark
    themes. Its `document.thumbnail` is a PNG (`thumbnailFormatPng` exists for these alone). Pingogram fills patterns
    with the theme's colors and passes those as `fill` when it sets one, for the other apps;
  - `backgroundTypeFill(fill)`: `backgroundFillSolid`, `backgroundFillGradient(top_color, bottom_color,
    rotation_angle)` or `backgroundFillFreeformGradient(colors)` (3 or 4), colors 24-bit RGB. Shown, never offered;
  - `backgroundTypeChatTheme(theme_name)`: channels' chat themes only. Not drawn.
- The account's: `updateDefaultBackground(for_dark_theme, background)`, sent for each theme at start and on every
  change (null for none); `getInstalledBackgrounds(for_dark_theme)`; `setDefaultBackground(background, type,
  for_dark_theme)`, which answers the `background` set (`inputBackgroundRemote(background_id)` for one on Telegram,
  `inputBackgroundLocal(inputFileLocal)` to upload a JPEG wallpaper or a PNG pattern, null to create a fill);
  `deleteDefaultBackground(for_dark_theme)`. `searchBackground(name)` finds one by the name in a background link.
  Dimming in dark theme is not part of a default background: Pingogram keeps it on the device.
- A chat's own: `chat.background` (`chatBackground(background, dark_theme_dimming)`, 0–100) and
  `updateChatBackground`. `setChatBackground(chat_id, background, type, dark_theme_dimming, only_for_self)` works in
  private and secret chats with non-deleted users (and in boosted channels and groups, which Pingogram does not offer);
  for both people (`only_for_self` false) only with Telegram Premium, else Telegram refuses.
  `deleteChatBackground(chat_id, restore_previous)`; restoring belongs to a `messageChatSetBackground` service
  message, so Pingogram passes false. `setChatBackground` answers only `ok`, and `updateChatBackground` can wait
  until the user's full info reloads, so `TdlibWallpaperRepository` also takes the chat's background from each new
  `messageChatSetBackground(old_background_message_id, background, only_for_self)` (`updateNewMessage`; a new
  photo's background is known only there) set for both people or by the user (`message.is_outgoing`), never one the
  other person set for themselves alone, and shows a wallpaper already on Telegram as soon as it is set.
- A failed upload or download leaves the background there was: Pingogram changes nothing until TDLib answers.

## Compliance notes (must read)

- https://core.telegram.org/api/terms — third-party apps must not spam, must not hide
  sponsored messages in channels, must respect the privacy of users, and must identify
  themselves honestly.
- https://core.telegram.org/api/obtaining_api_id — one `api_id` per app; do not share it in
  public builds' source; it is embedded in the binary (unavoidable) but never in git.
- Avoid behaviour that looks like automation during testing (mass joins, scripted sends) —
  Telegram bans accounts and `api_id`s for this. Use the test DC and official test numbers
  (https://core.telegram.org/api/auth#test-accounts) for automated tests.
- New `api_id`s can be subject to stricter limits for a while; expect `FLOOD_WAIT` during
  development and handle it, do not retry in a loop.

## Testing without the network

`core:testing` provides `FakeTdlibClient`: `on(TdApi.GetMe::class) { … }` registers the answer
for a function class (handlers may suspend), `sent` records every request, `emit(update)` and
`emitAuthorizationState(…)` script updates, and `authState` / `connectionState` can be set
directly. `TdApiFixtures` builds TdApi objects (authorization and connection states, errors,
flood waits). Repositories and ViewModels are tested against them; only `connectedAndroidTest`
touches the real library (against the test DC).
