# Changelog

All notable changes to Pingogram are documented here. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/) and the project uses
[Semantic Versioning](https://semver.org/).

The release workflow copies the section for the tagged version into the GitHub Release notes,
so keep headings exactly in the form `## [X.Y.Z] - YYYY-MM-DD`.

## [Unreleased]

### Added
- Mini Apps: bots' own websites open in Pingogram from their buttons, their menu, "Open app" on their profile and
  their links, once you turn on Settings → Chats → Mini Apps (off by default). The first time for each bot, Pingogram
  says whose website it is, what Telegram gives it and where its privacy policy is. A Mini App opened from a bot's
  keyboard button sends its answer back to the bot once, and Mini Apps reach their bot's server through Telegram.
  When a Mini App asks whether its bot may message you and it can't yet, Pingogram asks you, and only "Allow" lets it.
  When a Mini App asks for your phone number, only "Share" sends it, as your contact in the bot's chat. A Mini App can
  switch to its bot's inline mode: it closes, and "@bot query" waits in the message field of its chat, or of a chat
  you pick, never sent by itself. When a Mini App asks for a file, you pick it in Android's photo or file picker, and
  only the files you pick reach it. A Mini App can offer a message its bot prepared: Pingogram shows it with the
  chats it may go to, and sends it only to the one you pick, after you tap "Send". When a Mini App asks for your
  location, Pingogram asks you once for that bot, and only "Allow" lets it get your location, once per request, while
  it's open. You can change your answer from the Mini App's ⋮ menu → Location.
- Without Google's services: Settings → Notifications → Push through UnifiedPush wakes Pingogram for new messages
  through a push app such as ntfy, instead of keeping a connection open.
- Settings → Notifications → Send test notification checks that push notifications reach you on your current network.
- Theme → Chat wallpaper colors: the whole app takes its colors from your chat wallpaper, in light and dark theme,
  for the account you are using.
- With Telegram Premium, the emoji panel lists your emoji packs after your recent emoji: tap a custom emoji to put
  it in your message.
- Tap a custom emoji in a message to see its pack, and add it from there. Settings → Stickers and emoji → Open emoji
  packs from messages turns this off.
- Notes and names on this phone: on the info page of a group, channel or bot, or the profile of someone who isn't
  your contact, give the chat your own name, which search finds and the chat list, the conversation, notifications,
  the forward and share sheets and the home-screen widgets show, and a private note. Only your phone and your backups
  keep them; Settings → Chats can turn them off.
- Muted words: in groups, messages with words or phrases you choose collapse into a line you tap to show, and the chat
  list, forum topics, notifications, widgets, reply quotes and the pinned bar say "Message with a muted word" instead
  of their text. Never your own messages, ones that mention or reply to you, channels or ads. Turn it on in Settings → Chats → Muted words.
- Unanswered: a button at the top of Chats lists private chats where the other person wrote last and you haven't
  answered for 3 days, with Reply and Dismiss. It never sends anything; Settings → Chats sets the days or hides it.
- Daily digest: one quiet notification each morning with your unread chats, mentions and the day's reminders across
  your accounts; a tap opens Catch-up. Turn it on and choose its time in Settings → Notifications.
- Cleanup suggestions: Settings → Chats → Cleanup suggestions shows, one at a time, chats you haven't opened on this
  phone for 3 months (or 1, 6 or 12), to mute, archive, leave or keep. Nothing happens unless you choose it.
- Privacy screen: Settings → Privacy and security → Privacy screen blurs message text and photos in chats until you
  tap one, for reading in public, and keeps message text off the home-screen widgets. It stays on until you turn it
  off.
- Listen to posts: "Listen" in a message's menu, and "Listen to unread posts" in a channel's menu, read them aloud with
  a voice on your phone, at your voice message speed, without marking anything read. It stops when you leave the
  chat; Settings → Chats can turn it off.
- Proxies: every account uses the same proxies, a new one included; scanning a proxy's QR code opens it; "Test all"
  sorts your proxies by speed; and "Switch to a working proxy" (off by default) moves every account to your quickest
  other proxy when the one in use stops connecting, and says which.
- GIFs play by themselves in the chat, muted and looping, once they have downloaded; a few at a time, the rest showing
  their picture. Power saving's "Stop autoplay" and Android's "Remove animations" keep them still.

### Changed
- On tablets and unfolded phones, the rows of Chats and Contacts line up with the tab's title, as Settings' do.
- The bars at the top of a conversation (pinned messages, voice chat, translate, scheduled messages, the welcome
  pack and the chat's suggestions) float over the messages in one stack, as the composer does: the messages and the
  wallpaper scroll under them, and the list keeps its place as a bar comes and goes.
- A chat opens with its messages already in place as it slides in, rather than laying them out in the middle of the
  slide.
- Scrolling a chat full of photos, videos and albums is smoother.
- Photos you scroll past before they have loaded stop downloading, so the ones on screen come sooner and less data
  is used; scroll back and they continue where they stopped. Photos you saved keep downloading.
- A photo you saw in the chat opens sharp from the start, without turning blurry while it grows into the viewer.
- Videos open more smoothly, and the photo or video beside the one you opened is ready when you swipe to it.
- A round video message grows into the chat more smoothly as it starts playing.
- Empty screens, errors, the Welcome screen and the sign-in steps show illustrations, animated briefly when they
  appear. The store reviewers' demo now opens by pressing and holding that picture on the Welcome screen. Muted
  words, Cleanup suggestions, Proxy, Backup & restore, Passcode lock, Two-step verification and Devices open with a
  picture of what they do, and a secret chat's opening card shows one in place of its lock.
- Bot keyboards now also show in forum topics and threads, when the bot sent its keyboard there; what its buttons
  send goes into that topic or thread.
- Cleanup suggestions go over your chat list off the main thread, so the page stays smooth on accounts with many
  chats.
- New chat and a bot's "choose people" button list your contacts without first setting up a chat with each of
  them: a contact's chat is made when you open it.
- Settings → Stickers and emoji: the page of your custom emoji sets is now called Emoji packs.
- Animated stickers kept ready to play are limited by the memory they take rather than by their number, so packs
  of large stickers take less memory.
- New messages take less work: keyword alerts check each one without starting a task for it, and an account's
  notification summary is posted again only when its count or name changes.
- Someone going online or offline no longer makes the contact pickers (Start a call, Add people, a story's
  Selected people), the home-screen widgets, reactions, poll voters, bot commands, scheduled and pinned messages,
  topics, recent calls, story viewers, the media viewer, Catch-up, Unanswered or Cleanup redo their work, and the
  pickers filter off the main thread.
- Drafts and Unanswered no longer load your whole chat list: Unanswered stops at chats older than 30 days, and
  Drafts loads more as you scroll to its end.
- Opening and leaving a video call no longer holds up the call screen while its video is set up and taken down.
- The Feed tab shows the channel posts already on your phone at once, then the newest ones as they arrive.
- The emoji panel scrolls with less work: each emoji is laid out once and kept.
- A video that plays while it downloads takes far less memory, and a video your phone's first decoder can't play
  tries the next one instead of failing.
- While a message's menu is open, the stickers, custom emoji and typing dots behind its blur hold still, so the phone
  no longer redraws the blur for every frame they move.
- Lists with group and channel photos, and messages with custom emoji, take less work to draw while they scroll.
- Conversations with many photos, videos and stickers do less work for each of them while they scroll.
- Rotating the phone, folding or unfolding it, resizing the app's window and switching dark mode no longer reload the
  app: what is on screen stays where it was, and the colors change smoothly.
- Returning to the app after Android closed its screen opens it sooner: the theme and privacy settings stay in memory
  instead of being read again.

### Fixed
- Reply quote cards now fill the bubble's inner width in text and media bubbles (capped to the media's width in media
  bubbles).
- Links tapped in dialogs and sheets get the same handling as elsewhere: Pingogram's own links open in the app,
  and others lose their tracking parameters when that setting is on.
- With large text, the phone number's calling code and number sit one above the other, so "Code" is never cut in
  two.
- Custom emoji from your emoji packs show in the emoji panel as soon as their pack loads, instead of only
  after you tap each one.
- The Feed tab in the chat list's folder bar now keeps the design system's gap before the first folder tab instead of
  touching it.
- A Mini App's consent dialog offers a bot's privacy policy only when it is a web address, and says so when no
  browser can open it instead of crashing.
- Replying from a Conversation widget to a locked chat asks for the passcode first, and shows nothing of the
  chat until it is opened.
- With several accounts, pictures and animated stickers come from the account on screen, and the account
  switcher shows each account's own photo, instead of another account's file with the same number.
- With large text, the mentions and archive counts on the Chats header's buttons stay whole and leave their icon
  in view.
- On tablets and unfolded phones, Contacts' Invite, My QR and Scan buttons line up with the list below them instead
  of stretching across the window.
- Round video messages show their picture while they play, growing to the chat's width, instead of playing only
  their sound behind a still circle.
- Notifications you swipe away no longer come back a few seconds later, and swiping away the summary keeps all of
  them away.
- A chat you swiped away shows only its new messages when the next one arrives, not the ones you swiped away again.
- Opening a channel that reposts photo albums no longer crashes.
- Opening a chat whose messages are dated out of order (such as imported history) no longer crashes.
- A birthday reminder moves with its contact's birthday when they change it.
- An account that logged out but whose connection never finished closing no longer stays on the phone: after 30
  seconds its data is deleted anyway, and its place is free for another account.
- "Remove tracking from links" now also cleans captions, shared files' captions and edited messages, and leaves
  links in code exactly as you wrote them.
- Calls: starting, answering or adding people to a call carries on when you leave the call screen; leaving a group call
  while it connects no longer leaves you in it; and a video call you start keeps its camera when the app is in the
  background.
- Unanswered no longer lists Telegram's own accounts, such as the one that sends login codes.
- Ending a call or leaving a voice chat right as it started no longer closes the app.
- A damaged animated sticker or custom emoji no longer closes the app, and no longer keeps other stickers from
  playing: it stays still instead.
- An account whose logout was cut short, as Android closed the app, no longer leaves what it kept on the phone: it's
  deleted the next time the app starts.
- Incognito keyboard now also covers a voice chat's comment field and its "Add people" search.
- Messages you selected stay selected while you scroll far away from them, so Delete, Forward and the other actions
  take every one of them instead of only those still near.
- A zoomed-in photo stays on the part you were looking at after rotating the phone, and the status and navigation bar
  icons stay readable when dark mode switches while a photo, video or story is open.
- The Conversation widget keeps showing a chat's newest messages, and new ones as they come, while you read far back
  in that chat in the app.
- A downloaded document or song in a conversation no longer shows its download button for a moment while you scroll.
- A message's menu opens at once again on a long press: "Translate" joins it once your phone has told the message's
  language, instead of the menu waiting for that.
- The daily digest and birthday reminders no longer go missing when Android held them past their time, for example
  while the phone slept: they still come once Android lets them.
- The daily digest and birthday reminders come after the phone restarts without opening the app first. The app now
  asks Android to tell it when the phone has started.
- With large text, Settings' account card shows "Edit profile" whole, with "QR code" under it, and About's two buttons
  go one under the other when they don't fit side by side.
- In a voice chat with the phone turned sideways, the controls move to a card beside the videos and participants,
  instead of covering half of them.

## [2.5.1] - 2026-12-02

### Removed
- Android Auto (the Play services build): message notifications no longer show in the car, so Pingogram can stay on
  Google Play. Notifications on the phone and on Wear OS watches are unchanged.

## [2.5.0] - 2026-11-25

### Added
- Links you send and open lose their tracking parameters, such as utm_source and fbclid: Settings → Privacy and
  security → Remove tracking from links, on by default.
- Incognito keyboard: Settings → Privacy and security asks your keyboard not to learn from what you type in
  Pingogram; secret chats always ask.
- Add contact has a "Share my phone number" switch, off unless you turn on "Share my phone number with new
  contacts" in Settings → Privacy and security → Contacts; the chat bar's "Add contact" follows that setting.
- Folder tabs can leave out their unread counts: Settings → Chat folders → "Unread counters".
- Send silently by default: Settings → Chats → Messages; touch and hold Send to send one with sound.
- Confirm bot commands: Settings → Chats → Messages asks before a command from a bot's menu is sent.
- Undo and redo in the message box's menu; Settings → Chats → Messages can leave them out.
- Save to Downloads and Unpin for several selected messages at once.
- What a double tap does, for messages you received and for your own: react, reply or nothing.
- Chats see when you're typing, recording a voice or round video message, or sending a photo, a video, a file or a
  voice or round video message, until you send it or leave the chat; turn it off with "Send typing status" in
  Settings → Privacy and security.
- Drafts: while a chat has an unsent draft, a button in the Chats header opens every draft on one page, newest
  first; Settings → Chats → "Drafts button" can leave it out.
- Birthdays: when a contact's birthday is near, a row on the Contacts tab opens them all, with "Remind me" to be
  reminded on the day and "Add to calendar"; Settings → Privacy and security → Contacts → "Birthdays" hides the row.
  Birthday reminders go into your backups and come back when you restore.
- Compact chat list: Settings → Chats → "Compact chat list" shows smaller pictures and one line per chat, the
  message after the name, so more chats fit.

### Changed
- Animated stickers keep their pace on a busy phone, several decode at once, and one that scrolled away no longer
  waits for its turn to play; blurred wallpapers are made with a fraction of the work, and the media viewer decodes
  photos at most 2048 px unless the screen shows them larger.
- Someone going online or offline no longer makes an open chat, the contacts, profiles' members, the story viewer
  or the share sheet redo their work: they follow names and photos, and only the statuses they show.
- In a chat, the quote of each replied message of a newly loaded page shows as soon as it is found, those found
  together in one redraw; one that waits for the connection no longer holds back the others.
- In a chat, a file downloading or a photo or file being sent redraws only its own message as it moves along.
- A long chat keeps at most 300 messages in memory while you scroll through it, loading the rest again as you come
  back to them, and a message's menu opens without waiting for the device to look for dates and addresses in it:
  "Add to calendar" and "Open in maps" join it once found.
- Photos, avatars and files already on the device show again without asking for them first, and a download's progress
  wakes only what shows that file.
- The chat list does less work as chats change: a changed row no longer redraws the header or the folder tabs, rows
  that did not change are recognised without being rebuilt, and the story rings follow their chats in one place.
- In light theme, messages you receive sit on a bubble a step deeper than the background, so they no longer blend into it.

### Fixed
- A chat with a photo wallpaper opens without decoding the photo again for its top bar's blur: the blurred copy made
  the first time is kept.
- A call that ended just as it started, or whose caller took a while to look up, no longer closes the app: the call's
  notification shows at once and fills in its name and photo as they come.
- A call that ends while it is still connecting no longer leaves the microphone on, and closing a voice chat's screen
  while it joins no longer leaves it stuck at "Joining".
- Calls connect more reliably: what the other phone sends to set up the call reaches it in the order it was sent.
- Adding an account just after another one logged out no longer signs in to the account that is leaving, whose
  data was then deleted.
- With more than one account, Pingogram opens without waiting for the other accounts to start: they start in the
  background.
- The GIF panel no longer closes the app when a search's next page, or your saved GIFs, repeat a GIF: each shows once.
- A malformed animated sticker shows nothing instead of closing the app, and the QR scanner says the camera is
  unavailable instead of closing the app where the camera cannot start.

## [2.4.0] - 2026-11-23

### Added
- One wallpaper page for Chat appearance → Wallpaper and a private chat's "Wallpaper for this chat": a large preview
  of the conversation, the whole page in the colors the conversation will take from the wallpaper you pick, your
  theme's colors and Telegram's wallpapers and patterns in one grid, "Choose a photo" (sharp at your screen's size),
  blur for photos and dimming in dark theme (30% to start). Nothing changes until you tap Apply, and "Reset to
  default" goes back to your theme's colors. Your account's wallpaper is saved to your Telegram account for light and
  dark theme apart, so your other Telegram apps show it too; a chat's is for you or, with Telegram Premium, for both
  of you.
- A chat with a photo or a colors wallpaper takes its colors from it: bubbles, links, the message box and its buttons
  match the wallpaper, in light and dark theme and with high contrast. Other chats keep your color theme.
- Make story albums on your own profile: Stories → New album, name it, pick its stories. In your own album, the ⋮ menu
  renames it, adds or removes stories, or deletes it (its stories stay on your profile).
- With a keyboard, the arrow keys move between the Feed's posts and Enter opens one; each post has a More button,
  and the Menu key opens its menu too.
- Chats show the wallpaper set for your Telegram account, for light and dark theme, and a chat's own wallpaper when
  either of you set one: photos, patterns in your color theme's colors, and colors.
- Profiles and channel info have a Stories tab: the story albums, each with how many stories it holds, above the
  stories kept on the profile with their dates. Tap a story to watch from there, or an album to open it.
- In a forum topic you have read, pull up past the newest message to open the next topic with unread messages.
- Back up what Pingogram keeps only on this phone: Settings → On this phone → Backup & restore writes your settings,
  bookmarks, reminders, keyword alerts and snippets into one file, encrypted with a password you set, in a folder you
  choose.
- Restore a backup there with "Restore from file": after its password, see what it holds, then restore the settings
  and your account's bookmarks, reminders, keyword alerts and snippets, merged with those already on this phone.
- After signing in, the chat list offers to restore your latest backup, or, on a new phone, to pick a backup file.
- Backups can write themselves: Backup & restore → Back up automatically, Off, Daily or Weekly (Weekly once you pick a
  folder). They run while the phone charges or its battery isn't low, use the password of your last Back up now, and
  keep the newest 3 files in the folder.
- Snippets: save texts you often write in Settings → Chats → Snippets, each with a one-word name, and
  reorder, edit or delete them there. They stay on this phone.
- In a chat, type / and the start of a snippet's name to insert its text, or pick one with "Insert snippet" in the
  message field's menu; it is never sent until you tap Send. In chats with bots, their commands are suggested first.
- Mentions & replies: a page, opened from the Chats tab's header, of the messages that mention you or reply to
  you, unread ones first; each opens its chat at the message.
- Feed: with two or more channels, a Feed tab starts the folder tabs and opens the newest posts from the channels you
  follow as one list, unread ones first. A post counts as read once you have seen it for a second, as in the
  channel, and "Open in channel" opens it there. Hide the tab in Settings → Chat folders → "Show Feed tab".
- On tablets and other wide windows, the Feed opens in the chat list's place, and a post opens its channel beside it,
  outlined while its channel shows.
- Search in the Feed finds posts in your channels, only in the channels the Feed's filter shows while it is on, and
  opens a post in its channel.
- The Feed keeps older posts current: their reactions, views and edits update, deleted posts go, and it checks the
  posts on screen again when you come back to it or pull down to refresh.
- In the Feed, a long press on a post shows its reactions above it to react with, and forwards it, copies its link,
  bookmarks it on this phone, or marks it as read (or its channel as unread).
- The Feed shows a channel's sponsored message after its newest post, labelled and as Telegram sends it, with
  "About this ad" and reporting as in the channel.
- The Feed's filter shows all channels or only those you choose, and only unread posts if you like; "Mark all as
  read" reads them in their channels, asking first when that is 20 posts or more.
- Voice messages can skip their silences: turn on "Skip silence" in Settings → Chats.
- Voice and round video messages play faster: while one plays, its speed chip goes from 1× to 1.5× and 2×, and the
  speed is remembered for the next ones.
- A message's actions offer "Add to calendar" for a date or time in its text, opening your calendar with the event
  filled in, and "Open in maps" for an address. Your phone finds them on its own; nothing is sent anywhere.
- On a forum's row in the chat list, a tap on a topic it names (the newest topic's tab, or a name after it) opens that
  topic, as Telegram's apps do; a tap elsewhere on the row still opens the forum.
- A long press on a link in a message shows that link in the message's actions, with "Open link" and "Copy link". The
  message's own link then reads "Copy message link".

### Changed
- A chat with a wallpaper opens faster: its colors show at once instead of fading in.
- Scrolling a chat with a photo wallpaper is smoother.
- The voice message button shows a sound wave instead of a microphone.
- Over a wallpaper, the top bar follows your theme: a dark, strongly blurred bar in dark theme and a light one in light
  theme, whatever the photo's brightness.
- Messages you receive sit on a darker, quieter bubble, and the message box is calmer: a plain "+" and camera, and
  the send and microphone button in a deep shade of the chat's color.
- In a chat with a wallpaper, your bubbles and the colored buttons take a deep shade of the wallpaper's color instead
  of its brightness, so a bright photo no longer makes them pale in dark theme.
- The message box floats over the messages in every chat: they scroll on under it, with no bar behind it, and a chat's
  wallpaper now runs under the navigation bar too.
- A chat with a wallpaper shows it across the whole screen: blurred behind the top bar, under the status bar, and
  around a floating message box.
- Pingogram uses less of the phone's processor while it runs: each part of the app now wakes only for the kinds of
  TDLib update it handles, instead of every part waking for every update.
- Dragging the messages hides the keyboard, so you can read further up; what you typed stays in the composer. Jumping
  to a message and new messages arriving leave the keyboard up.
- Screen readers call the round button beside channel posts "Share"; the message's actions still say "Forward".
- Pulling up at the end of a read channel now opens the next unread channel of the folder you are in, shows how
  many posts it has unread, and taps once as you pass the point where letting go opens it.
- The floating navigation bar, its New chat and Add contact button and the folder tabs look like Google Photos' bar:
  the selected tab on a softly tinted pill, the others in a softer color, and the bar and its button a step above
  what they float over, in place of the accent colors.
- Settings has a calmer look: every icon sits in a circle, all the icons of a group share one soft color, and back is
  a round button.
- "Use proxy" is a card at the top of the Proxy page.
- Settings' icons are filled and their circles brighter, with the icon in a deep shade of the circle's color, in dark
  theme too; row titles are a little bolder, and every switch shows a × while it is off.
- Settings has a Chats page, after Appearance: sending, voice messages, Swipe actions and Chats shown first moved there
  from Appearance, which keeps how things look. The message text size is set on Chat appearance only.
- The folder tabs' settings (what the tabs show, the Edit folders button and the Feed tab) moved to Chat folders.
- Settings home has no More group: Devices is under Alerts and privacy, Language under App, and Recent calls opens
  from the Contacts tab.
- Privacy and security starts with Security; "Active sessions" is called Devices everywhere, and "Delete cloud
  drafts" moved here from Data and storage, whose storage card now holds the storage used and Clear cache.
- Settings search finds Snippets, Voice message transcription, Login email, Passkeys, Personal channel and Your color.
  Notifications' last group is "Other alerts", and the Stickers page is titled "Stickers and emoji".
- Raise to listen has a page of its own with "Pause when lowered"; on the Chats page its switch still turns it on or
  off, and a tap on its name opens the page. Voice message transcription and Proxy work the same way, and
  "Transcribe automatically" is a card at the top of its page.
- Settings that only matter while another is on stay in place, dimmed, while it is off: a chat type's notification
  options, "Name who posted" while no story notifies, and Power saving's options while it is off.

### Fixed
- Pingogram no longer sometimes closes right as it opens.
- The splash screen goes as soon as Pingogram knows whether you're signed in, instead of waiting for the app's other
  start-up work, so the app opens faster again.
- A new wallpaper set for a chat shows as "You set a new wallpaper for this chat", "Alice set a new wallpaper for this
  chat" or "You set a new wallpaper for you and Alice", in the chat and in the chat list, instead of "Chat event".
- While a chat's photo wallpaper loads, or if it cannot, the messages and the top bar show the chat's own colors
  instead of a flash of the window's color.
- While the app catches up after opening, the chat list's counts (unread chats, Catch-up, mentions, the folder and
  Feed tabs) change at most four times a second, so the screen no longer redraws many times a second for seconds;
  chats in the list still update at once.
