# 0043 — UnifiedPush for `foss`: Telegram's Web Push as a wake-up, through the user's distributor

Status: **accepted** (owner, 2026-11-29: Web Push as a wake-up only; Pingogram's own client of the protocol, no
connector library) · Date: 2026-11-28 ·
Milestone: v2.7.0, platform (owner decision 2026-11-28, `docs/ROADMAP.md`); follows `docs/adr/0004-push-delivery.md`,
"UnifiedPush for `foss`"

## Context

`foss` has no push: new messages arrive in the background only while TDLib's connection stays open, which on a phone
that freezes background apps means "Keep connected" and its foreground service
(`docs/adr/0003-keep-connected-foreground-service.md`), a notification that never goes away and a connection of
Pingogram's own all day. UnifiedPush lets the user pick a push *distributor* app (ntfy, NextPush, Sunup,
Conversations…) that keeps one connection for every app on the phone and hands each app the messages its servers
receive at a URL (the endpoint) the distributor gave it.

### What Telegram sends (https://core.telegram.org/api/push-updates, `account.registerDevice`)

- **Simple push, type 4** (`deviceTokenSimplePush(endpoint)`): "a simple PUT request with a `version=number` payload to
  the specified HTTPS endpoint every time a relevant message is received: upon receiving such a notification, clients
  should connect to the MTProto API and fetch updates" ("this push type can also be used by … UnifiedPush").
- **Web push, type 10** (`deviceTokenWebPush(endpoint, p256dh_base64url, auth_base64url)`): the endpoint and the
  client's P-256 key and auth secret; "payloads can also be encrypted using P-256 Elliptic Curve Diffie-Hellman", with
  a link to RFC 8291. The page names no encoding, VAPID key, TTL or urgency, and does not say what the decrypted body
  holds. Two implementations that receive it say Telegram encrypts with the **pre-RFC `aesgcm` scheme**
  (draft-ietf-webpush-encryption-04), with its `Encryption` and `Crypto-Key` parameters in HTTP headers, sent by
  `POST`, without VAPID (Mercurygram's `aesgcm-proxy` README and its client's `WebPushDecryptor`); UnifiedPush's
  `common-proxies` has a gateway for exactly that ("Appends WebPush AESGCM headers to the message body").
- **Credentials**: Telegram's page asks for uploaded credentials only for APNS and GCM ("application certificates
  (APNS) or an application key (GCM) must be specified in the application settings"); nothing for types 4 and 10.
  TDLib's general `DeviceToken` comment says "valid server authentication data must be uploaded at
  https://my.telegram.org". A Telegram-FOSS user reports type 4 working through ntfy with that app's `api_id`
  (Telegram-FOSS PR #715, "it works, but sometimes notifications are heavily delayed"). Pingogram's app page at
  my.telegram.org has push credentials only for FCM (set) and WNS, nothing for Web Push or UnifiedPush (owner,
  2026-11-29): there is nothing to upload.

### What TDLib does with it (tdlib/td master `fb93d53`; the pinned `TdApi` has the same types, checked with `javap`)

- `DeviceTokenManager.cpp`: type 4 sends the endpoint as it is; type 10 checks it and sends
  `{"endpoint":…,"keys":{"p256dh":…,"auth":…}}`. TDLib asks Telegram's own MTProto encryption of the payload (the
  `secret`, ADR 0004) only for FCM, APNS VoIP and Huawei; `deviceTokenWebPush` has no `encrypt`. Registrations always
  set `no_muted`, so muted chats send no push. TDLib re-registers at every start and answers an unchanged registration
  locally, as for FCM.
- `processPushNotification` reads FCM- and APNS-shaped JSON (`loc_key`, a `p` field it decrypts with the `secret`);
  `NotificationManager.cpp` has nothing for Web Push. A body that is not JSON (`version=…`) fails with 400. So neither
  type's push is for `processPushNotification`: a push only says "connect", and TDLib, once connected, fetches what is
  new and its notification engine shows it (`updateNotificationGroup`, rendered by `core:notifications` as today).

### Distributors (each one's server code, read 2026-11-28)

