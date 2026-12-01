# Pingogram privacy policy

Pingogram is an open-source client for Telegram accounts, made by Kyra Labs. This policy says what the app does with
your data. It applies to every build: the ones on GitHub, Google Play, Samsung Galaxy Store and Huawei AppGallery.

## The short version

- Pingogram has **no server**. It sends your data only to Telegram, the service you sign in to, through Telegram's
  official library (TDLib), encrypted in transit.
- **Mini Apps**, off unless you turn them on, are bots' own websites: one you open loads from the bot's servers and
  gets what Telegram passes it (see "Mini Apps" below).
- The developer receives **nothing**: no analytics, no crash reports, no advertising identifiers, no tracking.
- Telegram's own privacy policy (https://telegram.org/privacy) covers what Telegram does with the data it receives.

## What goes to Telegram, and when

- **Your account**: your phone number when you log in, and your name, username, photo, bio and birthday when you set
  them.
- **What you send**: messages, photos, videos, voice messages, files, stickers, reactions and polls, when you send
  them. Secret chats are end-to-end encrypted on your device.
- **Calls**: one-to-one calls, and group calls you join by a link or that a call turns into, are end-to-end
  encrypted; their audio and video are streamed to the others and never stored. Sharing your screen in a call (Android
  asks you each time) sends it the same way, until you stop. Voice chats and live streams in groups and channels are
  not end-to-end encrypted: they go through Telegram's servers to everyone in them, and Telegram lets their
  administrators record them. Pingogram itself records nothing.
- **Your location**: only when you choose to send it in a chat. Pingogram never reads it in the background.
- **Your phone's contacts**: only if you turn on contacts sync (off by default). Then the names and phone numbers of
  your contacts are sent to Telegram when you turn it on, when you open Contacts and when you tap "Sync now". Turning
  it off deletes them from Telegram.
- **A push token** (Google Play build only): so that new messages can reach your phone while Pingogram is closed, the
  app registers a Firebase Cloud Messaging token with Telegram. Telegram encrypts each push for your device; Google
  only sees that something arrived. To make the token, Firebase creates a random installation ID on the phone and
  registers it with Google; logging out deletes the token, not this ID. The GitHub builds without Google services send
  no token.
- **A push address** (builds without Google services, only if you turn on "Push through UnifiedPush"): your push app,
  such as ntfy, gives Pingogram an address on its server, and Pingogram registers it with Telegram for each account,
  with a key made on your phone. Telegram sends a push there when a new message arrives; it only wakes Pingogram,
  which then fetches the message from Telegram. The push app's server (ntfy.sh by default, or a server you choose)
  sees when a push arrives and how big it is, not what it says. Turning it off or logging out removes the address
  from Telegram and from your push app.
- **A test push** (the same builds, only when you tap "Send test notification"): the one time Pingogram itself
  contacts a server that isn't Telegram's. It sends one push to your push app's server, at the address that server
  gave, over HTTPS, encrypted with your phone's key, holding nothing but random bytes, to check that the push comes
  back. Otherwise Pingogram talks only to Telegram, apart from the Mini Apps you open (below).

## Mini Apps

Some bots have a Mini App: their own website, which opens inside a Telegram app. Pingogram opens one only if you turn
on Settings → Chats → Mini Apps (off by default), and only when you tap a bot's button, its menu or "Open app", or a
link to it, after asking you the first time for each bot.

- A Mini App is the bot's website, made by the bot's developer, not by Telegram or Pingogram. It loads from the bot's
  servers and from whatever they load, sees what you type and tap in it, and gets what Telegram passes it: your name,
  username, profile photo, language and Telegram ID. What it does with them is up to the bot and its privacy policy.
- Pingogram sends it nothing else and sees nothing of what you do in it. Each account's Mini Apps keep their cookies
  and storage apart, on your phone, and logging out deletes them; on a phone whose WebView cannot keep them apart,
  they are deleted as each Mini App closes.
- Opening a link to a bot that Telegram adds to the attachment menu adds it to your Telegram account's attachment
  menu, only after you tap "Open".
- Android's WebView, which shows Mini Apps, sends Google no usage statistics from Pingogram. Its Safe Browsing stays
  on: where your phone has Google Play services, Android checks the addresses a Mini App loads against Google's list
  of dangerous sites by sending Google short hash prefixes of them; without Play services it does nothing.

## What stays on your phone

- Telegram's local database, encrypted with a key kept in the Android Keystore, and downloaded files.
- Your Pingogram settings, the passcode (stored as a salted hash) and your recent emoji.
- What the camera sees while you scan a QR code: it is decoded on the phone and dropped. In a video call, your camera's
  picture goes to the person you are talking to only, end-to-end encrypted, while your camera is on; it is not
  recorded or kept. A round video message is recorded only while you hold the record button, and goes only into the
  message you send.
- Diagnostic logs. "Send feedback" prepares a report on your phone (app version, device, Android version, the last
  crash, a log excerpt without message texts or phone numbers) that you can read and then share yourself, through
  Android's share sheet or a GitHub issue. Nothing is sent without you.

## Deleting your data

- Log out to remove everything Pingogram stored on the phone, or uninstall it.
- Delete your Telegram account at https://my.telegram.org/auth?to=delete (and, from a later version, in Settings);
  Telegram then deletes your messages and contacts.

## Children

Pingogram is not meant for children under 13, Telegram's minimum age.

## Contact and changes

Questions: open an issue at https://github.com/kyra-labs/pingogram-android/issues. Changes to this policy are made
in this file; its history is public.