- With the chat list scrolled while connecting or updating, the hidden connection pill no longer keeps redrawing
  the screen, which used battery and slowed opening the app and scrolling.
- The feedback report of a debug build no longer calls TDLib's log "errors only": debug builds log warnings and
  information too.
- Screen edges line up: the folder tabs, stories, top bar buttons and the Contacts header's cards and buttons start and
  end on the same margin as titles and rows.
- The app no longer crashes while the chat list shows a forum that has a topic without messages.
- With two accounts in the same chat, each reopens it where that account left it; switching accounts no longer
  carries one account's place over to the other.
- Transcribing a voice or round video message no longer fails again and again with "Couldn't transcribe this
  message" before it works.
- Round video messages play: a tap plays one with sound in its circle, which grows to the bubble's width with a
  progress ring; another tap pauses, and it shrinks back when it ends.
- On a person's profile, scrolling back up brings the photo, name and actions back again instead of leaving the
  page blank above Photos.
- A conversation opened again opens where you left it, until the app closes, not at the newest message. With new
  messages unread since, it still opens at the unread divider.
- In a conversation, a touch that stops the messages from scrolling only stops them: holding it no longer opens a
  message's menu, and in selection mode it no longer selects a message.
- In the chat list, a touch that stops the folder tabs from sliding only stops them: holding it no longer opens a
  tab's menu.
- A forum topic created, renamed, closed, reopened, hidden or unhidden says so in the conversation and the chat list
  ("Ada reopened the topic", "Ada changed the topic name to “Releases”"), not "Chat event".
- A channel's post in its discussion group shows the channel's name with "Channel" after it, without "Forwarded from",
  and the pinned messages page names the channel instead of "Someone".

## [2.3.0] - 2026-11-17

### Added
- The Bookmarks page says how many messages are saved on this phone, and its tag filters show their counts apart.
- The pinned messages bar shows a small picture of a pinned photo, video, GIF or round video, or a file's tile, and the
  pinned messages page shows a pinned video's or GIF's picture with its length.
- Catch-up names each sender on a line of their own in their color, shows the chat you're on in its progress bar,
  and offers "Reply in place" only where you can write.
- Keyword alerts' words show how many unread messages they matched this week, and "Add" sits inside the field. With
  no words yet, the page shows only the field and the suggestions. A keyword alert says its chat is muted.
- A Conversation widget for the home screen, 4 × 2 or 2 × 2: one chat's newest messages and Reply. A widget you place
  asks you to choose its chat in the app.
- The Conversation widget's Reply opens a small sheet in the app to write and send a message to its chat, then goes
  back to the home screen.
- A live story in the stories viewer says "LIVE" after the poster's name, shows its segment in red, and names the
  live stream with how many are watching, beside "Watch live" and a button to skip it.
- Zoomed into a photo, the media viewer shows how far ("2.5×", fading after a moment), a mini-map of where you are in
  the photo and "Double-tap to fit", in place of its toolbar.
- A Quick compose widget for the home screen: "New" at 1 × 1, "Message" and "Voice" from 2 × 1. "Voice" asks which
  chat to record in, then opens it already recording a voice message, locked, for you to send or delete.
- The stories viewer has a share button beside the reaction: it sends someone else's story to the chats you pick, with
  an optional comment, where Telegram lets it be sent on.
- A video that plays as it loads says how much of it came ("Streaming · 33%", "18 MB of 54 MB · plays as it loads")
  until its first frame shows; the cancel button in its ring stops it loading, and a tap on play starts it again.
- The first time you hide the media viewer's controls with a tap, "Tap to show controls" says how to bring them back,
  once on the phone.
- Settings → Notifications → Keyword alerts, kept on this phone only: up to 20 words or phrases (whole words, any
  letter case, with or without accents), where to look (all chats, some folders, or muted chats only), and whether
  muted chats alert too. Its suggestions offer your first name and username. A message with one of your words in a
  muted chat alerts in a "Keyword alerts" notification, the word in bold, with "Open" (at the message) and "Mark as
  read"; matching runs on the phone while Pingogram is connected.
- With "Show Keyword alerts in the chat list" on, the folder tabs end in "Keyword alerts" while chats had a match in
  the last week: those chats, the newest match first, each with its word, opening at the match.
- A chat opened from a keyword alert shows "Keyword: launch · 1 of 4" at the top, whose arrows step through the chat's
  matches of the last week; the message shown is outlined, its word highlighted.
- With TalkBack on, the media viewer's controls always show and taps at its edges no longer turn pages: the pages
  turn through their actions.
- An "Unread counter" home screen widget: how many messages wait, your mentions and the first unread chats, or "All
  read"; a tap opens your chats.
- The media viewer's video controls: play or pause in the middle between "Back 10 seconds" and "Forward 10 seconds",
  and a mute button beside the seek bar, which screen readers move 10 s at a time and hear as "0:48 of 2:31".
- Holding a story now hides its bar and caption and shows a pause badge with "Release to continue"; with TalkBack on,
  stories no longer move on by themselves.
- A story still downloading says "Loading story…" under its loading indicator; its reply field works meanwhile.
- Catch-up can answer a chat in place: "Reply in place" replies to the message that mentions you (or the newest), then
  marks the chat as read and moves to the next one.
- Focus profiles, kept on this phone: while one is on, only the chats it allows make a sound or buzz; the others'
  notifications still show, silently. Calls ring only where the profile allows calls from contacts and the caller is
  one; the others show "Incoming call · Focus is on" without ringing. Settings → On this phone → Focus lists them, turns
  one on or off by hand, and starts new ones from Work hours, Sleep, Weekend or scratch: a name, an icon, the folders
  and chats it lets through, a schedule of days and times (one across midnight is one range) or by hand, and whether
  calls from contacts ring. While one is on, the Chats header shows it ("Focus: Work hours · until 6:00 PM"); a tap
  opens a switcher to change the profile, turn Focus off, or keep it on until the schedule ends, for an hour or until
  turned off. The page's "Show Focus in the chat list header" hides it. A Focus tile in Quick Settings turns the last
  used profile on or off, its long press opens the switcher.
- A "New message" tile in Quick Settings opens New chat.
- On tablets, foldables and in split screen, files dragged from another app can be dropped onto a chat: they open
  in the attach preview, ready for a caption.
- Long-press a photo, video or file in a chat and keep moving to drag it into another app. Never from secret chats or
  chats that protect their content.
- The same works in the media viewer: long-press the photo, video or GIF and keep moving to drag it into another app.
- Bookmarks, kept on this phone only: "Bookmark" in a message's actions saves it with tags of your own (or none) and
  a note. The Bookmarks page lists them, the newest first, filtered by a tag; open it from Settings › On this phone, or
  from Saved Messages once you have a bookmark. Its "Edit tags" renames, recolors, reorders and deletes your tags, and
  its search finds bookmarks by their chat, text, note or tags. Long-press a bookmark to change its tags or note.
- "Remind me" in a message's actions sets a reminder on it: in an hour, this evening, tomorrow morning, next week
  ("Next week · Mon, 9:00 AM": the first day of next week as your language counts it) or at a time you pick, with a
  note. It stays on this phone, never sent to Telegram, and rings in a "Reminders"
  notification channel of its own, even in a muted chat; its "Open" opens the chat at the message, and "Snooze 1 h"
  moves it an hour on.
- Settings → On this phone → Reminders lists your reminders, upcoming and done, by time or by chat: swipe one to mark
  it done or delete it, with "Undo".
- A message with a reminder shows when it rings next to its time; tap it to change or delete the reminder.
- A reminder on the Reminders page opens its chat at the message it was set on.
- The sign-in screens' offline banner shows the "Wi-Fi off" symbol, and a deleted account's avatar a crossed-out
  person, both Material Symbols.
- Voice and round video messages can be transcribed on the phone, with Android's own speech recognition (Android 13 and
  later): a button beside the message shows its text, long ones with "Show more". Nothing is sent anywhere; where the
  message's language is not on the phone, a link opens Android's language settings.
- Settings → Appearance → Chats → "Voice message transcription": transcribe other people's voice and round video
  messages automatically as they show, and see which speech languages Android has ready on the phone.
- Catch-up: from five unread chats, a chip under the chat list's title opens them one card at a time, those that
  mention you first, then the most recent. Each card shows the newest unread messages, with "Mark as read", "Open chat"
  and "Skip"; then "All caught up" says what you read and skipped, and offers the skipped chats again. Muted chats and
  channels are left out unless you include them in its settings. Nothing is marked as read unless you mark it or open
  the chat.
- Catch-up's cards swipe: right marks the chat as read, left skips it (the other way round in right-to-left
  languages).

### Changed
- Forum topics' six colors are drawn in six of the theme's sender hues (blue, gold, green, violet, pink, red), so
  they all look different in light, dark, AMOLED and high contrast, in the topic list, the topic editor and the chat
  list's forum rows.
- A group message shouts, large and without a bubble, only when its one word has at least three capital letters:
  "OK" and "NO" keep their bubble.
- Keyword alerts show Material's price tag symbol in the chat list's tab and chips and in the match bar, and screen
  readers hear "Match 2 of 4" each time the match bar steps to another match.
- Message summaries show Material Symbols' summarize symbol, in the message's actions and beside "Summary by
  Telegram", and a poll's "Retract vote" the undo symbol.
- "Edit with AI" shows Material Symbols' sparkles (auto_awesome) in the composer's menu and on the badge of its first-use
  and shared style sheets, in place of the edit symbol.
- The archive row's long press offers only "Hide from chat list", as the row is always compact; "Make compact" and
  "Show chat names" are gone from its menu and from screen readers' actions.
- Message reminders follow the owner's board 29 more closely: each choice of the reminder sheet has its own symbol, its
  buttons stack at large font scales, and it names the sender in groups only. A reminder's notification shows the chat's
  avatar and the sender in groups. "Remind me" is a screen reader action on every message, and the Reminders page
  announces when it becomes empty. A locked chat's reminders stay off the page while the chat is hidden, and ring
  without naming the chat or showing the message.
- The login code step follows the owner's board 23: the countdown names how the next code comes ("Resend code by SMS in
  0:42") and screen readers hear it only as it ends, Next waits until the code is complete, the code field is disabled
  during a flood wait, whose countdown is announced once a minute, and a phone number that looks too short shows the
  error symbol before its warning.