| Distributor | Accepts `PUT` (simple push) | Accepts `POST` (Web Push) | Notes |
|---|---|---|---|
| ntfy (ntfy.sh or self-hosted) | yes | yes | 4,096-byte limit; a `specialUse` foreground service keeps its connection, "even when your phone is in doze mode" |
| NextPush (Nextcloud) | no | yes | needs the user's Nextcloud server |
| Sunup (Mozilla autopush) | no | yes | needs `Content-Encoding` (accepts `aesgcm`) and a `TTL` header |
| Conversations (`up.conversations.im`) | no | yes | 4,096-byte limit |
| Prosody `mod_unified_push` | no | yes | 413 over 4,096 bytes |

Gotify's distributor is deprecated. So simple push reaches ntfy only, Web Push every distributor. **Not verified**:
whether Telegram sends the `TTL` header Sunup needs, and how large its Web Push bodies are.

### The connector library and the protocol

- `org.unifiedpush.android:connector` **3.3.6** (2026-11-18), **Apache-2.0**, minSdk 16. It depends on `kotlin-stdlib`
  and, at run time, **Google Tink 1.24.0** (the JVM build), which brings protobuf-java 4.33.6 and Gson 2.13.2: none of
  them Play services or Firebase (the `foss` build's `GoogleFree` check passes), but all `com.google.*` libraries.
  **Size before shrinking: about 5.3 MB** (the AAR 169,537 B, Tink 2,976,935 B, protobuf-java 1,886,534 B, Gson
  289,901 B); **after R8 not measured**. It merges `WAKE_LOCK` (for every API level; `foss` has it only to API 30), an
  exported `RaiseToForegroundService` and an exported receiver into the manifest.
- Tink is there to decrypt RFC 8291 (`aes128gcm`) messages; a message it cannot decrypt arrives with
  `decrypted = false`. Telegram's `aesgcm` is one of those, so for Pingogram the library's 5 MB of cryptography would do
  nothing.
- The protocol itself is small and public (https://unifiedpush.org/developers/spec/android/): the app broadcasts
  `org.unifiedpush.android.distributor.REGISTER` with a random token, identifying itself by an immutable
  `PendingIntent` (below Android 14) or `FLAG_SHARE_IDENTITY` (14+); it receives `NEW_ENDPOINT`, `MESSAGE` (1 to 4,096
  bytes), `UNREGISTERED`, `REGISTRATION_FAILED` and `TEMP_UNAVAILABLE` as broadcasts. "The distributor MUST raise the
  application to the foreground importance for 5 seconds when sending" a message (a temporary allow-list or binding
  the app's raise service). A UnifiedPush message is not on Android's list of exemptions for starting foreground
  services from the background (only high-priority FCM is), so what the app may do in those 5 s depends on that raise.
- The separate `embedded-fcm-distributor` artifact (Firebase inside the app) stays out of `foss`.
- unifiedpush.org's guidance (https://unifiedpush.org/developers/ux/): offer the choice during setup, show a
  distributor picker only when more than one is installed, leave the app's own package out of the list, and fall back
  to another method (here "Keep connected") when there is none.

## Decision

1. **Web Push (type 10) as a wake-up.** Each account registers `deviceTokenWebPush` with its own endpoint and the
   P-256 key and auth secret the phone generated; every message from the distributor means "connect", whatever its
   content: Pingogram does not decrypt it (the encoding is unverified, and a message anyone could post to the endpoint
   must not be trusted as content). Web Push reaches every distributor above; simple push only ntfy. If a phone test
   shows Telegram's Web Push failing on a distributor that accepts `PUT`, simple push becomes that distributor's
   fallback, decided then. This replaces ADR 0004's "start with `deviceTokenSimplePush`", written before the
   distributors' servers were read. Decrypting `aesgcm` to hand TDLib the content (fewer connections) is a later,
   separate decision.
2. **How a push becomes a notification.** The message's receiver starts the account's TDLib client if the process was
   dead, sets the network online and waits, within the distributor's window (`goAsync`, at most 9 s), until TDLib is
   connected and has no pending notifications; what is still open then continues in an expedited WorkManager job (no
   foreground service). TDLib fetches the updates and its notification engine posts them through `core:notifications`,
   exactly as with "Keep connected". Pushes arriving while a wake-up runs only extend it.
3. **Several accounts**: one UnifiedPush instance, endpoint and key pair per account slot, so a push wakes only its
   account; no `other_user_ids`. Logging out unregisters that instance and the token at Telegram (an empty token).
4. **The switch**: Settings → Notifications → "Push through UnifiedPush", `foss` only, off by default, in settings search
   and backed up (`notifications.unified_push`; the distributor choice itself is not backed up: it names an app on this
   phone). On: with one distributor it is used; with several, a picker (Material 3 Expressive radio list, Pingogram's
   own package left out); with none, the switch stays off and says why: "Needs a UnifiedPush distributor app, such as
   ntfy", with a button that opens ntfy's F-Droid page (a link the user taps). Distributor removed or `UNREGISTERED`:
   the switch turns off with a notice, and "Keep connected" is suggested. Once push is registered, "Keep connected"
   says it is not needed; both may stay on. Under the group, a footer: "Without Google's services, Pingogram needs a
   push app such as ntfy to hold the connection that wakes it for new messages. Install it once and keep its default
   server; nothing else to set up. Without one, use Keep connected instead. Its default server, ntfy.sh, passes on
   about 250 notifications a day for free." When the push address is on `ntfy.sh`, a row says that limit in plain
   words: muted chats don't count, and a self-hosted ntfy server, a paid ntfy.sh plan or "Keep connected" avoid it
   (owner, 2026-11-30).
5. **The protocol: Pingogram's own client, no connector library** (owner, 2026-11-29). A small client of the public
   Android protocol (version `AND_3`) in the `foss` source set, with tests: the registration broadcasts and their
   answers, a random connection token per account slot kept in Pingogram's settings, and a raise service for the
   distributor to bind. Each slot's Web Push key is a P-256 pair from Android's `KeyPairGenerator`, its private key
   stored encrypted by an AES-GCM key in the Android Keystore (Keystore P-256 keys agree on secrets only from Android
   12; minSdk is 26). Telegram's pushes are still not decrypted; the private key decrypts only the app's own test
   notification (point 4); the auth secret is 16 random bytes. No `WAKE_LOCK` is added (`foss` keeps it to API 30, for WorkManager). The connector's 5.3 MB (before R8)
   would bring RFC 8291 decryption Telegram's pushes cannot use and three `com.google.*` libraries into the
   Google-free build.
6. **Nothing Google in `foss`**: unchanged and enforced (`check<FossVariant>GoogleFree`); `gms` keeps Firebase
   (ADR 0004) and offers no UnifiedPush.
7. **Order of work**: first a debug-only spike (owner, 2026-11-29): the protocol client registers the first account
   with ntfy and Telegram (`deviceTokenWebPush`), and the owner checks on a phone that a message reaches the
   distributor while Pingogram is closed; if none arrives, the feature is not built. Then, each PR under the size
   limit: (1) the switch's setting and the protocol client with its tests;
   (2) registration with TDLib per account and the wake-up; (3) the settings UI, picker, no-distributor and
   removed-distributor states, with `PRIVACY.md`, `REQUIREMENTS.md` FR-N3 and §6.2, `docs/TDLIB.md` and `CHANGELOG.md`;
   (4) the manifest's receiver and raise service with `AppManifestTest`, merged by the owner, which turns it on.

## Battery

- With UnifiedPush, the phone keeps one connection for all its apps (the distributor's); Pingogram keeps none and
  runs only for a few seconds per push: a TDLib connection and its sync, then nothing. "Keep connected" instead keeps
  TDLib's connection and a foreground service up all day.
- Each push costs a wake-up and a connection, where FCM in `gms` carries the content and often needs none. Muted chats
  send no push (`no_muted`); a busy unmuted group sends one per message, coalesced while a wake-up is running. ntfy's
  own connection is a foreground service; that cost is the distributor's and shared with the user's other apps.
- Delivery under Doze depends on the distributor; ntfy says it delivers in Doze.

## Privacy

- Telegram's servers learn the endpoint (the distributor's server and a random path) and send each push there; the
  distributor's server (ntfy.sh, the user's own server, Mozilla's or Nextcloud's) sees when a push arrives for that
  endpoint and its size, and holds an encrypted body it cannot read. The distributor app talks to its server;
  Pingogram itself talks only to Telegram, with one exception (owner, 2026-12-01): "Send test notification" posts one
  push to the account's own endpoint, encrypted with its own key (RFC 8291), with Android's `HttpsURLConnection`. Only
  when the user taps it, only to the endpoint the distributor gave, HTTPS only under the unchanged cleartext-off
  network config, off the main thread with a 10 s timeout, and nothing sent but the encrypted test push, under the
  `User-Agent` "Pingogram" alone (no version or device). `PRIVACY.md` and `REQUIREMENTS.md` §6.2 name it.
- A forged message (anyone who learns the endpoint) can only make Pingogram connect and find nothing new.

## Left to the owner

- **The manifest PR**, merged by the owner: an exported receiver for the distributor's broadcasts (it acts only on a
  connection token it issued), the exported raise service, and a `<queries>` entry for
  `org.unifiedpush.android.distributor.REGISTER` so Android 11+ shows Pingogram the installed distributors; no
  permission.