- Group and channel info pages draw their photo in the group's or channel's shape, say how many permissions members
  have ("11 of 15 allowed"), call a public link "Public link", and say under "Delete group" that it deletes it for
  everyone. A bot's profile says "Stop and block bot". From 150% font, the action pills of profiles and info pages
  stack one under the other.
- Sign-in follows the owner's board 23 more closely: the steps' texts are the board's, the email step says why it asks
  for an address, how long its code is and offers "Open email app", the QR code step says what to scan it with and reads
  its steps as a list, and the password step shows "Checking…" while Telegram checks the password.
- Home screen widgets ask the launcher which of them are placed, and load their chats, 5 seconds after Pingogram
  starts rather than while it starts, unless a widget asks first; the chat list no longer waits for keyword alerts
  before showing its first chats.
- In a call, Hold and "Add people" moved into a More button: the panel is Mute, the audio route, Camera, More and End.
- The Welcome screen has a new look: Pingogram's logo in the theme's colors among chat avatars, the wordmark, "Your
  Telegram account, in Material 3 Expressive." and a note that Pingogram is an unofficial client. On Android 13 and
  later, a language button at the top opens Android's list of the app's languages.
- The media viewer: its top start button reads "Close" with the close symbol; a long caption ends in "Show more"
  (and "Show less"); taps turn pages within 96 dp of either side, at most a third of the width; at large font the
  video's times go under the seek bar; screen readers can save, share and delete from the photo itself, and its page
  actions read "Previous" and "Next".
- Signing up has no terms checkbox any more: the screen says that signing up accepts Telegram's Terms of Service, with
  a link to them. Only where Telegram asks for its terms to be accepted does a dialog show them, with Accept and
  Decline; Decline goes back to the phone number.
- A bot's profile has Message, Mute and Share, which shares the bot's link.
- The media viewer's toolbar is Forward, Share, Save and More: Delete moved into More, in red in a group of its own.
  The top bar's "3 of 128" is a chip.
- At large font sizes the chat list's Focus pill wraps onto two lines instead of cutting its text, and the New
  message tile in Quick Settings says "Pingogram" under its name.
- Your own story has a ⋮ menu in the stories viewer with Delete, which asks first, then moves on to your next story.
- Videos in the media viewer play at 0.5×, 1.25×, 1.5× or 2×, chosen from More; a chip among the controls shows the
  speed while it is not 1×.
- Logging in with a QR code shows the code in a frame of the theme's main color, with Pingogram's logo on the frame's
  edge, outside the code, so every scanner reads it.
- Settings → Focus: "ON NOW" is a pill beside the profile's name, screen readers hear each profile as one card
  with its switch as an action, the templates show their symbols on their shapes, and the Weekend template turns on
  by hand. In the editor every icon sits on its own shape, the days fit one row, and From and To are tiles side by
  side.
- A live photo in the media viewer shows "LIVE" and plays its motion while it is pressed and held, instead of looping
  by itself.
- Your own story shows how many saw it and reacted, in a pill that opens the list of viewers: search, and filters for
  reactions and contacts.
- Tapping "Forwarded from …" opens where a message comes from: the sender's profile, or the chat at the original
  post. For someone who hides their account, a message says so.
- Widgets: a new Conversation widget asks you to sign in or unlock first where it needs to, before "Choose a chat";
  a forum's avatar is a rounded square there; the unread counter stacks its avatars and keeps only the number at the
  largest font size; buttons and the reply field follow the launcher's inner corners on Android 12 and later.
- Signing in, a phone number shorter than its country's numbers gets a note under the field the first time you tap
  Next ("Too short for India numbers, which have 10 digits"). Tapping Next again sends it anyway; numbers Pingogram
  can't be sure about, such as anonymous +888 ones, are never held back.
- The app opens a little faster: the navigation bar's tab names are measured while it starts, not in its first frame.
- Signing in, countdowns show as a clock ("Try again in 4:59", "a new code in 0:42"), and waiting after too many
  attempts is a warning rather than an error. The code step has "Didn't get the code?", which names the number and
  offers the other way to get a code, with "Wrong number?" moved up beside where the code went.
- Calls: the encryption emojis' explanation shows under them, and a tap makes the emojis larger to compare; with a
  headset or Bluetooth the audio button names the route in use; screen readers hear "Connected" once rather than the
  timer every second, and the rating's stars as "Rating, 4 of 5".
- A deleted account's profile has one action, "Delete chat", which asks first and then deletes the chat for you, and
  says what is kept: you can still read your messages with them, but they can't receive new ones.
- The stories viewer dims the story while its reactions show, keeps the segments (dimmed) while a story is held,
  titles your own story "Your story", and tells screen readers what kind of story it is, who posted it and how long
  ago, with "React" as an action; a story that can't be shown says the viewer moves on.
- A forum's row in the chat list counts its topics with unread messages instead of the messages, and a community's
  entry counts its chats with unread messages, in a speech-bubble badge.
- A profile's actions are Message, Mute and Call; "Secret chat" moved into the ⋮ menu at the top. Once the profile
  scrolls, the top bar keeps a Call button where the person can be called.
- Watching a live story no longer asks for the microphone: you join muted and can't speak in it, so Pingogram never
  opens the microphone there. Voice chats and group calls still ask as before.
- A forum's row in the chat list names its newest topics above its last message, as Telegram does: the newest topic on a
  tab joined to the message, the others after it, those with unread messages in bold.
- A channel's or group's info page shows its header in the profile color the channel or group chose, as profiles do.
- "All pinned messages" opens a page of its own: the pins newest first under their months, with their whole text,
  photos, files and links, filters by kind with their counts, search, and "Jump to message", Copy and Unpin on each
  (Unpin all from its menu).
- The profile of someone not in your contacts who wrote first shows a card with how many groups you share and Block,
  Report and Add contact. A phone number hidden by someone's privacy settings now says so instead of disappearing.
- Libraries updated: Material 3 to the release candidate `1.5.0-rc01` (allowed by CLAUDE.md rule 7: no stable release
  has the Expressive components yet), AndroidX Core Telecom 1.1.0 and Roborazzi 1.78.0.
- The Android Gradle Plugin updated to 9.5.1. Its lint cannot load the checks Lifecycle 2.11.0 bundles and skips them,
  so that warning (`ObsoleteLintCustomCheck`) is turned off until a stable Lifecycle ships checks it loads.
- A profile's block row names the person: "Block Aisha" and "Unblock Aisha". A bot's still says "Stop and block bot".

### Fixed
- The attach preview scrolls its photos above the caption at large font sizes, so Send stays in view.
- When a photo or video takes more than half a second to load into the media viewer, it fades in with the viewer
  instead of jumping into the middle of its grow-from-the-message animation; closing still shrinks it back.
- Notifications show a message as it was written: its lines stay apart instead of running into one paragraph, bold,
  italic and code keep their look, a long message shows more than one line, and spoilers stay hidden.
- A photo, video or GIF going back into its message no longer draws over the top bar, the pinned message or the
  composer, and the conversation takes taps as soon as the media viewer starts closing instead of up to a second
  later.
- Tall bottom sheets (Send to, Forward, the attach menu and the others) stop below the status bar again instead of
  rising behind it.
- In a forum, a topic's top bar shows only who is typing in that topic, no longer someone typing in another topic.
- A forum's topic list shows a hidden General topic, closed, as Telegram does; keeps the pinned topics in the forum's
  order; shows a muted topic's counts in the muted colors; and shows a topic's own custom emoji icon.
- The microphone turns into send without a hitch when typing starts, and the text field keeps its width meanwhile.

## [2.2.0] - 2026-11-15

A floating folder bar, the tabs' names back in the navigation bar, and a fix for the camera.

### Changed
- The chat folders sit in a floating bar at the top of the chat list, which stays in place as you scroll.
- The navigation bar shows the tabs' names again, and New chat is round.

### Fixed
- Opening the camera from a chat or a new story no longer crashes without the camera permission; Pingogram asks for it
  first.

## [2.1.0] - 2026-11-13

Post stories, communities, a channel's direct messages and suggested posts, richer polls, passkeys, and smoother motion
across the app.

### Added
- Log in with Telegram: a website or app that asks to log in with your account opens a sheet that says who asks, from
  where and what it gets, asks for the code the website shows where Telegram wants it, and shares your phone number only
  if you turn it on. Nothing is sent before "Allow"; the website is then listed in Privacy and security → Websites.
- Birthday suggestions in chats: a card shows the birthday a contact suggested, with "Accept" to put it on your profile
  and "Decline".
- GIFs from the panel take the text you typed as their caption, below or above the GIF.
- Voice messages can be trimmed before sending: pause the recording and drag its ends.
- A frozen account says so at the top of Settings, with when Telegram deletes it and a button to appeal.
- A chat someone new started opens with a card to block them, report the chat or add them to your contacts, with what
  Telegram tells of their account (when they joined, their number's country, recent name and photo changes).
- A private chat with "Disable sharing" on says on the profile that its messages can't be forwarded, copied or saved.
- Leaving a group or channel you own: choose which administrator owns it next, with your 2-step verification password,
  or let Telegram choose, whose choice is named.
- Search posts in public channels: global search's Posts chip searches them with Telegram's free daily searches, saying
  how many are left and, once they are used, when the next one comes.
- Live photos: photos taken as iOS Live Photos or Android Motion Photos say "LIVE" in the chat and play their motion in
  the media viewer. Videos sent with a start time open there.
- Message links with a time (`t.me/channel/7?t=83`) open the chat at the video and play it from that time.
- A channel's direct messages, for its administrators: who wrote, with search, All / Unread / Paid filters and unread
  counts; a long press marks a conversation read or unread, and a tap opens it.
- Suggested posts in a channel's direct messages: subscribers suggest a post from the send button's menu, and the
  channel's administrators approve or decline it, with an optional comment, from a card below it. Offers of Telegram
  Stars or Toncoin are shown, never paid or taken.
- Communities in the chat list: a community set to show as one entry gathers its chats in one row of the main list, with
  their unread messages, which expands to show them; its menu shows the chats separately again.
- Forums set to show their topics as tabs open with the tabs above the messages, instead of the topic list.
- Removing reactions: in a group, administrators remove someone's reaction to a message, or all their recent reactions,
  from the message's Reactions sheet.
- The welcome messages of a group show to new members at the top of the chat, until "Got it" folds them into a bar.
- Saved Messages tags: your tags show as chips under the tabs. A tag filters your saved messages, and you can rename its
  label.
- Scheduling a message from the send button can repeat it daily, weekly, every 2 weeks, monthly, every 3 or 6 months or
  yearly, for Telegram Premium subscribers.
- Edit with AI: once a message runs past three lines, the field's menu offers Telegram's AI to fix it, rewrite it in a
  style or translate it. The text goes to Telegram's AI only when you tap Fix, Rewrite or Translate; "Use" puts the
  result in the field, with "Undo". Shared style links open a sheet to add the style.
- A poll's message actions offer "Statistics" to the chat's administrators where Telegram gives them (once 100 people
  voted).
- A channel's new poll can be limited to its subscribers or to people in some countries ("Who can vote").
- "Summarize" on long channel posts: Telegram's summary shows in the post's bubble, labelled "Summary by Telegram", with
  "Show full text" to go back (in the reader's language where they don't read the post's).
- "Message channel" in channels that take direct messages: it opens your private thread with the channel's admins. Where
  messages cost Telegram Stars, the button shows the price and says Pingogram can't pay yet.
- Your color: Edit profile → Your color picks the color of your name, with a preview; Telegram Premium colors show as
  information. Profiles show a user's emoji status after their name and their profile color in the header.
- New sticker set: Settings → Stickers makes a set of your own: a name and a link checked as you type, stickers from
  your photos with an emoji each, moved and removed, then published to share.
- Welcome messages: a supergroup's owner and administrators with the right write what each new member sees once after
  joining, a text or a photo with a caption, from the group's info page (Administration → Welcome message), with a
  preview; the rights page gains "Manage welcome messages".
- Communities: a group's or channel's info page names the community it belongs to, which opens the community's page with
  its chats; join them from there. Owners rename and delete the community; hidden chats show to its administrators.
  Members add their groups and channels ("Suggest a chat" where admins decide), mute the community and show it as one
  entry in the chat list; admins answer the requests to add a chat and remove chats.
- Group members show their tags after their names, administrators' in the accent color. Administrators who may edit tags
  set, change and remove them from a member's menu ("Set tag"), with a preview of how they show; members set their own
  where the group lets them ("Set their own tag" in the group's permissions). Recent actions show tags given and taken
  away.
- Checklists: a message's checklist shows its tasks; tick them off, untick them and add tasks where its creator allows
  it, and see who ticked each. Telegram Premium subscribers create one from the attach menu.
- Post stories: tap "Your story" above the chats, pick up to 10 photos and videos with Android's photo picker or the
  camera, reorder them, write a caption with bold, italic, links and spoilers, and choose who sees them: everyone, your
  contacts, your close friends or the contacts you pick. Videos longer than a minute are cut into several stories on the
  phone. While they post, "Your story" shows how far it is; tap it to see the progress or stop posting. They go on
  posting with Pingogram in the background, under the "Transfers" notification.
- Live stories: a live story in the stories viewer offers "Watch live", which opens the stream full screen with its
  comments below.
- Story albums: a profile shows the person's story albums above its shared media; open one to see its stories by day and
  tap a story to play the album from there.
- Profile music: a profile with songs shows a player below its header, which plays them one after another while the
  profile is open; tap the cover for the playlist. On your own profile, add songs from your phone, move them and remove
  them.
- Make a sticker: a photo's "More" menu in the media viewer makes it a sticker: crop it to a square, add text and emoji,
  keep or drop the white outline, then add it to one of your sticker sets with an emoji, or start a new set with it.
- Appearance → Chat list → "Folder tabs" shows each folder's icon before its name, or the icons alone (the open folder
  keeps its name, and unread counts stay on the icons).
- Settings → Stickers (and Emoji) has a search field: your own sets that match first, then Telegram's sets with "Add".
- An emoji typed alone suggests its stickers above the message field: from your sets (the default), from every set, or
  none (Settings → Stickers → "Suggest stickers by emoji").
- Settings → Stickers → "Loop animated stickers": turned off, an animated sticker plays once, then stops.
- Recent calls has "Start a call": pick a contact for a voice or video call, or start a new group call and invite people
  to it.
- Dates in messages show in your own time zone and date format; tap one to add it to your calendar or copy it.
- Voice chats and group calls have comments: show them with "Comments" in the header, write one, send a quick reaction
  that floats up, and, as an admin, delete comments or turn them off. Conference calls share their invite link from the
  call.
- Contact notes: a contact's profile ends its Info group with a note only you see, which stays with your contacts on all
  your devices; tap it to write or change it (up to 140 characters). Edit contact has the same field.
- Paid posts: a post whose photos and videos unlock for Telegram Stars shows its blurred previews, its price and how
  many photos and videos it holds, with a note that Pingogram can't pay yet; a post you paid for shows its album and
  opens in the media viewer.
- Giveaways: a channel's giveaway shows its prize, the participating channels (tap one to open it), when the winners are
  picked and who takes part; the winners message shows who won (tap to open a profile); "Learn more" tells whether you
  take part or won.
- A message this version of Pingogram can't show says so and offers "Update Pingogram", a link to the latest release
  (left out when an app store installed Pingogram).
- A contact without a birthday on their profile offers "Suggest a birthday": pick the day (and the year, if you know
  it), and Telegram asks them whether to keep it.
- Settings → Privacy and security → Passkeys lists the passkeys that sign in to your account, removes them, and on
  Android 14 and later adds one through Android's passkey sheet, kept by your password manager.
- On Android 14 and later, the phone number step offers "Sign in with a passkey": pick a passkey you added, and you are
  signed in without a code (or asked for your 2-step verification password).
- Polls: a poll shows its photo or video (tap to open it), its description, links in its answers, how long it stays open
  ("Ends in 2 h"), whether its results are hidden until the end, and the winning answer once closed. Quizzes may have
  several correct answers ("You got 1 of 2"). Where the poll allows it, "Add option" adds your own answer.
- New poll: add a photo and a description, up to 12 options with links, drag options into order, several correct answers
  in a quiz with an explanation, and settings to hide results, shuffle options, forbid changing votes, let members add
  options and close the poll after an hour, a day or at a chosen time.

### Changed
- About leaves out "Check for updates" when Pingogram came from Google Play, Huawei AppGallery or Galaxy Store, which
  update it themselves.
- TDLib 1.8.70 (`23383ae`), up from 1.8.68: what Telegram added since, among it the functions to add chats to a
  community and to list the communities you joined. Nothing changes on screen yet. Its larger library raises the APK
  size budgets to 51 MB (arm64-v8a) and 125 MB (universal).

### Fixed
- The chat list shows your chats sooner as the app starts; a community's chats gather into its entry once read.
- The stories viewer no longer plays on, and closes by itself, while you hold the back gesture.
- Motion across the app follows Material 3 Expressive's springs: smoother lists and reordering (folders, sticker sets,
  pinned topics, a story's photos, stickers in a new set), tab changes and folder swipes, the chat list's header and
  search, the composer (the emoji panel, switching between typing and recording, selecting messages, reactions), the
  media viewer, stories, calls and voice chats, settings pages, profiles, the passcode screen and the third pane on
  large screens. New chat, search and profiles grow open more gently.
- The back gesture previews what it returns to: full-screen pages, the step before in settings flows, Add contact and
  New story, the chat list behind docked search, and all of Saved Messages behind a tag.
- Buttons, settings rows, group settings and Add contact no longer move while Telegram answers.
- A second back swipe during sign-in no longer flickers.
- Swiping up on a video that has not started no longer gets stuck.
- Reactions in voice chats no longer replay.
- The answer slider of an incoming call responds to quick slides and flicks.
- Pulling to the next channel responds at once after a release.

## [2.0.0] - 2026-11-08

Pingogram's new look: a bolder Material 3 Expressive design for chats, contacts and Settings, now the only look.

### Added
- Group chats color each person's messages in their own hue (Appearance → Group bubbles: Automatic, Vivid or Tinted),
  with role labels, a ring around messages that mention you, and a typing bubble.
- Channels show their posts on a warm color with their views, and a short bold first line as the post's headline.
- Rich channel posts (headings, collapsible sections, photos, lists and tables) show in the chat instead of
  "Unsupported message".
- Conversations have a "Jump to mention" button, a group's latest writers and online members in the top bar, and a
  channel's notifications toggle.
- "Wave" on a group's join message sends the new member a greeting sticker.
- Settings search finds the pages inside Settings too, such as Blocked users, Passcode lock or Proxy.
- Global search shows the people you write to most, narrowing them as you type.
- Contacts shows who is online now, with Invite, My QR and Scan in a row under its header.
- Privacy and security opens with a privacy checkup; Data and storage with the storage used and "Clear cache".
- Active sessions lets you choose when unused sessions end (a week to a year), and a swipe ends a session.
- About opens with "What's new" and "Check for updates", which open the release pages on GitHub.
- A "Coral" color theme, and "Chat type icons" in Appearance → Chat list.
- Photos sent as files show a thumbnail and open in Pingogram's own viewer.

### Changed
- Chats, Contacts and Settings have a large header that shrinks as you scroll; search opens from the Chats header,
  and your picture opens Settings (hold it to switch accounts).
- "New chat" sits beside the navigation bar; lists fade out above the bar, and messages fade into the composer.
- Folders are chips that slide: the next folder's chats follow your finger, already loaded.
- Pinned chats sit together at the top under "Pinned"; a button after the folder tabs opens the folder settings.
- Groups, channels, forums and Saved Messages have avatars of their own shapes, and avatars without a photo have vivid
  colors.
- Every Settings page has the new look; Appearance has a live preview, the light and dark modes as cards, every color
  theme in one row and "Reset".
- Search's Messages, Media and Links chips show how many results were found.
- Photos and videos take the bubble's full width.
- Opening, closing and paging through photos and videos is much smoother and uses less memory, and leaving a chat
  stops the downloads it started by itself.
- Libraries updated: Material 3 to the pre-release `1.5.0-beta02` (allowed by CLAUDE.md rule 7: no stable release has
  the Expressive components), AndroidX Core 1.19.1, DataStore 1.3.0 and kotlinx.serialization 1.12.0.

### Removed
- The "Experimental UI" switch: its look is Pingogram's look for everyone.

### Fixed
- Tapping an APK sent in a chat installs it again, after Android asks.
- A paused download says "Paused" and resumes where it stopped.
- Swiping between folders no longer stutters, and a folder no longer opens scrolled to the wrong chat.
- A photo closed before it finished downloading shows once it arrives.
- An incoming call shows the caller's picture from the right account after accounts were removed and added.
- With raise to listen off, the first voice message no longer plays at the earpiece.
- The composer's camera button no longer shows on devices without a camera.

## [1.1.3] - 2026-11-04

### Changed
- The phone number's country picker says country or region, as some places in it are regions, and "calling code" replaces
  "country code".

## [1.1.2] - 2026-11-02

### Changed
- Nothing in the app since 1.1.1. This version is the first build published on Google Play, which needed a new version
  code once Play App Signing was set up with Pingogram's own key.

## [1.1.1] - 2026-11-02

### Added
- Pingogram's privacy policy, linked in Settings → About and on the first screen.

### Fixed
- The build with Google Play services no longer declares the advertising ID permission, which a library brought in and
  nothing in Pingogram used.

## [1.1.0] - 2026-11-02

### Added
- A demo for the app stores' reviewers, who cannot be given a Telegram account: pressing and holding the logo on the
  first screen opens sample chats stored on the phone, without an account or the network. Every screen works in it with
  sample data: messages of every kind, groups and channels with their admin pages, a forum, comments, secret chats, a
  sample bot, links to join, Settings, and calls that ring and connect on the phone alone. A banner says so on every
  screen, and "Leave demo" in Settings deletes everything it made.

### Removed
- Signing in with Telegram's test accounts on Telegram's test servers: those servers no longer sign them in. A demo for
  the app stores' reviewers replaces it.

## [1.0.0] - 2026-10-29

### Added
- Group calls by link: "Add people" at the top of the participants invites your contacts, each with a message in
  your chat with them that opens the call.
- Calls: "Add people" turns a call into a group call with the people you pick, and a call the other person turns into
  a group call moves there by itself.
- Group call invitations show in the chat ("Group call", "Missed group call") and in Recent calls; tap one to join
  while the call goes on.
- Storage: once a week, while the phone charges and is idle, downloaded media not opened for 30 days is deleted, and the
  cache is kept under 4 GB. Pinned chats keep their files, and nothing is deleted while files or a chat export are on
  their way; they download again when opened.

### Changed
- The store listing describes Pingogram as a Telegram client for Android in Material 3 Expressive design.

### Fixed
- Closing a photo or video no longer stutters: the conversation stays on screen under the media viewer, so the picture
  shrinks back into its message without the conversation being rebuilt first.
- Search: the search field and the filters keep their background, so results no longer show through them as they
  scroll.
- Contacts: the contacts no longer reach under the A–Z index, so their icons and "Sync now" stay clear of its letters.

## [0.6.0] - 2026-10-26

### Added
- Several accounts: sign in to up to 3 Telegram accounts (a fourth while one has Telegram Premium) and switch between
  them from Settings or with a long press on the Settings tab, as in Telegram's apps. Every account stays connected:
  its notifications show with the account's name once there are two, open in that account, and come in their own
  notification channels; its calls ring; its pushes arrive (Google Play build). Settings → Notifications →
  "Notifications from all accounts" lets only the account you use notify. Each home screen widget keeps the account
  it was placed in.
- Privacy and security: "Chats in the share sheet" (on by default) can take your recent chats, with their names and
  photos, out of Android's share sheet. Pingogram stays there, and you choose the chat in its own list.
- Notifications → Private chats: "New stories" chooses which stories notify you (Telegram's automatic choice of the 5
  people you write to most, all, or none), and "Name who posted" whether the notification says whose story it is.
- Privacy and security: "Show IDs" (off by default) shows the ID of a person on their profile, and of a group or
  channel on its info page; tap it to copy it.
- Privacy and security: "Suggest frequent contacts" lets you turn off the people search suggests from those you write
  to most, which clears them.
- Data and storage: "Reset automatic download" puts every network's defaults back, "Prefer IPv6" connects over IPv6
  where your network and Telegram offer it, and "Delete cloud drafts" deletes the unsent messages saved in all your
  chats, on all your devices (secret chats' drafts stay).
- Custom emoji sets in Settings → Stickers → Emoji: your emoji sets in their order, which you can drag, archive, remove
  and share, with trending and archived emoji sets to add. Custom emoji set links (t.me/addemoji/…) open the set, ready
  to add. Pingogram shows custom emoji in messages; it doesn't offer any to send yet.
- Chats shown first: Settings → Appearance → Chats → "Chats shown first" picks up to 5 chats that the forward and share
  sheets list right after Saved Messages, in your order. They stay on this device.
- Unlock with screen lock: Settings → Privacy and security → Passcode lock can let your phone's own PIN, pattern or
  password open Pingogram and your locked chats (Android 11 and later). It's off by default, since anyone who knows the
  phone's PIN could then open your chats.
- Saved Messages tabs: with messages saved from more than one chat, Saved Messages shows tabs below its top bar: All,
  My Notes, and one per chat you saved from. A tab shows only what was saved from there. New messages go to My Notes, so
  the other tabs show where they go in place of the message field.
- Locked chats: keep chats behind your passcode (Settings → Privacy and security → Locked chats, with the passcode
  lock on). Locked chats leave the chat list, its folders and the archive, and a "Locked chats" row at the end of the
  list opens them after your passcode or fingerprint. Until you open them, search and the share and forward sheets don't
  show them either. Their notifications say only "New message", without the chat, sender or text, and the widget,
  conversation shortcuts and Direct Share leave them out. One unlock opens all of them until the app locks or has been
  away for a minute. The locks stay on this device; your other devices show the chats as usual.
- Telegram's test accounts sign in on Telegram's test servers, in every build, so app reviewers can sign in again and
  again: a number +99966 X YYYY (X from 1 to 3) on the phone number step restarts the connection on the test servers
  and asks for the code X five times. The number stays on screen meanwhile. Settings' account card and Active sessions
  show "Test server" while signed in that way, and logging out returns to Telegram's real servers. Every other number
  signs in as before.
- Forum topics: members with the right create topics ("New topic" in the topic list's top bar: a name and one of six
  colors), and rename, close and reopen, pin and unpin, and delete them from a topic's long press or its
  conversation's "Manage topic" button; deleting asks first. Pinned topics reorder by dragging their handles.
  Administrators hide or show the General topic. Members who may create topics rename, close and reopen their own.
- Round video messages: tap the microphone beside the message field to switch it to a camera, then hold it to record a
  round video message, up to a minute, with the same gestures as a voice message: slide left to cancel, slide up to
  keep recording hands-free, let go to send. A round preview above the field shows what the camera sees and how much
  of the minute is used. Hands-free, you can flip between the front and back cameras, pause, delete or send. Tap the
  camera to switch back to voice messages; Pingogram remembers which one you use. The first time, Pingogram says why
  it needs the camera and the microphone before Android asks. The camera runs only while you record, and the video goes
  only into the message you send. Screen readers switch with an action on the button and record hands-free at once.
- Settings → Data and storage → "Use less data for calls": never, on mobile data or always, the video you send in
  calls goes at most at 360p.
- In the media viewer, a tap near the left or right side shows the previous or next photo or video. In stories, a
  volume key turns a muted video's sound back on.
- Archive settings: the archive's top bar opens them. Archive and mute new chats from people who aren't in your
  contacts (where Telegram offers it), and keep unmuted chats, or those of your folders, in the archive when a new
  message arrives. They belong to your Telegram account. The archived chats row can show the chats' names, be one line,
  or be hidden: long-press it, or swipe it away (with Undo); while hidden, the top bar's archive button opens it.
- Mark all as read: long-press a folder tab, or "All chats", to mark all its chats as read. The same menu edits the
  folder.
- Seen by and reactions: in groups, a message's actions start with "Seen by", where Telegram still says who read it
  (for a while after it was sent, and in groups up to a size), and "Reactions", where it has reactions. Both open a
  sheet with a tab for who saw it, each with when, and tabs for every reaction and each kind, with who reacted and
  when. Tap someone to open their profile. Nothing is asked of Telegram before you open the sheet.
- Scheduled messages: a chat with messages you scheduled shows "3 scheduled messages" at the top, with when the next
  one goes out. Tap it to see them as they will look, under the day each goes out ("Today", "Tomorrow"), with its time,
  "When online" for those that wait for the other person, and how often a repeating one repeats. Tap or hold one to
  send it now, pick another time, edit it, copy its text or delete it. Messages go into the chat by themselves when
  their time comes.
- Next unread channel: at the bottom of a channel you have read, pull up to open the next channel with unread posts
  from your chat list. Letting go opens it in place of the one you read; screen readers have an action for it.
- Share button: channel posts, and posts forwarded from a channel, have a round forward button beside them, which opens
  the forward sheet for the post. Chats that protect their content and secret chats show none.
- Media viewer: picture-in-picture. A video goes on in a small window over your other apps from the button beside its
  seek bar, or by swiping it up, with play and pause in the window. Expanding the window brings the video back into
  the viewer where it left off. Secret chats' videos stay in the viewer.
- Send photos without compression: the attach preview's "Send without compression" sends photos and videos from the
  gallery as files, at their full size and quality, so nothing is lost on the way. Their location and camera details
  are still removed. Settings → Data and storage → "Send photos in original quality" turns it on for every send. Very
  long panoramas, which Telegram refuses as photos, now go as files too.
- Swipe actions: Appearance → Chat list → Swipe actions picks what swiping a chat right and left does: mark as read or
  unread, archive, pin, mute, delete (which asks first), or nothing. Swiping still marks as read and archives at first.
  Or turn on "Swipe to change folders": the whole chat list then follows your finger sideways, and letting go past a
  third of the screen shows the folder tab on the left (swiping right) or on the right (swiping left), its chats
  sliding in. Chats themselves don't swipe meanwhile; their actions stay in the selection toolbar.
- Hide stories: Appearance → Chat list → "Show stories" turns the story rings above the chat list off. While they are
  off, Pingogram loads no stories for the list.
- Privacy: hide phone numbers. Settings → Privacy and security → "Hide phone numbers" shows every number in
  Pingogram (your account, profiles, contacts, shared contacts) with its country code only, "+44 •••• ••••••", for
  sharing your screen or streaming. Copying and calling still use the whole number. Off by default.
- Link previews in secret chats: off by default, and a switch in Privacy and security turns them on. Telegram's
  servers make link previews, so they would see the links sent in a secret chat.
- Personal channel: Edit profile → Personal channel shows one of your public channels on your profile, or none. Other
  people's profiles show theirs under Info, and a tap opens it.
- Contact joined Telegram: a switch in Settings → Notifications turns off the message Telegram sends when one of your
  contacts joins. It belongs to your Telegram account, so your other apps follow it.
- Websites: Privacy and security → Websites lists the sites you logged in to with Telegram, with the bot, browser and
  where and when each was last used, and logs one or all of them out (each asks first).
- Double-tap to react: double-tapping a message adds your quick reaction, or takes it back. Appearance → Chats →
  Double-tap to react picks the quick reaction (it belongs to your Telegram account, so your other apps use it too) and
  whether double taps react on others' messages, your own, or neither. A single tap still acts at once.
- Reaction notifications: Settings → Notifications → Reactions chooses whose reactions to your messages and stories, and
  whose votes in your polls, notify you (everyone, your contacts, nobody), and whether the notification shows the
  reaction. The settings belong to your Telegram account; Pingogram itself shows no reaction notifications yet.
- Quote replies: select part of a message's text in its lifted bubble (a second long press) and tap "Quote" beside
  Copy; the reply quotes just that part. The reply bar and the reply's bubble show the quote with a quote mark, and
  quotes others send show the same way.
- Reply in another chat: a message's actions offer "Reply in another chat", which lists your chats; the one you pick
  opens with the reply ready ("Reply to Ada in Team chat") for you to write it. Nothing is sent until you send it.
- Copy link: in groups and channels with links, a message's actions copy its link (an album's link for an album);
  in a topic or thread, "Copy link to this thread". Links to private chats copy too and open for members only.
- Replace a message's photo, video or file while editing it: "Replace" in the edit bar opens the Photo Picker or the
  file picker, the new media shows in a preview, and "Replace" there swaps it in, keeping the caption you are editing.
- Send with Enter: Appearance → Chats chooses which Enter sends a message. On a hardware keyboard Enter sends by
  default, and Shift+Enter or Ctrl+Enter starts a new line; turned off, Ctrl+Enter sends instead. On the on-screen
  keyboard Enter starts a new line by default; turned on, its Enter key becomes Send. This replaces "Send with
  Ctrl+Enter", whose choice carries over.
- Statistics: where Telegram offers them (administrators of larger supergroups and channels), the info page's
  Administration opens the chat's statistics: members, messages, views and reactions against the period before, and
  Telegram's charts (growth, joins and leaves, languages, activity by hour, views and interactions), drawn as lines,
  bars or shares, and in groups the members who wrote the most.
- Recent actions: administrators of supergroups and channels see what administrators and members did in the last 48
  hours (messages edited, deleted or pinned, people joining, leaving, promoted or restricted, changes to the info,
  settings and invite links, voice chats), from the info page's Administration, filtered by kind with chips.
- Transfer ownership: the owner of a supergroup or channel makes an administrator or member the owner from their
  rights page. Pingogram first asks Telegram whether it may be done now (it needs a 2-step verification password that
  is not new, on a device logged in for a while), then asks for that password in a question that says what changes.
- Join requests: where people asked to join through a link that needs approval, the info page's Administration shows
  "Join requests" with how many wait. Its page lists them with their bio or the date, to add or dismiss one by one,
  or all at once ("Dismiss all" asks first).
- Power saving: Settings → Power saving turns off what plays by itself while Android's Battery Saver is on (or always,
  or never). Animated stickers and emoji show their first frame, videos and GIFs in the media viewer wait for you to
  tap play, and the call screens' animations stand still; each can be left on.
- Media viewer: videos start playing while they download, as soon as there is enough to show, and the seek bar shows
  how much has arrived. Seeking ahead downloads from there instead of everything before it, and leaving the video stops
  its download. Videos sent in a way that cannot stream still play once downloaded.
- Group and channel settings: administrators choose which reactions members may add (all, some, none), and owners
  restrict saving content. In channels: sign posts and show the authors' profiles, and pick or unlink the discussion
  group. Owners of supergroups turn topics on and off; owners of basic groups upgrade them to supergroups (after a
  question). The info page's "Group settings" / "Channel settings" opens it.
- Chats: raise to listen. While a voice message plays, holding the phone to your ear plays it through the earpiece with
  the screen off; lowering it plays on through the speaker, or pauses if you turn on "Pause when lowered". Never with
  headphones, Bluetooth or during a call. Settings → Appearance → Chats, on by default.
- Group calls by link: a `t.me/call/…` link opens Telegram's new end-to-end encrypted group calls. Pingogram asks
  "Join the group call?" first, then joins with your microphone off, and shows the call's four emojis under its title,
  which everyone in it sees the same while the call is secure. The rest works as in voice chats.
- Calls: share your screen. "Share screen" at the top of a connected call asks Android for consent, then shares your
  screen in place of your camera, so the other person sees what you show while you use other apps. A pill says
  "You're sharing your screen" with Stop, and the call's notification has "Stop sharing". When the other person
  shares theirs, it fills the window without being cut off. Voice chats too: "Share screen" in the voice chat's
  header shares your screen beside your camera, and others' shared screens show first among the videos.
- Proxies: Settings → Data and storage → Proxy adds, edits, checks and deletes SOCKS5, HTTP and MTProto proxies, and
  turns them on and off. Each shows how fast Telegram answers through it. A proxy link (`tg://proxy`, `t.me/socks`)
  opens a sheet that shows the proxy and connects through it only when you tap "Connect".
- Network usage: Settings → Data and storage → Network usage shows how much data Pingogram sent and received on mobile
  data, Wi-Fi and roaming since a date, in total and for messages, photos, videos, voice messages, music, files and
  calls, as counted on this device. "Reset statistics" starts counting again.
- Voice chats: the others' videos show above the participants, up to four at once: the one you pinned first, then
  those speaking. Tap a video to pin it across the width, and again to unpin it. Leaving the screen keeps the pinned
  or first video in picture-in-picture.
- Voice chats: where the voice chat allows video, a Camera button sends your camera, and your own picture shows above
  the participants with "Switch camera" on it. Pingogram asks for the camera when you first turn it on. It sends less on
  mobile data and roaming, and stops while the call is on hold.
- Rate this call: when Telegram asks for it after a call of at least a few seconds that ended normally, a sheet over
  the ended call asks for one to five stars, and what went wrong for one to three (echo, noise, sound cutting out,
  not hearing each other, a dropped call, and for video calls distorted or blurry video). It says that the rating goes
  to Telegram to improve calls. "Not now", back or a swipe closes it without rating.
- Recent calls: Settings and the Contacts tab open a list of your calls, newest first and by day, all of them or only
  the missed ones, with who it was, whether it was a voice or a video call, incoming, outgoing, missed or declined, and
  how long it lasted. Tap a call to call back the same way; hold it to delete it from your call history (the other
  person keeps theirs).
- Voice chats: when a group or channel has a voice chat, a bar at the top of the conversation shows it with how many
  are in it, and "Join" opens it (so does "Voice chat" on the group's info page). You join muted; tap Mute to speak,
  and the others see you unmuted. Everyone in it is listed, with who is speaking, who is muted and who raised their
  hand; when an admin keeps you muted, "Raise hand" asks to speak. Leave from the screen or its notification.
  Administrators start a voice chat with "Start voice chat" on the info page and can end it for everyone. Who is
  speaking follows what Telegram reports and may lag a second or two.
- Live streams: a channel's live stream opens the same way and plays full screen; leave the screen and it goes on in
  picture-in-picture with Leave.
- Video call buttons: the call button in a conversation's top bar, and the "Call" button on a profile, now open a
  small menu with "Voice call" and "Video call" where the other person's app takes video calls and your phone has a
  camera; elsewhere a tap calls at once, as before. Calling back from a call in the chat keeps its kind: a missed
  video call calls back with your camera on.
- Delete account: Settings → Privacy and security → Delete account deletes your Telegram account, after your 2-step
  verification password where you set one and a confirmation, and signs out. The same page sets how long your account
  may stay unused before Telegram deletes it (1 to 24 months).
- Chat folders: Settings → Chat folders lists your folders as the tabs above your chats show them. Create a folder,
  rename it, give it an icon, choose the chats and kinds of chats (contacts, groups, channels, bots…) it shows and
  those it leaves out (muted, read, archived), or delete it. Drag a folder by its handle, or touch and hold it, to
  move its tab. Telegram's suggested folders can be added with one tap. Links to Telegram's folder settings open
  the page too.
- Shared folders: a folder link (`t.me/addlist/…`) shows the folder and its chats. Pick the chats you want to join
  and add the folder with one tap, or join the chats added to a folder you have. Nothing is joined until you tap.
- Stickers: Settings → Stickers lists your sticker sets in the order the sticker panel shows them. Drag a set by its
  handle, or touch and hold it, to move it; tap it to share its link, archive it or remove it, with "Undo" right
  after. Trending stickers shows the sets popular on Telegram and Archived stickers the ones you archived, each with
  "Add".
- Sticker set links: a sticker set's link (`t.me/addstickers/…`) shows its stickers, to add the set with one tap; the
  sets in Settings → Stickers open the same way.
- Android Auto (the Play services build): message notifications show in the car, are read aloud and take spoken
  replies; Wear OS watches show them with Reply and Mark as read, as before (`docs/ANDROID_AUTO.md`).
- Send with Ctrl+Enter: Settings → Appearance → Chats can make Ctrl+Enter send a message from a hardware keyboard, Enter
  then starting a new line.
- Voting in polls: tap an answer to vote, or check several and tap Vote where the poll allows more than one. Once you
  voted, or the poll is closed, each answer shows its share of the votes as a bar with its percentage, your answer
  marked; in a quiz the right answer is marked green and a wrong one red, with the quiz's explanation below. A public
  poll's "View votes" shows who chose each answer, and tapping someone opens their profile. Long-press a poll to take
  your vote back (where the poll lets you) or, for your own polls, to stop it for everyone. A poll you can't vote in
  says why, for example when only members may vote.
- GIFs in the sticker panel: a third tab shows your saved GIFs and searches GIFs as you type, through the bot
  Telegram uses for it. Tap one to send it; touch and hold a saved one to remove it.
- Change number: Edit profile shows your phone number with "Change", which moves your account to a new number with
  the code Telegram sends it, as at sign-in: the country picker, live formatting, the resend countdown.
- Birthday: Edit profile adds, changes or removes your birthday, with or without its year, and shows who can see it;
  "Birthday" joins the privacy settings in Privacy and security.
- Privacy exceptions: every privacy setting's "Always allowed" and "Never allowed" open a page of their own, where you
  add people and groups from your chats or remove them.
- Privacy: "Messages" sets who can start a chat with you (everybody, or your contacts and Telegram Premium
  subscribers, where Telegram lets you choose it); "Last seen and online" can hide your read time; "Bio" joins the
  privacy settings.
- Login email: Privacy and security → Account shows the email Telegram can send your login codes to, and changes it
  with a code sent to the new address.
- Auto-delete messages: Privacy and security → Account sets a timer for the chats you start from then on (off, a day,
  a week or a month); their messages are deleted for everyone once it runs out.

### Changed
- Voice messages pause the music another app plays only while they play, and it plays on after them. A call pauses
  a voice message or video that plays.
- The chat list does less work while it scrolls: rows no longer paint a background that matches the list behind them,
  avatars with a photo skip laying out the initials it covers, and rows set up their swipe feedback only when you
  swipe them.
- Pingogram starts with less work on the way to the chat list: notifications and share sheet chats that Android still
  shows from the last time are not posted again, the parts that follow notifications, calls, transfers and the widget
  start in the background, the `gms` build starts Firebase only when it needs it, and the screen is no longer drawn
  twice at the start for "Hide phone numbers".

### Fixed
- Contacts: at the largest font sizes, a phone number in the list of contacts to invite wraps to a second line instead
  of losing its last digits.
- Chats: while you select chats, the hidden "New chat" button no longer reacts to a tap in its corner, and screen
  readers no longer find it.
- Screen readers hear "Connected" once the connection is back after the chat list said it was connecting, and a
  conversation's title now says "Waiting for network…", "Connecting…" or "Updating…" in place of the status while
  Pingogram is not connected.
- Screen readers hear whether a voice recording is recording or paused, the folder tabs as selected tabs rather than
  checked buttons, and the media viewer's caption as a button that expands and collapses.
- Your own reactions show by more than their color: their badge on a message has a ring in your theme's accent color,
  and so do their tiles in the reactions sheet.
- Screen readers join the parts of a chat row, a message, a search result and other descriptions with the language's
  own punctuation, and the people a new group could not add are listed the way the language lists names.
- At large font sizes, names under search's top people and the story rings take two lines instead of being cut, and
  nothing else is cut off: a file's download progress, the pinned messages bar's "4 of 5", the auto-delete choices
  of a new group and the names of the people picked for it. A secret chat's self-destruct timer badge no longer hides
  the timer.

## [0.5.0] - 2026-10-23

### Added
- Keyboard and mouse on tablets, Chromebooks and DeX: press Tab to move through the chat list and the conversation,
  and Enter on a chat to open it with the cursor in the message field; Esc goes back to the chat list without closing
  the chat. On a message, Enter, the Menu key, Shift+F10 or a right click open its actions, and Esc closes them.
  Ctrl+F searches the chat. In the media viewer, the arrow keys go to the previous and next photo or video, + and −
  zoom (or Ctrl and the mouse wheel), 0 fits the photo again, Space plays or pauses a video and Esc closes it; in
  stories, the arrow keys go back and forward, Space pauses and Esc closes. A sender's name and picture in groups now
  show when the mouse is over them or they have the keyboard's focus.
- Stories: the chats with stories show as rings at the top of the chat list, a coloured ring while there is something
  you haven't seen. Tap one to watch: photos stay for five seconds, videos play once (with a mute button), and the
  next story and the next chat's follow by themselves. Tap the right side for the next story, the left for the
  previous one, hold to pause, swipe sideways to another chat and down to close. You can react with an emoji, and
  reply privately to people's stories. Stories you watch are marked as seen, as in Telegram's apps; Pingogram has no
  way to watch them unseen, and doesn't post or save stories.
- Chat export: "Export chat" on a profile or a group's or channel's info page (Saved Messages: on your own profile)
  writes the chat's history into a folder you choose, as a page to read in any browser (HTML) or as data (JSON), with
  the photos, videos, voice messages and files you pick up to a size you set, and all messages or those from a day
  on. It goes on in the background with a notification you can cancel it from; a cancelled export leaves nothing
  behind. Nothing is uploaded. Secret chats and chats whose owner turned off saving can't be exported.
- Video in calls: turn your camera on during a call with the new Camera button, and see the other person's video
  full screen with your own picture in a corner, where you can switch between the front and back cameras. A video call
  says "Incoming video call" and is answered with your camera on once Pingogram may use it; Pingogram asks for the
  camera the first time you turn it on. Your video goes to the other person only, end-to-end encrypted. Leaving a
  video call keeps it going in picture-in-picture, with Hang up. On mobile data, when roaming or with Data Saver your
  camera sends a smaller picture, and so it does after the connection was lost once in the call. (Video call buttons
  in conversations and profiles come next; until then, turn the camera on during a call.)
- Custom emoji: messages show the custom emoji people send, animated ones playing, in place of the regular emoji they
  stand for, which shows until the picture is there and is what you copy or hear with a screen reader. A message of
  only one to three custom emoji shows them large; single-color ones take the text's color. Reactions show theirs too,
  and so does the text field when you edit a message or open a draft that has some. Pingogram loads only those on
  screen, and offers no custom emoji of its own to add.
- Message translation: hold a message and tap "Translate" to read it in Pingogram's language (or your phone's, while
  Pingogram follows it). Telegram translates it, nothing else sees it; the message shows the translation with
  "Translated from …" next to its time, and "Show original" brings its text back. "Translate" is offered for messages
  your phone finds in a language you don't read (your phone's languages count as read); the language is told on your
  phone, without sending the text anywhere. Where Telegram suggests translating a whole chat (Telegram Premium), a bar
  at the top offers "Translate to English": tap it to translate the messages on screen as you scroll, tap again for
  the originals, or close it for that chat.