- **Phone tests** before the release that carries the switch: ntfy, NextPush and Sunup at least, each with a push in
  Doze, a killed process and two accounts.

## Consequences

- `foss` users can have notifications without Google and without "Keep connected", if they install a distributor.
- A wake-up is slower than FCM's content push by a connection's time; "Keep connected" stays for users without a
  distributor.
- Nothing changes in `gms`.
- ntfy.sh's free tier passes on about 250 notifications a day; Telegram gets its refusal, not Pingogram, so the app
  cannot see it. "Send test notification" lets the user check, on tap, for the network the phone is on now.

## Sources

- Telegram, push updates: https://core.telegram.org/api/push-updates ; `account.registerDevice`:
  https://core.telegram.org/method/account.registerDevice ; TDLib `td_api.tl` (`deviceTokenSimplePush`,
  `deviceTokenWebPush`, `processPushNotification`): https://github.com/tdlib/td/blob/master/td/generate/scheme/td_api.tl
- TDLib source: https://github.com/tdlib/td/blob/fb93d53452290a7d3baa471e0e527e2a81e3411d/td/telegram/DeviceTokenManager.cpp ,
  https://github.com/tdlib/td/blob/fb93d53452290a7d3baa471e0e527e2a81e3411d/td/telegram/NotificationManager.cpp