- Search in a chat: the search button in a conversation's top bar searches its messages (a topic's or a thread's in
  those). The arrows below go through what it found, newest first, showing each message in the chat with the words
  you searched marked, and "3 of 17" says where you are. In groups you can search one member's messages, also
  without typing anything, and the calendar jumps to the first message of any day. Back closes search. In secret
  chats the encryption key now opens from the self-destruct timer's sheet, as the top bar holds search and the timer.
- A store listing for F-Droid clients and IzzyOnDroid (descriptions, icon, feature graphic and screenshots), and
  unsigned release builds for stores that sign builds themselves (docs/RELEASE.md).
- Bot keyboards: a bot's keyboard now shows in place of your phone's keyboard, with a button in the message field to
  switch between the two. Keyboards that are meant to be used once put themselves away after a tap, and keyboards a
  bot keeps on screen come back whenever your phone's keyboard closes. A button can send its text, share your phone
  number (after you agree), your location (through the usual location sheet), a new poll or quiz, people you pick or
  one of your groups or channels (Pingogram shows only those the bot allows and says what the bot gets). When a bot
  asks for a reply, the field starts replying to its message with the bot's hint. Mini App buttons say that Pingogram
  can't open them yet.
- Send feedback: Settings → About → "Send feedback or report a bug" prepares a report on your phone (the app's version,
  your phone and Android version, the last crash and the end of the connection log, with messages, names and phone
  numbers taken out) that you read first and then share with an app you choose or open as a GitHub issue. Pingogram
  sends nothing by itself.
- Bot buttons: the buttons bots put under their messages now show, in rows under the message, and change when the
  bot updates them. A button can answer with a short notice or an alert, open a link (Pingogram asks first when the
  button's text hides where a web link goes), log you in to a site with your Telegram account after you agree (and
  only lets the bot message you if you allow it), ask for your 2-step verification password, put an inline query
  ("@bot …") into this chat's message field or into a chat you pick, copy a text, or open a profile. A button
  waiting for its bot shows a small progress indicator. Mini Apps, games and payments are not supported yet, and
  Pingogram says so.
- Bot commands: in chats with bots, a "/" button at the start of the message field lists the bots' commands with
  what each does (in groups, which bot it belongs to, with search when there are many). Tap one to send it, or the
  arrow beside it to put it into the field and add something after it. Typing "/" suggests the matching commands
  above the field; on a keyboard, the arrow keys pick one, Enter sends it and Tab puts it into the field. The
  attachment button moves to the end of the field in these chats.
- Bots you have not used yet show what they can do, with their picture, and a "Start" button that starts them. Links
  that start a bot (`t.me/bot?start=…`) open its chat with "Start" ready; nothing is sent until you tap it.
- A bot's menu button appears at the start of the field. Bots whose menu opens a Mini App say that Pingogram can't
  open Mini Apps yet.
- Inline bots: type a bot's username and a space at the start of the message field, such as "@gif cats", and its
  results show above the field: GIFs, photos, stickers and videos in a grid, articles, places, songs and the like in
  a list, more loading as you scroll. Tap one to send it (replying, if you are), or hold it to send it without sound
  or schedule it; on a keyboard, the arrow keys pick one and Enter sends it. The bot's hint shows in the field until
  you type. Bots that ask where you are ask you first, once per bot until Pingogram restarts; "Not now" searches
  without your location. Games from inline bots can't be played yet.
- App shortcuts: long-press Pingogram's icon for New chat, Search and Saved Messages.
- Voice calls: Pingogram rings with your ringtone when someone calls, on the lock screen too, where you slide to answer
  or decline, or decline and write a message instead. During a call you can mute, switch between the phone, the speaker
  and a wired or Bluetooth headset, and put the call on hold; the screen turns off when you hold the phone to your ear.
  Four emojis show when the call is end-to-end encrypted: if the other person sees the same ones, nobody is listening
  in. Calls work with your headset's buttons, your car and your watch, and a phone call puts a Pingogram call on hold.
  Pingogram asks for the microphone before your first call, and on Android 12 and later for your Bluetooth headsets.
- Incoming calls now ring in their own "Calls" notification channel with your ringtone; the call you are in shows in
  "Ongoing calls".
- Color themes: Settings → Appearance → Theme lets you pick your wallpaper's colors, Pingogram's blue or one of twelve
  more (blue, teal, green, lime, yellow, orange, red, pink, purple, indigo, brown and monochrome), as round color
  chips, with a preview of a chat and messages in the theme. Dark theme, AMOLED black and contrast work
  with every theme, and the splash screen follows it (Android 13+). It replaces the "Dynamic color" switch.
- A home screen widget of your recent chats with their unread counts: tap a chat to open it, or the pencil for a new
  chat. It updates when your chats change, never on a timer, and shows no chats while a passcode lock is set.
- Chat appearance (Settings → Appearance → Chat appearance): message text size from 85% to 130%, how round message
  bubbles are, and a wallpaper behind the messages, a tint or a gradient in your theme's colors, with a live preview.
  Every conversation shows them.
- Pingogram can be translated on Hosted Weblate (docs/TRANSLATING.md). A language appears in Settings → Language and
  in Android's app languages once 80% of the app is translated; the rest shows in English.

### Changed
- Tapping the title of Saved Messages opens your own profile, with its shared media and "Export chat".
- Pingogram reaches its chats sooner after a cold start: it prepares TDLib's database key while TDLib starts, loads
  its font before the first frame needs it, checks the network off the main thread, and redraws the home screen
  widget a few seconds after the start instead of while the chats load.
- The chat list and conversations prepare the rows just ahead while you scroll and keep those you just passed, so
  scrolling, and flinging back, has less to do in each frame.

### Fixed
- Unencrypted web traffic is now refused on Android 8 and 9 too, as later versions already did. Pingogram never
  used any; this makes sure no part of it can.
- The pinned messages bar counted its messages backwards. It now counts from the oldest, as the chat shows them, so
  the newest pinned message is "5 of 5" with its mark at the bottom, and the list of pinned messages starts with the
  oldest. The bar now also follows the chat as you scroll: it shows the pinned message just above what is on screen,
  so the newest one at the bottom of the chat and older ones as you scroll up. Tapping it still jumps to that message
  and moves on to the next older one, in forum topics and comment threads too.
- Accessibility (docs/audit/accessibility.md):
  - The navigation bar's tabs take taps over the bar's whole height.
  - Field errors after sign-in steps, 2-step verification and group editing are announced to screen readers.
  - Rows that copy, call, terminate a session or open shared media say so to TalkBack.
  - Each language in Settings → Language is read in its own voice and direction.
  - The calling codes in the country picker read "+44" in right-to-left languages.
  - At large font sizes, a profile's long "last seen" no longer hides its "Scam" or "Fake" label, page titles end in an
    ellipsis, and the contact form's choices wrap instead of being cut.
  - TalkBack's slider adjustment now saves the slow-mode delay it lands on.
  - The widget shows and reads muted chats and mentions, and its badge grows with the font size.

## [0.4.0] - 2026-10-22

### Added
- Very wide windows (1600 dp and more, e.g. a desktop or an external display): a profile or a group's or channel's
  info opens beside the conversation, as a third pane, instead of covering the chats. Drag the handle between them to
  make it narrower or wider; back closes it first.
- On tablets and other wide windows, a chat opened from a link, from search or from a profile's "Message" now opens
  beside the chat list instead of covering it.
- The conversation's avatar grows into the profile or info page it opens (unless animations are off).
- Share into Pingogram: text, links, photos, videos and files shared from other apps open a "Send to" sheet with your
  chats (Saved Messages first, and search). Pick one chat to open it with the text in the message field or the files
  ready to send, so you can check and add to it before tapping send; pick several to send it to all of them at once,
  with an optional comment. `t.me/share` links open the same sheet. Your most recent chats also appear directly in
  Android's share sheet (Android 11 and later). A share waits until you are signed in and the app is unlocked, and
  Pingogram needs no storage permission for it.
- Contacts: the Contacts tab lists your Telegram contacts alphabetically, with who is online and when the others were
  last seen, and a letter index along the edge of long lists to jump to a letter. Search filters the list as you type.
  Tap a contact to open your chat; long-press to edit or delete them. Add contacts by phone number or by username;
  if a number is not on Telegram yet, you can send its owner an invitation to Telegram through any app. "Invite
  friends" shares the same invitation. New chat's "New contact" opens Add contact too.
- Secret chats: end-to-end encrypted chats that live on this phone only show a lock before their name in the chat
  list and the conversation. While one waits for the other person to come online, the chat list and the conversation
  say so and the composer explains why you cannot write yet; an ended one says "Secret chat ended". Their start
  explains what a secret chat is, and Pingogram blocks screenshots and screen recordings while one is open, its
  photos and videos in the media viewer too.
- Self-destruct timer in secret chats: the timer button in the conversation's top bar picks how long after reading
  new messages delete themselves on both phones, from 1 second to 1 week, and shows the timer on a badge. Messages
  sent with a timer show it beside their time.
- Encryption key: the key button in a secret chat shows its key as an image and as 32 pairs of characters, to compare
  with the other person's screen, and can end the secret chat for both of you.
- Contacts sync, off unless you turn it on (on the Contacts tab or in Settings → Privacy and security): Pingogram
  explains first that the names and phone numbers of your phone's contacts go to Telegram, which finds who of them
  uses Telegram, then Android asks for access to your contacts. While it's on, the people it found are marked on the
  Contacts tab, and the rest are listed under "Invite to Telegram", each with an Invite button that opens your
  messaging app. Your contacts are read only when you turn it on, open Contacts (at most every few hours) or tap
  Sync now, never in the background. Turning it off deletes the imported numbers from Telegram and points you to
  Android's settings to take back the access.
- Profiles: tap the name at the top of a chat with someone, a sender's photo or name in a group, or a mention in a
  message to see their profile, with their photos, bio, username, phone number (if they share it) and birthday. From
  there you can message them, mute them, start a secret chat (after a short explanation of what that is), add them to
  your contacts or edit their contact, block or report them, and copy or share their username. Below, their shared
  media: photos and videos, files, links, voice messages, music and GIFs from your chat, each opening where it
  belongs. On tablets the shared media sit beside the profile.
- New groups and channels: New chat's "New group" lets you pick people from your contacts (search them, tap to pick,
  tap a chip to undo), then name the group, give it a photo and choose whether its messages delete themselves after a
  day, a week or a month. "New channel" asks for a name, a description and a photo, then whether the channel is
  private, with an invite link to copy or share, or public, with a t.me link checked as you type, and finally lets you
  add subscribers from your contacts or skip that. If someone's privacy settings keep Telegram from adding them,
  Pingogram tells you who and offers to share the invite link instead. The new chat opens once it is ready.
- Group and channel info: tap the name at the top of a group or channel to see its photo, name, whether it is public
  or private and how many members or subscribers it has, its description with links, and its public link or, for
  admins, its invite link, to copy, share or show as a QR code. Mute or leave it from there, clear its history, and,
  if you own it, delete it for everyone; each asks first. Below: the first members with their role (owner, admin or
  their tag) and the group's shared media. "See all members" lists every member, with search and, for admins, the
  admins, restricted and removed users.
- Group administration, as far as your admin rights allow: change or remove the group's or channel's photo (picked
  with Android's photo picker, without any permission, its upload's progress around it) and edit the name and
  description; choose what members may
  do and set slow mode; promote members to admins and choose their rights, restrict, remove or let back removed
  users, one person at a time; and manage invite links: create links with a name, an expiry, a member limit or admin
  approval, edit, revoke and delete them.
- Telegram links open in Pingogram: `tg://` links, and `t.me`, `telegram.me` and `telegram.dog` links from other apps
  or tapped in messages, bios and sponsored messages. A username opens the person's profile, or the chat of a bot,
  group or channel; a phone number or contact link the person's profile; a message link the chat at that message;
  links to Saved Messages, Contacts, Settings and its pages, Edit profile, New chat and search open those screens. A
  link with a suggested text puts it in the chat's composer, never sending it. Links Pingogram can't open yet say so,
  and web links among them offer "Open in browser". Pingogram never uses login codes from links. A link opened while
  you are signed out opens once you've logged in, and one opened while the app is locked after you unlock it. On
  Android 12 and later, Settings → About → "Open Telegram links" lets Pingogram open `t.me` links instead of the
  browser.
- Joining by invite link: an invite link (`t.me/+…`) opens a sheet with the group or channel's photo, name, description,
  how many are in it and a few members you may know. Nothing happens until you tap "Join"; where admins accept new
  members, "Request to join" sends a request and says so. A link that expired says so; if you're in the chat already,
  it opens at once. Public groups and channels you're not in show "Join" in place of the composer, and search finds
  them by a typed `@username` or `t.me/` link too.
- Scan QR codes: the Contacts tab's QR button opens a scanner that reads Telegram QR codes with the camera, or from an
  image you pick. Pingogram asks for the camera only when you open the scanner, after saying why, and only uses it
  there; codes are read on your phone, and nothing the camera sees leaves it. A code that isn't a Telegram link shows
  its text, which you can copy. Phones without a camera can still scan from an image.
- Link desktop device: Settings → Privacy and security → Active sessions → "Link desktop device" scans the QR code
  Telegram shows on your computer. Pingogram asks before logging the other device in, also for a login code opened
  from another app, then shows the new session; an expired code says to show a new one.
- Your QR code: the Contacts tab's other QR button shows a QR code of your profile link with your photo and name, to
  share or to let others scan. Without a username, it's a temporary link and says how long it works.
- Boosts: admins of a channel or supergroup see its boost level, its boosts and how many more the next level needs in
  its info page; boost links open the same page. Pingogram shows boosts but doesn't give them.
- Pinned messages bar: a chat with pinned messages shows the pinned one at the top of the conversation, with "2 of 5"
  where there are several. Tap it to jump to the message; each tap then moves on to the next older pin. The list button
  shows them all, and the close button unpins the message if you may, or hides the bar until something new is pinned.
- Forum topics: groups with topics open their list of topics, General first, then pinned ones and the most recent,
  each with its icon, its last message, the time and its unread messages and mentions; closed topics show a lock.
  Opening a topic shows its messages, and what you send goes there; closed topics say that only admins can write.
  On tablets the topic opens in place of the list beside the chats, and Back returns to the topics.
- Comments: channel posts show "12 comments" (or "Leave a comment") under them where the channel has a discussion
  group, and group messages show "3 replies" once someone replied in their thread. Tap it to read the thread, the post
  first, and to write into it; where the group lets anyone comment, you can without joining.

### Changed
- A more compact look: the navigation bar at the bottom, the search button beside it and the "New chat" button are
  smaller, and the top bars and folder tabs of the chat list, the archive and Contacts are lower, so more chats fit on
  the screen.
- The message bar is now a rounded field with "+" at its start and the emoji and gallery
  buttons at its end, beside one round button that records voice messages or sends. Hold the send button to send
  without sound or to schedule the message.
- Photos, videos and albums in a conversation are wider on phones, so their captions take fewer lines.
- Pingogram starts faster right after installing, about a quarter faster from cold: it now ships a Baseline Profile, so
  Android compiles the code used at start ahead of time instead of while you use it.

### Fixed
- Coming back to Pingogram after a while in another app no longer leaves it "Connecting…" until it is closed from the
  recent apps: it now tells Telegram's library when it is in use, which then reconnects at once.
- Swiping a photo down to close it sometimes closed the chat too; it now closes only the photo.
- A photo opened from a chat shows the picture the chat already loaded at once, instead of loading it again.
- The "New chat" button no longer stutters as it grows into New chat or shrinks while the list scrolls.

## [0.3.0] - 2026-10-21

### Added
- Releases now include a second set of APKs with "-gms" in their names, for phones with Google Play services: they get
  notifications through Google's push service even when Pingogram is closed, without "Keep connected". The plain APKs
  stay free of Google services. Both are the same app, so installing one replaces the other and keeps your data.
- Swipe to reply: swipe a message toward the other side of the screen (to the right, or to the left in right-to-left
  languages) and let go once the reply icon pops to start a reply to it, with a short vibration as you pass the point.
  A short swipe just springs back. Messages still being sent, or chats you cannot write in, do not reply.
- Copy part of a message: long-press a message, then long-press its text in the lifted message to select words, and
  copy them from the menu that appears.
- Forward from the media viewer: the toolbar starts with Forward wherever Telegram lets the photo, video or GIF be
  forwarded (never for protected content). It opens the same forward sheet as the conversation, over the viewer, and
  after forwarding to one chat the snackbar there offers to open it.

### Changed
- On Android 16, the progress of files you send or download shows as a Live Update in the status bar and on the lock
  screen while Pingogram is in the background. Android's settings can turn it off for Pingogram.
- License: Pingogram stays GPL-3.0-or-later, with an additional permission to combine it with Google's Play services
  and Firebase libraries, which the "-gms" builds need (`LICENSE-EXCEPTION.md`).
- Settings on tablets and other wide windows shows its pages beside the list of settings, as the chats do: the page
  you pick opens beside them, the pages it leads to open in its place, and back returns through them. Phones keep
  opening each page full screen.
- Settings pages have the large title of Settings itself, which shrinks into the top bar as you scroll, and line up
  with their content on wide windows; on tablets and unfolded phones their content keeps a wider margin from the edges.
- Long-pressing a message now lifts it out of the conversation, which blurs behind it (on Android 12 and later), with
  its quick reactions above it and its actions in a menu right below it; if the message is too
  close to an edge, everything slides into view. Tap outside or go back to close it. With TalkBack, and in windows too
  short for the menu (phones in landscape), the actions still open in the sheet from the bottom.
- Settings look more like Android 16's: each row's icon sits in a small colored circle, one color per group; switches
  show a check in their knob when on, and buzz lightly as they turn on and off; the theme and contrast choices are a
  row of joined buttons that tick as you choose. Edit profile's fields sit directly on the page as rounded fields,
  without a box around each. With AMOLED black on, settings pages are black and their rows dark grey, rather than the
  other way round. Blocked users have an "Unblock" button instead of an X, and their phone numbers are formatted, and
  names, usernames and devices from other languages read in their own direction. The switches of a new poll and of
  forwarding show the same check.
- The message composer is slimmer: the field is a filled, rounded pill with the emoji
  button inside, "+" in a tonal circle attaches, and sending is a small icon button with its menu (without sound, at
  a time) beside it, so the field keeps most of the width even with large text. The bar is lower, the voice recording
  bar matches the field, and on tablets the composer is no wider than a message can be. Text written in a
  right-to-left language now lines up to the right as you type it.

### Fixed
- Names in Hebrew or Arabic no longer jumble the sentences around them, and English names no longer do in a
  right-to-left language: "… is typing", "Forwarded from …", group events such as "… joined the group", the sender
  before a chat's last message, "Forwarded to …" and the delete dialogs keep their words in order. Phone numbers and
  email addresses in the sign-in steps stay left to right. Settings too: "… unblocked" in Blocked users, the devices
  and places in Active sessions, the recovery email and password hint of 2-step verification, and usernames in Edit
  profile.
- The reply bar above the composer, chat names in the forward and "Send messages as" sheets and file names before
  sending now read in their own direction, like messages; a location's coordinates read left to right before you send
  it.

## [0.3.0-beta.3] - 2026-10-21

### Added
- Send as a channel: in groups and channels where you can post as a channel you own or anonymously, the composer
  starts with the avatar of who your messages go out as. Tap it to choose your account, one of your channels or
  "Anonymous admin"; the choice is kept for the chat. Channels that only Telegram Premium users can post as are shown
  but cannot be chosen.
- Emoji and stickers: the smiley at the start of the message field opens a panel in the keyboard's place, at the
  keyboard's height, so nothing jumps when you switch back and forth. The Emoji tab has every emoji your phone can
  show, by category, with the ones you used last first; tapping one puts it where the cursor is, and the panel's
  backspace deletes a whole emoji at a time. The Stickers tab has your favorite and recently used stickers and every
  sticker set you added, each a tap away in the row at the top; tapping a sticker sends it right away, as a reply if you
  were replying. Back or the keyboard button brings the keyboard back.
- Animated stickers play, in chats and in the sticker panel, once they are downloaded. To save battery, at most eight
  play at once, only while they are on screen and Pingogram is in front, and not at all when animations are turned off
  in Android's settings. Video stickers still show a still picture.
- Files you send and files you tap to download keep going when you leave Pingogram: while they are on their way, a quiet
  notification in the new "Transfers" channel shows how many files and how much of them, with "Cancel", and it goes
  away a moment after the last one. Files you save from a selection count too. Photos and videos that download by
  themselves never keep Pingogram running in the background.
- Language: Settings → Language chooses Pingogram's language apart from your phone's, or follows the phone's (the
  default). Pingogram ships in English for now; the page lists every language once translations arrive. On Android 13
  and later the choice is the same as in Android's own app language settings, which the page also opens; on Android
  8 to 12 Pingogram keeps it itself.