- UnifiedPush: Android spec https://unifiedpush.org/developers/spec/android/ , UX https://unifiedpush.org/developers/ux/ ,
  distributors https://unifiedpush.org/users/distributors/ , connector https://codeberg.org/UnifiedPush/android-connector
  and https://repo1.maven.org/maven2/org/unifiedpush/android/connector/3.3.6/connector-3.3.6.pom ,
  common-proxies https://codeberg.org/UnifiedPush/common-proxies
- Distributors' servers: ntfy https://github.com/binwiederhier/ntfy (`server/server.go`), https://docs.ntfy.sh ;
  NextPush https://codeberg.org/NextPush/uppush (`appinfo/routes.php`); autopush-rs
  https://github.com/mozilla-services/autopush-rs ; Conversations' up https://codeberg.org/iNPUTmice/up ; Prosody
  https://hg.prosody.im/prosody-modules/file/tip/mod_unified_push
- Telegram's `aesgcm`: https://github.com/Mercurygram/aesgcm-proxy , https://github.com/Mercurygram/Mercurygram ;
  Telegram-FOSS PR #715: https://github.com/Telegram-FOSS-Team/Telegram-FOSS/pull/715 ; Monogram (simple push "depends
  on the distributor accepting PUT"): https://github.com/monogram-android/monogram
- Android, background foreground-service starts: https://developer.android.com/develop/background-work/services/fgs/restrictions-bg-start