- Two-step verification in Settings → Privacy and security: set a password with a hint and a recovery email (confirmed
  with the code Telegram sends there), change it, turn it off, or change the recovery email, each after entering the
  current password. A forgotten password is reset with a code sent to the recovery email, or, without one, after
  Telegram's waiting period of several days, which the page shows with when it ends and lets you cancel. A recovery
  email still waiting for its code can be confirmed or dropped later. Wrong passwords and codes show at the field,
  and when Telegram asks to wait, a countdown says how long.
- Send your location: "Location" in the attach menu finds where you are and shows the coordinates and how accurate
  they are, improving while you look, with "Open in maps" to check them in your maps app. Send it now, without sound or
  at a time. Pingogram explains why before Android asks for the location, uses it only while the sheet is open, never
  in the background, and works without Google Play services. If you allow only an approximate location, that is what
  is sent, and the sheet offers to ask for the precise one; if location is turned off, a snackbar takes you to the
  setting.
- Automatic download: Settings → Data and storage now says what downloads by itself on mobile data, on Wi-Fi and while
  roaming, and each opens a page with switches for photos, videos and GIFs, files, and voice and video messages, with a
  size limit for videos and for files. By default Wi-Fi downloads photos, videos up to 10 MB, files up to 3 MB and voice
  and video messages; mobile data downloads photos; roaming downloads nothing. Conversations follow the network you
  are on: a photo that doesn't download by itself shows a download button, and other media downloads when you tap it,
  as before. While Android's Data Saver is on, nothing downloads by itself on mobile data. Stickers, profile photos and
  previews always download.
- Select messages: "Select" in a message's actions starts selection mode. Tap or long-press other messages to select
  or deselect them (an album as a whole); selected messages turn a different color and show a check. The top bar
  shows how many are selected, and a toolbar in place of the composer copies their texts (several at once with who
  sent them and when, as the official apps do), forwards them, reports them or deletes them, offering only what
  Telegram allows for every selected message. Back or the close button leaves selection mode, which also survives
  turning the phone. With TalkBack, each message says whether it is selected and can be selected from its actions.
- Report messages: "Report" in a message's actions (and in the selection toolbar) where Telegram allows it asks the
  reasons Telegram offers, and a comment where it wants one, then thanks you once the report is sent.
- Save to Downloads: documents, music, videos, GIFs and photos can be saved to your phone's Downloads folder (in a
  Pingogram folder) from a message's actions, where the chat allows saving. A file that isn't on the phone yet
  downloads first. A snackbar confirms it, with a button that opens the file. On Android 8 and 9 Pingogram asks for
  storage access first.
- Notifications for new messages, mentions, new secret chats and calls, while Pingogram is running. Each chat gets one
  notification that shows its latest messages with who sent them and their photos; media show as "Photo", "Voice
  message" and so on, and chats whose previews you turned off show "New message". Muted chats and exceptions work as
  in your other apps, and a notification goes away once you read the chat anywhere. Only new messages make a sound:
  updates, messages sent silently and the chat you are looking at stay quiet.
- Reply right from a notification, or mark the chat as read; tap a notification to open its chat.
- Notification channels for private chats, groups, channels, calls and everything else, so you can set their sound
  and importance in your device's settings. On Android 11 and later, chats show in the conversations section of the
  notification shade, where you can make one a priority conversation.
- On Android 13 and later, the chat list explains why Pingogram asks to show notifications before it asks. Choose
  "Not now" and it won't ask again; if you refused before, it offers your device's notification settings instead.
- Settings → Notifications: turn notifications and message previews on or off for private chats, groups and
  channels, choose whether mentions and replies notify in muted groups and whether pinned messages notify, and open
  each kind's sound and vibration in your device's settings. These settings belong to your Telegram account, so they
  apply on your other devices too. Exceptions lists the chats with settings of their own and whether they are muted
  (and until when); tap one to mute it for an hour, 8 hours, a day or for good, unmute it or let it follow the default
  again. "Reset all notification settings" restores everything after asking. If your device blocks Pingogram's
  notifications, the page says so at the top and helps you turn them back on.
- "Keep connected" (GitHub and F-Droid builds, off by default): keeps Pingogram connected in the background, so new
  messages notify at once, at the cost of some battery. A quiet notification shows while it is on, with "Turn off".
  It starts again after your device restarts, but only if you turned it on, and stops when you log out.
- Sponsored messages: channels and chats with bots show Telegram's sponsored messages as a card labelled
  "Sponsored" (or "Recommended" for a recommended channel) below the newest posts, with the advertiser's button.
  Tap the button, a link or the picture to open it. The info button shows "About this ad": who placed it and more
  about it, and lets you report it, with the reasons Telegram asks for.
- A reactions picker: the + button at the end of a message's quick reactions shows every reaction you can add in
  that chat, the chat's most used ones first, then your recent ones and the popular ones, with those you added
  marked. Tap one to add it, or tap it again to take it back. The picker also shows every reaction already on the
  message with how often it was added. Reactions that need Telegram Premium only show if you have it. Custom emoji
  reactions show as a still picture where Telegram has one.
- Open-source licenses: About now lists the libraries, fonts and icons Pingogram is built with, each with its
  version and license. Tap one to read the full license text, which you can select and copy, and to open its
  website. The list is made from the app's own build, so it always matches what you installed, and it works
  offline.
- Push notifications for builds with Google Play services (the "gms" build, not yet published): new messages arrive
  through Firebase Cloud Messaging even when Pingogram is closed. Telegram encrypts each push for your device, so
  Google only sees that something arrived. The GitHub releases stay free of Google's services.
- Forward messages: "Forward" in a message's actions (where Telegram allows it; protected content can't be forwarded)
  opens a sheet with your chats, Saved Messages first, and a search. Pick one or more chats you can write in, add a
  comment if you like, and send. "Hide sender's name" sends copies without "Forwarded from", and for photos, videos
  or files with a caption "Hide captions" leaves the captions out. An album is forwarded whole. A snackbar confirms
  it, and when you forwarded to one other chat, opens that chat.
- A "New chat" button on the chat list. It shrinks to an icon while you scroll down and grows back when you scroll
  up, and opens a New chat screen that grows out of it, with your contacts to start a conversation with. New group,
  New channel and New contact are listed there and come in a later version. An empty chat list offers the same
  button.
- More you can do with a photo or video you are viewing: delete it (where Telegram lets you, for yourself or for
  everyone, after asking), jump to it in its chat with "Show in chat", and copy a photo to paste it into another
  app. Copying and sharing stay off in chats that don't allow saving their content.
- Passcode lock: Privacy and security → Passcode lock asks for a PIN of 4 to 8 digits, or a password, whenever you
  come back to Pingogram: immediately, or after 1 minute, 5 minutes or an hour in the background, and always after a
  restart. On Android 10 and later you can unlock with your fingerprint or face instead. While locked, nothing of your
  chats shows, screenshots are blocked, and a notification you tap opens its chat only after you unlock. "Hide content
  in recent apps" keeps your chats out of the recent apps screen (before Android 13 this also blocks screenshots).
  After five wrong tries the lock makes you wait, longer each time. If you forget the passcode, you can log out to
  remove it. Changing or turning off the passcode asks for it first.
- Search filters: chips under the search field narrow the results to chats, contacts, messages, media (photos and
  videos) or links. Media and Links also work without typing anything, showing every photo and video or every link
  in your chats.
- On tablets and other wide screens, search opens in the chat list's place next to the conversation, and a chat or
  message you find opens beside it. Back closes that conversation first, then search.
- Voice messages: while the message field is empty, a microphone button sits where the send button goes. Hold it to
  record and release to send; slide toward the start to cancel, or slide up to keep recording hands-free, then send,
  delete or pause and go on. The recording shows how long it is and a live waveform of your voice, and the message
  replies to the message you are replying to. Recordings shorter than a second aren't sent. With a screen reader or
  a keyboard, the button records hands-free right away. Pingogram asks for the microphone the first time you hold the
  button and explains why first; if you refused, it offers your device's settings. Leaving the app or turning the
  phone pauses a recording, which waits for you to go on, send or delete it.

### Changed
- Pingogram now shows every screen in its own languages only: built-in texts of the libraries it uses (the date
  picker, for example) no longer switch to your phone's language when Pingogram has no translation for it, and the
  download is a little smaller.
- Search looks like the rest of the app: results come in rounded groups under their headings, one wavy progress line
  under the search field replaces the loading animations in every section, a section that failed shows its error in
  a red box with "Try again", and the search screen grows out of the search button and shrinks back into it.
- The login screens are clearer and fit wide and landscape screens: each step starts with a large title under a
  shaped icon, which turns into a warning sign when something needs fixing or Telegram asks you to wait. "Next" is a
  normal-sized button at the bottom right, with the other choice ("Log in with QR code", "Wrong number?", "Forgot
  password?") at the bottom left. On tablets and on phones held sideways the title sits beside the form, so "Next"
  is always on screen without scrolling.
- Logging in is tidier: the country is a field with a drop-down arrow like the number fields next
  to it, and the country list has a proper search bar and highlights the country you have. Codes show larger and
  centered, with digits evenly spaced, and codes sent by email can be filled in by your password manager or
  keyboard, like SMS codes. On Android 14 and later the phone gives a short confirming buzz when Telegram accepts a
  code or password, and a different one when it's wrong. The offline and "Too many attempts" banners have an icon,
  and the wait before trying again or getting a new code shows as a shrinking ring next to the time. Swiping back
  slides in the previous step as you swipe, so you can see where you'll land before letting go.
- The chat list is denser: a slimmer top bar that no longer collapses, smaller avatars,
  a one-line preview of the last message, and a lower row of folder tabs. About nine chats fit on a typical phone
  instead of six or seven.
- Selected chats get rounded corners instead of turning into pills, and the buttons of the selection toolbar show
  their name on a long press.
- Folder tabs that don't fit scroll the selected folder into view and fade out at the edge, so no tab is cut off
  without a hint. A chat being swiped keeps its rounded shape as it slides.
- The "+N" badge under a message with many reactions now opens the reactions picker with all of them, instead of
  the message's actions. TalkBack offers the same as "All reactions".
- Chats without a photo show their initials in a circle in one of four calm colors, instead of six different shapes
  in seven colors, some of which stayed bright in dark theme. The chat open beside the list on a tablet keeps its
  avatar visible against the highlighted row.
- The app's own colors (when dynamic color is off or unavailable) are a more vivid blue, closer to the icon.
- Loading indicators show only when loading takes longer than a moment, so screens that load quickly no longer
  flash one.
- Opening a chat, the archive, search or a settings page now slides the new screen in from the side, and going
  back slides it out the same way, instead of fading. Switching tabs still fades.
- Phones in landscape show the navigation rail at the side instead of the floating bar, leaving more room for
  chats. On large tablets and desktop windows the rail is expanded, with each tab's name and a labelled Search
  button.
- On tablets and other wide windows, the chat list and the open chat each sit in their own rounded panel, and a
  handle between them resizes the list. With no chat open, the empty panel lines up with the list.
- Tap the Chats tab while you're on it to jump back to the top of the chat list. The highlight behind the selected
  tab in the floating bar now grows out from its middle.
- The Contacts tab has a title bar and a rounded panel like the Chats tab, says plainly that contacts are coming in a
  later version, and offers "New chat", which lists your contacts in the meantime.
- Empty and error screens feel calmer: the shape behind the picture turns gently now and then (it stays still when
  animations are turned off), and errors show a soft rounded shape instead of a spiky one.
- With very large text, the chat list shows each chat's time at the start of the message preview instead of beside
  the name, so long names are no longer cut short.
- On tablets and other wide windows, the chat list's title, connection status and folder tabs line up with the chats
  below them.
- Messages are tidier: a run of messages from one person shows the time only under the last
  one. Tap any message to see its time, and tap it again to hide it. TalkBack still reads every message's time.
- Message text sits a little closer to the sides of its bubble, so more fits on a line.
- Replies and link previews inside a message are rounded cards without the colored bar at their side.
- A message that could not be sent says "Not sent · Tap to retry" under it in red. Tap it to send the message again.
  The phone also vibrates briefly when a message fails to send while the chat is open (Android 14 and later). In
  channels and Saved Messages, messages being sent and failed ones now show it too.
- Reactions under a message are easier to tap: each reacts to touches a bit around it, without looking bigger.
- The media viewer's actions now sit in a floating toolbar at the bottom, each button named when you press and hold
  it, with further actions under "More options". On tablets the caption and the video controls no longer stretch
  across the whole screen.
- In a chat, the name at the top is set a little bolder, and while someone is typing three dots pulse before "is
  typing…". TalkBack announces when someone starts typing. The dots stay still when animations are turned off.
- Code, code blocks and hidden spoilers in messages sit on rounded backgrounds instead of square ones, and a hidden
  spoiler is a softer tinted block.
- The button that jumps to the newest message is the regular size of a floating button, with the number of unread
  messages on its corner.
- In dark theme, photos, videos and GIFs in a chat are slightly dimmed so they don't glare; the media viewer still
  shows them at full brightness.
- Custom emoji reactions that haven't loaded show a soft placeholder instead of a dark dot, and stickers without an
  emoji show a rounded placeholder while they load.
- The launch screen matches your theme: its background follows your wallpaper colors on Android 12 and later, and on
  Android 13 and later also your Appearance choices (light or dark, wallpaper or Pingogram colors, AMOLED black) from
  the next start on. It no longer cuts away: it fades out as its icon grows.
- With a keyboard, the focused button or row shows a ring instead of a faint tint, which is easier to follow on
  tablets and Chromebooks.
- Turning animations off in Android's settings now applies while Pingogram is open, and shapes that change, such as a
  selected chat's avatar turning into a check, switch at once instead of morphing.
- More buttons change shape while you press them: back and close buttons in top bars, the media viewer's buttons,
  dialog buttons and "Try again" buttons.
- With high contrast (in Appearance, or Android's contrast setting on Android 14 and later), text is slightly bolder:
  its strokes are thicker while it keeps its width, so nothing moves.

### Fixed
- Closing the media viewer no longer makes the photo's corners jump at the end: it shrinks back into exactly the
  shape it has in its message, including the square edge above a caption and the corners of an album.
- In right-to-left languages, the phone number at login reads left to right, the calling code first ("+44 7911
  123456"), instead of showing its digit groups and the "+" reversed.
- Messages, captions, chat names, previews, link previews, sponsored messages and times read the way they are written
  in any language: English in a right-to-left language keeps its punctuation at its end ("Thanks!", "9:41 AM",
  "@ada") instead of moving it to the start, and Hebrew or Arabic messages read right to left in an English layout. A
  shared contact's phone number and a location's coordinates read left to right.

## [0.3.0-beta.2] - 2026-10-19

### Added
- Pingogram has its own icon, with a themed version that follows your wallpaper's colors on Android 13 and later. It
  also shows on the splash screen, on the Welcome screen and, with the full logo, at the top of About.

### Changed
- The app's own colors, used when dynamic color is off or unavailable (before Android 12), are now built from the
  icon's blue instead of a placeholder pink.

### Fixed
- "Wallpaper colors" now follow the wallpaper on phones that publish its colors only the older way, such as Samsung
  phones with One UI, where the app showed the system's stock blue instead.

## [0.3.0-beta.1] - 2026-10-19

### Added
- You can write and send messages. Format selected text as bold, italic, underlined, strikethrough, monospace,
  spoiler or a link (from the selection menu, or Ctrl+B, I, U and K on a keyboard). Send without sound, or
  schedule a message for later. Unsent text is kept as a draft that syncs with your other devices. Where you
  can't write in a chat, a short note says why; channels you only read show no composer.
- Message actions: long-press a message (or use TalkBack's actions) for quick reactions, reply, copy text, edit,
  pin or unpin (in private chats also only for yourself), delete for you or for everyone, and send a failed
  message again, each only where Telegram allows it. A reply shows a bar above the composer and is kept in the
  chat's draft on all your devices; editing puts the message's text or caption, with its formatting, back in the
  composer. Tap a reaction under a message to add or remove yours.
- Attach photos, videos, files, contacts and polls: the attach button beside the message field opens Gallery (up to
  10 at once), Camera, File, Contact and, in groups, channels, bots and Saved Messages, Poll. Picked items show in a
  preview first, where you can remove some, add a formatted caption, and send now, without sound or later. Photos are
  sent upright, at most 2560 px and without location data; photos and videos go as albums of up to 10, files as
  albums of files. Polls can be anonymous, allow several answers, or be a quiz with one correct answer. A photo, video
  or file shows its upload progress in the chat; tap X (or TalkBack's "Cancel upload") to stop it.
- Settings shows your account at the top (photo, name, phone number and username) and has new Appearance, Data
  and storage, and About pages; Log out moved to the end.
- Appearance: a System, Light or Dark theme, AMOLED black for the dark theme, dynamic color from your wallpaper
  (Android 12+) and contrast (on Android 14+ it follows your device's setting). Changes apply at once with a
  smooth color fade, and the app always opens in the theme you chose.
- Data and storage: how much space downloaded files and the database use, and "Clear cache" to remove downloaded
  photos, videos, voice messages, music and files. Your chats and secret chats are not affected; files download
  again when you open them.
- About: the app version, a link to the source code, the license and a note that Pingogram is an unofficial
  Telegram client.
- Edit your profile from Settings: set a new profile photo from the photo picker (with upload progress) or remove
  it, and change your first and last name, your username and your bio. Usernames are checked as you type
  (available, taken or for sale on Fragment), Save applies only what changed, and leaving with unsaved changes
  asks first.
- Privacy and security in Settings: choose who can see your phone number, last seen and online status and
  profile photos, whose forwards of your messages link to your account, and who can call you, add you to groups
  and channels or send you voice and video messages (limiting the last needs Telegram Premium). Exceptions set
  in other apps are shown and kept when you change a choice.
- Blocked users: everyone you blocked, with a button to unblock and Undo.
- Active sessions: the devices logged in to your account. Confirm new logins, or terminate one session or all
  other sessions.
- Whether two-step verification is on, and whether a recovery email is set.

### Changed
- Settings follow Material 3 Expressive. Your account sits on a card at the top (photo,
  name, phone number, username, and a Premium label for Telegram Premium subscribers); tap it to edit your profile.
  Every settings page shows its options as connected, rounded groups whose corners round out when you press them.
- The app's font is stored uncompressed, so Android reads it straight from the app when the first text draws
  instead of unpacking all 4 MB into memory: a faster start, for about 1.7 MB more download.
- Text is set the way Android sets Google Sans Flex: Material's weights (titles were one to three
  steps heavier), without the extra letter spacing meant for Roboto, and rounded letters for emphasized text
  only. Sizes are unchanged, but text reads lighter and takes less room.
- Going back from a chat is smoother: the floating navigation bar stays ready while it is hidden instead of being
  rebuilt, and keeps its tab selected while it slides away and back. Chat list rows do less work as they appear;
  screen-reader descriptions are built only when a screen reader asks for them.
- Message bubbles follow Material 3 Expressive: round corners (one-line messages are pills), and runs of messages from
  one sender sit close together with tight corners on the sender's side, without tails. A message of one to three
  emoji shows large, without a bubble. Reactions show as round badges on the bubble's corner, up to three and then
  "+N"; tap one to add or take back yours.
- Conversations open more smoothly: no loading spinner flashes while messages come from the device.

### Fixed
- A chat with unread messages opens at the first unread message instead of the newest, also when there are many.
  Quotes and search results far back load the messages around them at once, and the position in a conversation
  survives rotation and the app being closed in the background.
- The chat list shows its "Connecting…" status once, below the title, instead of twice while the top bar collapses.
- Leaving a chat after playing a voice message or song no longer holds up the screen for a moment: the audio
  player now runs on its own thread, and frees itself there.
- "Clear cache" and "Log out" keep their card while they run, and settings page titles fit at large font sizes
  instead of being cut off.

## [0.2.0] - 2026-10-18

### Added
- Tapping a chat opens the conversation (read-only for now). The top bar shows the avatar and name with
  "online", "last seen …", who is typing, or the number of members or subscribers. Messages load as you
  scroll back, with date pills, a divider before the first unread message and a button that jumps to the
  newest. Bubbles group consecutive messages, show sender names and avatars in groups, the time, "edited",
  and sent, read, pending or failed status, forwarded-from headers, reply quotes, reactions and link
  previews. Text keeps its formatting: bold, italic, underline, strikethrough, code, quotes, spoilers (tap
  to reveal) and links. Service messages appear as pills.
- Media in conversations. Photos fill their bubble with a blurred preview while they load, albums show as
  one mosaic, and videos and GIFs show their thumbnail with the length. Stickers, animated emoji, dice and
  round video messages appear without a bubble. Voice messages show their waveform and length; documents
  show their name and size and download on tap, with progress and cancel. Music, polls with their results,
  locations and venues (which open your maps app), contacts, games and invoices have their own cards.
  Tapping a photo, video, GIF or album item opens it full screen.
- Voice messages and music play in the conversation, one at a time: the waveform fills as it plays, tapping
  it seeks, and voice messages play on to the next one. A file that isn't downloaded yet downloads first.
  Playback pauses when you leave the chat or unplug headphones.
- Messages you see in a conversation are marked as read, and the unread count follows.
- Tapping a reply quote jumps to the original message and highlights it, loading older messages if needed.
- A full-screen media viewer: swipe through all the photos and videos of a chat (GIFs among the chat's GIFs)
  with "N of total" at the top; pinch or double-tap to zoom and drag to pan; videos play with play/pause and
  a seek slider, GIFs loop silently. The sender, date and caption show over the media; tap to hide them
  along with the system bars. Swipe down or go back to close. The viewer is always dark, like a photo app.
- Photos, videos and GIFs grow out of their bubble into the media viewer and shrink back into it when you close
  it. The viewer can share what it shows with another app or save it to Pictures/Pingogram or Movies/Pingogram,
  unless the chat protects its content; on Android 8 and 9 saving first asks for storage access, with the reason.
  Tapping a downloaded document opens it in an app that can view it.
- Search, from the round button beside the navigation bar or at the top of the rail. Before you type it shows the
  people you message most and your recent searches, which you can remove one by one or clear. As you type it finds
  your chats, your contacts, public chats and channels, and messages in all your chats, with the matching words
  highlighted; more messages load as you scroll. Tapping a message opens its chat at that message.
- On tablets, foldables and other large screens, the chat list and the open conversation sit side by side;
  the open chat is highlighted in the list. Narrowing the window shows the conversation alone, and back
  returns to the list.

### Changed
- Folder tabs respond like Material 3 Expressive button groups: a pressed folder grows and nudges its
  neighbours, and the selected folder turns into a pill with a bold label. Every folder stays a tab; the row
  scrolls sideways when they do not fit. Switching folders fades the list out and the new folder's list in,
  from its top; with animations turned off, the lists swap at once.
- "Archived chats" is bold while it holds unread chats, like any unread chat.
- The chat list, the archive and conversations sit on a sheet with rounded top corners below their top bar, in the
  style of Material 3 Expressive; chats and messages scroll inside it. Selected chats turn into
  rounded pills set in from the edges, and swiping a chat reveals its action on a rounded card.

### Fixed
- A swipe on a chat runs its action once. Archiving a chat inside a folder no longer archives and unarchives
  it over and over with its row stuck halfway, archiving in All chats no longer brings the chat straight back,
  and "Undo" on "Chat archived" moves the chat back to the chat list again. A chat just marked as read or
  unread by swiping can be swiped again at once, for example to unarchive it in Archived chats.
- With Android's "Bold text" setting on, text is one step bolder instead of nearly black, and unread chat
  names still stand out from read ones.
- Switching back to a chat folder shows its list where you left it, or at its top the first time, instead of
  jumping to the chat that was first in the other folder.
- The navigation bar stays in place when you switch tabs, instead of sliding sideways and back.
- Going back from a chat, the archive or another tab with the back gesture is smoother: the screen you leave
  shrinks a little and fades away over the one you go back to, instead of shrinking far, waiting and vanishing at
  once. Opening and leaving a chat no longer redraws every screen behind it, which caused stutters.
- Switching chat folders no longer stutters: the new folder's chats appear in their places instead of sliding in
  from where the other folder had them, and the chat list does less work per chat.
- Fewer stutters when going between screens: each text style's font is prepared once, instead of again whenever
  enough other styles had been shown since.

## [0.1.2] - 2026-10-18

### Added
- The chat list. The top bar shows the connection state ("Connecting…", "Waiting for network…") while not
  connected. Your chat folders are tabs with unread counts, with "All chats" where you placed it. Each chat
  shows its avatar with an online dot, verified or scam badges, a lock for secret chats, who is typing, your
  draft or the last message with its sender, the time in your 12- or 24-hour format, read ticks, and unread,
  mention, reaction, muted and pinned markers. Saved Messages and deleted accounts get their own icons. More
  chats load as you scroll. Opening a chat comes with the conversation screen.
- Chat actions in the chat list. Swipe a chat right to mark it as read or unread, or left to archive it (with
  Undo). Long-press to select chats: a floating toolbar takes the navigation bar's place to pin, mute, mark
  as read or unread, archive or delete them all at once, and the selected avatars turn into a check. Deleting
  asks first and offers "Also delete for …" or "Delete for all members" where Telegram allows it; leaving a
  group or channel is worded as such. An "Archived chats" row at the top of All chats opens the archive, which
  works like the chat list. Screen readers get every action on each chat, so none needs a swipe.
- A floating navigation bar on phones, in the style of Material 3 Expressive: the tabs in a
  pill that floats over the content (the selected tab shows its icon and label, the others their label, or
  their icon when the labels do not fit), with a round search button beside it. Tablets keep the
  navigation rail, now with the search button at its top. Search itself is not built yet.
- Data layer for the chat list and conversations (no screens yet): chats with lists, folders, unread counts and
  mute state; users and their online status; paged chat history kept current by TDLib's updates, with at most
  three chats' messages in memory; files with download priorities; and a message model covering every content,
  formatting and service message type of the TDLib version in use. All of it starts listening before TDLib
  starts, so no update is missed.
- Groundwork for the chat list (no screen yet): typing indicators; verified, scam and fake badges for groups
  and channels; the chat actions behind swipes (pin, mute, archive, mark as read or unread, and delete or
  leave with the right steps for each kind of chat), with a clear message when the pinned-chat limit is
  reached; and avatars, which show the photo from TDLib's files through Coil 3 (which makes no network
  requests of its own) or else initials on an expressive Material shape in one of seven color pairs, with an
  online dot.

### Changed
- The Contacts placeholder no longer says that sign-in is coming.

## [0.1.1] - 2026-10-18

### Fixed
- The app could not connect to Telegram and stayed on "Connecting…": it did not request the internet
  permission.

## [0.1.0] - 2026-10-18

### Added
- Project scaffold, documentation, CI, TDLib and release workflows.
- Gradle project: version catalog, `build-logic` convention plugins, Gradle 9.8.1 wrapper and the
  `:app`, `:core:*` and `:feature:*` modules from `docs/ARCHITECTURE.md` (mostly empty for now).
  AGP 9.4.1, Kotlin 2.4.21, Compose BOM 2026.09.00; `foss`/`gms` flavors; app version and
  per-ABI version codes from `-Pversion`.
- Telegram API credentials come from the git-ignored `secrets.properties`; the build fails with a
  clear message (never echoing values) when the file or a key is missing or malformed.
- Committed debug keystore for consistent debug signatures; release signing from environment or
  `keystore.properties` (v2/v3/v4), and release packaging fails early when signing is not configured.

- Static analysis in `./gradlew check`: ktlint 1.8 (`./gradlew ktlintFormat`), detekt 1.23.8 with the
  `PingogramHardcodedToken` rule (no literal colors, text sizes, sizes, shapes or animation specs in
  `:feature:*` code), Android Lint with warnings as errors, and `./gradlew dependencyUpdates`.

- `:benchmark` module: Macrobenchmark `StartupBenchmark` and Baseline/Startup Profile generation
  (`./gradlew :app:generateBaselineProfile`); release builds ship the profile via profileinstaller.

- `PingogramTheme` on `MaterialExpressiveTheme`: six generated brand color schemes (seed `#E8457C`,
  standard/medium/high contrast), dynamic color on Android 12+, system contrast on Android 14+,
  AMOLED black, harmonized online green; the full Google Sans Flex type scale (15 styles + 15
  emphasized, per-style variable axes); the expressive shape scale with `MaterialShapes` helpers;
  spacing tokens; preview helpers; splash and window themes.
- Roborazzi screenshot tests (Robolectric, native graphics) verified by `./gradlew check`.

- Release builds produce one APK per ABI (`arm64-v8a`, `armeabi-v7a`, `x86_64`) plus a universal APK,
  with distinct version codes. Native code for other ABIs is left out, so devices that only support
  32-bit x86 cannot install the app.

- TDLib 1.8.68 for Android, built by the `Build TDLib` workflow and published as the `tdlib-a94b83d67a`
  release; the build downloads it and verifies its pinned SHA-256 (`pingogram.tdlib.aar` overrides it with
  a local AAR).
- `core:tdlib`: coroutine `TdlibClient` with typed authorization and connection state, automatic
  `SetTdlibParameters` (honest client identification), database key wrapped by the Android Keystore and
  kept out of backups; `FakeTdlibClient` and TdApi fixtures for tests.

- App shell: `MainActivity` (splash, edge-to-edge, predictive back) with type-safe navigation and an
  adaptive `NavigationSuiteScaffold` — short navigation bar on phones, navigation rail on larger
  screens — with Chats, Contacts and Settings placeholder tabs and Material Symbols Rounded icons.

- Sign-in flow (`feature:auth`): welcome, phone number with country picker and live formatting, login
  codes of every type with resend countdown, two-step verification password with recovery by email,
  registration with terms of service, QR code login, email address and email code, and an explanation when
  an account needs Telegram Premium to sign in (no purchase flow). Rate limits show a countdown and an
  offline banner appears while there is no connection; errors map to readable messages.

- The app opens on the sign-in flow when logged out and on the chats when logged in; the splash screen
  waits up to 300 ms for TDLib. Logging out (Settings → Log out, with confirmation), being logged out
  elsewhere, or a closed session returns to sign-in with nothing of the previous account left behind.

- Sign-in screens polished: real QR code for QR login (ZXing), password visibility toggle, adaptive layout
  for tablets, landscape and large fonts, shared-axis transitions and predictive back between steps,
  screen-reader friendly countdowns and banners; screenshot tests for every step in light, dark and
  dynamic color.

### Changed
- Package root and `applicationId` are `dev.kyralabs.pingogram` (debug: `dev.kyralabs.pingogram.debug`).
- `compileSdk` is 37 (needed by Compose 1.12); `targetSdk` stays 36.
- Uses the pre-release `androidx.compose.material3:material3:1.5.0-beta01` (allowed by CLAUDE.md rule 7):
  in the stable 1.4.0 the Material 3 Expressive APIs (`MotionScheme.expressive()`, `MaterialShapes`,
  the emphasized type styles, the increased shape sizes) are internal.
- Backups and device transfer are disabled for all app data.

[Unreleased]: https://github.com/kyra-labs/pingogram-android/compare/v2.5.0...HEAD
[2.5.0]: https://github.com/kyra-labs/pingogram-android/compare/v2.4.0...v2.5.0
[2.4.0]: https://github.com/kyra-labs/pingogram-android/compare/v2.3.0...v2.4.0
[2.3.0]: https://github.com/kyra-labs/pingogram-android/compare/v2.2.0...v2.3.0
[2.2.0]: https://github.com/kyra-labs/pingogram-android/compare/v2.1.0...v2.2.0
[2.1.0]: https://github.com/kyra-labs/pingogram-android/compare/v2.0.0...v2.1.0
[2.0.0]: https://github.com/kyra-labs/pingogram-android/compare/v1.1.3...v2.0.0
[1.1.3]: https://github.com/kyra-labs/pingogram-android/compare/v1.1.2...v1.1.3
[1.1.2]: https://github.com/kyra-labs/pingogram-android/compare/v1.1.1...v1.1.2
[1.1.1]: https://github.com/kyra-labs/pingogram-android/compare/v1.1.0...v1.1.1
[1.1.0]: https://github.com/kyra-labs/pingogram-android/compare/v1.0.0...v1.1.0
[1.0.0]: https://github.com/kyra-labs/pingogram-android/compare/v0.6.0...v1.0.0
[0.6.0]: https://github.com/kyra-labs/pingogram-android/compare/v0.5.0...v0.6.0
[0.5.0]: https://github.com/kyra-labs/pingogram-android/compare/v0.4.0...v0.5.0
[0.4.0]: https://github.com/kyra-labs/pingogram-android/compare/v0.3.0...v0.4.0
[0.3.0]: https://github.com/kyra-labs/pingogram-android/compare/v0.3.0-beta.3...v0.3.0
[0.3.0-beta.3]: https://github.com/kyra-labs/pingogram-android/compare/v0.3.0-beta.2...v0.3.0-beta.3
[0.3.0-beta.2]: https://github.com/kyra-labs/pingogram-android/compare/v0.3.0-beta.1...v0.3.0-beta.2
[0.3.0-beta.1]: https://github.com/kyra-labs/pingogram-android/compare/v0.2.0...v0.3.0-beta.1
[0.2.0]: https://github.com/kyra-labs/pingogram-android/compare/v0.1.2...v0.2.0
[0.1.2]: https://github.com/kyra-labs/pingogram-android/compare/v0.1.1...v0.1.2
[0.1.1]: https://github.com/kyra-labs/pingogram-android/compare/v0.1.0...v0.1.1
[0.1.0]: https://github.com/kyra-labs/pingogram-android/releases/tag/v0.1.0
