package dev.kyralabs.pingogram.core.navigation

import kotlinx.serialization.Serializable

/**
 * The graph of the signed-in app (`docs/ARCHITECTURE.md`, Navigation): the three top-level destinations
 * reached from the navigation bar or rail. [ChatsRoute] is its start destination.
 */
@Serializable
data object MainGraph

/** The chat list, `:feature:chats`. */
@Serializable
data object ChatsRoute

/** The contacts list (`REQUIREMENTS.md` FR-P1), `:feature:contacts`. */
@Serializable
data object ContactsRoute

/**
 * Adding a contact by phone number or username (`REQUIREMENTS.md` FR-P1), `:feature:contacts`, pushed above the
 * Contacts tab or the New chat screen.
 */
@Serializable
data object NewContactRoute

/**
 * Birthdays (`REQUIREMENTS.md` FR-X18), `:feature:contacts`: the contacts with a birthday these days, pushed above the
 * Contacts tab from its Birthdays row.
 */
@Serializable
data object BirthdaysRoute

/**
 * Adding Telegram user [userId] to the contacts, or editing or deleting them as one (`REQUIREMENTS.md` FR-P1),
 * `:feature:contacts`, pushed above the screen it is opened from: the contacts list, or the user's profile.
 */
@Serializable
data class EditContactRoute(
    val userId: Long,
)

/** Settings, `:feature:settings`. */
@Serializable
data object SettingsRoute

/**
 * Editing the user's own profile (`REQUIREMENTS.md` FR-S1, Account): photo, name, username and bio,
 * `:feature:settings`, pushed above the Settings tab.
 */
@Serializable
data object EditProfileRoute

/**
 * Changing the account's phone number (`REQUIREMENTS.md` FR-S1): what it does, the new number, the code Telegram sends
 * to it, pushed above [EditProfileRoute].
 */
@Serializable
data object ChangePhoneNumberRoute

/** The user's chat folders (`REQUIREMENTS.md` FR-L3), their order and the folders Telegram suggests. */
@Serializable
data object ChatFoldersRoute

/** Editing chat folder [folderId], or a new folder with null, pushed above [ChatFoldersRoute]. */
@Serializable
data class ChatFolderEditRoute(
    val folderId: Int? = null,
)

/**
 * The user's sticker sets (`REQUIREMENTS.md` FR-C5), or their custom emoji sets ([emoji]): their order, archiving and
 * removing them.
 */
@Serializable
data class StickersRoute(
    val emoji: Boolean = false,
)

/** Making a sticker set of the user's own (the owner's boards 21a–c), pushed above Settings → Stickers. */
@Serializable
data object NewStickerSetRoute

/**
 * The archived sticker sets ([archived]) or the trending ones, of custom emoji where [emoji], pushed above
 * [StickersRoute].
 */
@Serializable
data class StickerSetListRoute(
    val archived: Boolean,
    val emoji: Boolean = false,
)

/**
 * The sheet of sticker set [setId], or of the set named [name] (`t.me/addstickers/<name>`) when the id is 0,
 * `:feature:settings`: a dialog destination above the screen it was opened from.
 */
@Serializable
data class StickerSetRoute(
    val setId: Long = 0,
    val name: String? = null,
)

/**
 * The sheet of a shared chat folder's link [inviteLink] (`t.me/addlist/…`), `:feature:settings`: a dialog destination
 * above the screen the link was opened from.
 */
@Serializable
data class ChatFolderInviteRoute(
    val inviteLink: String,
)

/**
 * Appearance settings (`REQUIREMENTS.md` FR-S2): light or dark, AMOLED black, the color theme and contrast,
 * `:feature:settings`, pushed above the Settings tab.
 */
@Serializable
data object AppearanceRoute

/**
 * How chats behave (`REQUIREMENTS.md` FR-S2): sending, voice messages and the chat list's gestures and order,
 * `:feature:settings`, pushed above the Settings tab.
 */
@Serializable
data object SettingsChatsRoute

/**
 * The color theme (`REQUIREMENTS.md` FR-S2, `docs/adr/0016-color-themes.md`): the wallpaper's colors or one of the
 * generated themes, `:feature:settings`, pushed above Appearance.
 */
@Serializable
data object ColorThemeRoute

/**
 * How conversations look (`REQUIREMENTS.md` FR-S1, Chat settings): message text size, bubble corners and wallpaper,
 * `:feature:settings`, pushed above Appearance.
 */
@Serializable
data object ChatAppearanceRoute

/**
 * The account's wallpaper page (ADR 0041): its wallpaper for light and dark theme, previewed and then applied,
 * `:feature:settings`, pushed above Chat appearance. A chat's own opens the same page ([ChatWallpaperRoute]).
 */
@Serializable
data object WallpaperRoute

/**
 * The app's language (`REQUIREMENTS.md` FR-S1, §6.4): the system's or one of the languages Pingogram ships,
 * `:feature:settings`, pushed above the Settings tab.
 */
@Serializable
data object LanguageRoute

/**
 * Data and storage settings (`REQUIREMENTS.md` FR-S1): automatic download, how much space Pingogram takes and clearing
 * its cache, `:feature:settings`, pushed above the Settings tab.
 */
@Serializable
data object DataStorageRoute

/**
 * Power saving (Settings → Power saving): when it is on, following Battery Saver or always, and what it turns off,
 * `:feature:settings`, pushed above the Settings tab.
 */
@Serializable
data object PowerSavingRoute

/**
 * What downloads by itself on one kind of network, pushed above [DataStorageRoute]. [network] is the name of an
 * `AutoDownloadNetwork` of `:core:domain`, which this module does not depend on.
 */
@Serializable
data class AutoDownloadRoute(
    val network: String,
)

/** How much data Pingogram sent and received on each network, pushed above [DataStorageRoute]. */
@Serializable
data object NetworkUsageRoute

/** The proxies Pingogram connects through (`docs/adr/0027-proxies.md`), pushed above [DataStorageRoute]. */
@Serializable
data object ProxiesRoute

/** Adding a proxy, or editing proxy [proxyId] (TDLib's id), pushed above [ProxiesRoute]. */
@Serializable
data class EditProxyRoute(
    val proxyId: Int? = null,
)

/**
 * The sheet a proxy link (`tg://proxy`, `t.me/socks`) opens, which asks before connecting through the proxy: a dialog
 * destination of the settings pages. [kind] is the name of a `ProxyKind` of `:core:domain`; the fields another kind
 * does not use are empty. `toString()` leaves out the address and the credentials.
 */
@Serializable
data class ProxyLinkRoute(
    val server: String,
    val port: Int,
    val kind: String,
    val username: String = "",
    val password: String = "",
    val secret: String = "",
    val httpOnly: Boolean = false,
) {
    override fun toString() = "ProxyLinkRoute(kind=$kind, …)"
}

/**
 * About Pingogram (`REQUIREMENTS.md` FR-S1): version, source code, license and the open-source licenses,
 * `:feature:settings`, pushed above the Settings tab.
 */
@Serializable
data object AboutRoute

/**
 * The open-source licenses (`REQUIREMENTS.md` FR-S1, About): the libraries, fonts and icons Pingogram is built from,
 * `:feature:settings`, pushed above [AboutRoute].
 */
@Serializable
data object OpenSourceLicensesRoute

/**
 * One library of [OpenSourceLicensesRoute] with the full texts of its licenses, pushed above it. [libraryId] is the
 * id of an `OpenSourceLibrary` of `:core:domain`, which this module does not depend on.
 */
@Serializable
data class OpenSourceLibraryRoute(
    val libraryId: String,
)

/**
 * Privacy and security (`REQUIREMENTS.md` FR-S1): the privacy settings, blocked users, active sessions and 2-step
 * verification, `:feature:settings`, pushed above the Settings tab.
 */
@Serializable
data object PrivacySecurityRoute

/**
 * One privacy setting, who can see or do something, pushed above [PrivacySecurityRoute]. [setting] is the name of a
 * `PrivacySetting` of `:core:domain`, which this module does not depend on.
 */
@Serializable
data class PrivacySettingRoute(
    val setting: String,
)

/** The users and chats the user blocked, pushed above [PrivacySecurityRoute]. */
@Serializable
data object BlockedUsersRoute

/** The sessions of the account (devices logged in to it), pushed above [PrivacySecurityRoute]. */
@Serializable
data object ActiveSessionsRoute

/** The websites logged in with the account, pushed above [PrivacySecurityRoute]. */
@Serializable
data object ConnectedWebsitesRoute

/** The account's passkeys (`docs/adr/0037-passkeys.md`), pushed above [PrivacySecurityRoute]. */
@Serializable
data object PasskeysRoute

/**
 * The chats kept behind the passcode (`docs/adr/0029-locked-chats.md`), pushed above [PrivacySecurityRoute], above the
 * chat list from its "Locked chats" row, or from a locked chat's notification.
 */
@Serializable
data object LockedChatsRoute

/** The message reminders kept on this phone (the owner's board 29), from Settings home's "On this phone" group. */
@Serializable
data object RemindersRoute

/**
 * Backup & restore (`docs/adr/0039-local-backup-and-restore.md`), from Settings home's "On this phone" group, or from
 * the chat list's restore card, which names the backup to [restore] (its document URI).
 */
@Serializable
data class BackupRoute(
    val restore: String? = null,
)

/** Which channel the user's profile shows, pushed above [EditProfileRoute]. */
@Serializable
data object PersonalChannelRoute

/** The passcode lock's settings (`REQUIREMENTS.md` FR-S1), pushed above [PrivacySecurityRoute]. */
@Serializable
data object PasscodeLockRoute

/** Setting a new passcode, entered twice, pushed above [PasscodeLockRoute]. */
@Serializable
data object SetPasscodeRoute

/**
 * Deleting the account (Google Play's account deletion policy, `docs/PLAY_STORE.md`) and how long it may stay unused
 * before Telegram deletes it, pushed above [PrivacySecurityRoute].
 */
@Serializable
data object DeleteAccountRoute

/**
 * The login email (`REQUIREMENTS.md` FR-S1): Telegram's pattern of it and changing it with a code sent to the new
 * address, pushed above [PrivacySecurityRoute].
 */
@Serializable
data object LoginEmailRoute

/**
 * The self-destruct timer of the chats the user starts (`REQUIREMENTS.md` FR-S1), pushed above [PrivacySecurityRoute].
 */
@Serializable
data object AutoDeleteRoute

/** Who may start a chat with the user (`REQUIREMENTS.md` FR-S1), pushed above [PrivacySecurityRoute]. */
@Serializable
data object NewChatPrivacyRoute

/**
 * The users and groups a privacy [setting] (its `PrivacySetting` name) always allows ([always]) or never allows,
 * pushed above its [PrivacySettingRoute].
 */
@Serializable
data class PrivacyExceptionsRoute(
    val setting: String,
    val always: Boolean,
)

/** 2-step verification (`REQUIREMENTS.md` FR-S1): its state and its changes, pushed above [PrivacySecurityRoute]. */
@Serializable
data object TwoStepVerificationRoute

/**
 * One of 2-step verification's flows (setting, changing or removing the password, the recovery email, a forgotten
 * password), pushed above [TwoStepVerificationRoute]; [flow] is the flow's name.
 */
@Serializable
data class TwoStepVerificationFlowRoute(
    val flow: String,
)

/**
 * Notifications (`REQUIREMENTS.md` FR-S1): the defaults of private chats, groups and channels, "Keep connected" and
 * resetting them, `:feature:settings`, pushed above the Settings tab.
 */
@Serializable
data object NotificationSettingsRoute

/**
 * The chats of one kind with notification settings of their own, pushed above [NotificationSettingsRoute]. [scope] is
 * the name of a `NotificationScope` of `:core:domain`, which this module does not depend on.
 */
@Serializable
data class NotificationExceptionsRoute(
    val scope: String,
)

/** Whom the account hears of reactions and poll votes from, pushed above [NotificationSettingsRoute]. */
@Serializable
data object ReactionNotificationsRoute

/**
 * Raise to listen and "Pause when lowered" (owner decision 2026-11-19), its master switch at the top, pushed above
 * [SettingsChatsRoute].
 */
@Serializable
data object RaiseToListenRoute

/** The quick reaction and where a double tap adds it, pushed above [SettingsChatsRoute]. */
@Serializable
data object QuickReactionRoute

/** Voice message transcription on the device: its switch and languages, pushed above [SettingsChatsRoute]. */
@Serializable
data object TranscriptionSettingsRoute

/** The chats the forward and share sheets show first, pushed above [SettingsChatsRoute]. */
@Serializable
data object ChatsShownFirstRoute

/** Muted words (`REQUIREMENTS.md` FR-X21), kept on this phone only, pushed above [SettingsChatsRoute]. */
@Serializable
data object MutedWordsRoute

/** Cleanup suggestions (`REQUIREMENTS.md` FR-X24), one chat at a time, pushed above [SettingsChatsRoute]. */
@Serializable
data object CleanupRoute

/**
 * The texts the composer inserts by "/" and their name (`REQUIREMENTS.md` FR-X2), pushed above
 * [SettingsChatsRoute].
 */
@Serializable
data object SnippetsRoute

/** What swiping a chat row does toward each side, pushed above [SettingsChatsRoute]. */
@Serializable
data object SwipeActionsRoute

/**
 * Global search of chats, contacts and messages (`REQUIREMENTS.md` FR-L6), `:feature:chats`, opened from the search
 * button of the navigation bar or rail.
 */
@Serializable
data object SearchRoute

/** The archived chats (`REQUIREMENTS.md` FR-L9), `:feature:chats`, pushed above the Chats tab from its archive row. */
@Serializable
data object ArchiveRoute

/**
 * Mentions & replies (`REQUIREMENTS.md` FR-X1), `:feature:chats`: the messages that mention the user or reply to them,
 * pushed above the Chats tab from its header.
 */
@Serializable
data object MentionsRoute

/**
 * Drafts (`REQUIREMENTS.md` FR-X16), `:feature:chats`: the chats with a message the user started and has not sent,
 * pushed above the Chats tab from its header.
 */
@Serializable
data object DraftsRoute

/**
 * Unanswered (`REQUIREMENTS.md` FR-X22), `:feature:chats`: the private chats waiting for the user's answer, pushed
 * above the Chats tab from its header.
 */
@Serializable
data object UnansweredRoute

/**
 * The Channel feed (`REQUIREMENTS.md` FR-X5), `:feature:chats`: the newest posts of the channels the user follows as
 * one list, pushed above the Chats tab from the Feed tab that starts its folder row.
 */
@Serializable
data object FeedRoute

/**
 * The archive's settings (`REQUIREMENTS.md` FR-L9): which chats Telegram archives and keeps archived, and how the
 * "Archived chats" row shows in the chat list, `:feature:chats`, pushed above the archive from its top bar, and
 * reachable from any screen that navigates to it (e.g. a settings page).
 */
@Serializable
data object ArchiveSettingsRoute

/**
 * Catch-up (`docs/DESIGN_SYSTEM.md` §6 "Catch-up", the owner's board 32): the unread chats one card at a time,
 * `:feature:chats`, pushed above the Chats tab from the Catch-up chip of its header.
 */
@Serializable
data object CatchUpRoute

/**
 * Starting a chat (`REQUIREMENTS.md` FR-L7): new group, new channel and new contact, then the contacts,
 * `:feature:chats`, pushed above the Chats tab from its "New chat" button or its empty state.
 */
@Serializable
data object NewChatRoute

/**
 * Creating a group (`REQUIREMENTS.md` FR-P4), `:feature:chats`: a nested graph pushed above the New chat screen, whose
 * steps share one view model, [NewGroupMembersRoute] first, then [NewGroupDetailsRoute]. The new group's conversation
 * takes the place of the New chat screen and the flow.
 */
@Serializable
data object NewGroupRoute

/** The first step of [NewGroupRoute]: picking the people to add from the contacts. */
@Serializable
data object NewGroupMembersRoute

/** The last step of [NewGroupRoute]: the group's name, photo and auto-delete time, and creating it. */
@Serializable
data object NewGroupDetailsRoute

/**
 * Creating a channel (`REQUIREMENTS.md` FR-P4), `:feature:chats`: a nested graph pushed above the New chat screen,
 * whose steps share one view model: [NewChannelDetailsRoute], which creates the channel, then [NewChannelTypeRoute] and
 * [NewChannelMembersRoute] in its place. The new channel's conversation takes the place of the New chat screen and the
 * flow.
 */
@Serializable
data object NewChannelRoute

/** The first step of [NewChannelRoute]: the channel's name, description and photo, and creating it. */
@Serializable
data object NewChannelDetailsRoute

/** The second step of [NewChannelRoute]: public with a username, or private with an invite link. */
@Serializable
data object NewChannelTypeRoute

/** The last step of [NewChannelRoute]: adding subscribers from the contacts, which may be skipped. */
@Serializable
data object NewChannelMembersRoute

/**
 * The conversation of chat [chatId] (`REQUIREMENTS.md` FR-C1–C8), `:feature:chat`, pushed above the Chats tab from a
 * row of the chat list, the archive or search. With [messageId] (a message found by search) it opens at that message,
 * highlighted; without, at the newest messages or the first unread one. A forum without [topicId] shows its topics;
 * with it, the conversation of that topic (FR-C9). With [threadId], the thread of replies to that message of the chat
 * (a channel post's comments, in its discussion group). With [focusComposer] (Unanswered's Reply, FR-X22) its message
 * box is focused as it opens.
 */
@Serializable
data class ChatRoute(
    val chatId: Long,
    val messageId: Long? = null,
    val topicId: Int? = null,
    val threadId: Long? = null,
    val directMessagesTopicId: Long? = null,
    val focusComposer: Boolean = false,
)

/**
 * The full-screen media viewer (`REQUIREMENTS.md` FR-C10), `:feature:media`, opened on the photo, video or GIF
 * [messageId] of chat [chatId] from the conversation, and paging through the chat's media of that kind. It is pushed
 * above everything: no navigation bar or rail, and full screen on top of the list-detail layout of the Chats tab.
 * [startSeconds], from a message link's `?t=` (td_api.tl `messageLinkInfo.media_timestamp`), starts the video
 * [messageId] there, in place of the time its sender marked.
 */
@Serializable
data class MediaViewerRoute(
    val chatId: Long,
    val messageId: Long,
    val startSeconds: Int? = null,
)

/**
 * The full-screen stories viewer, read only (`docs/ROADMAP.md` M6), `:feature:media`, opened on the active stories of
 * chat [chatId] from the rings above the chat list: at story [storyId], or without one at the first the user has not
 * seen. Swiping sideways moves to the other chats of the stories list. With [albumId] (board 11b), it plays that
 * story album of the chat instead, alone, from story [storyId]; with [fromProfile], the stories the chat keeps on its
 * profile, alone, from story [storyId]. Like the media viewer, it is pushed above everything, without the navigation
 * bar or rail.
 */
@Serializable
data class StoryViewerRoute(
    val chatId: Long,
    val storyId: Int? = null,
    val albumId: Int? = null,
    val fromProfile: Boolean = false,
)

/**
 * Story album [albumId] of chat [chatId] opened (board 11b), `:feature:media`: its stories in a grid, a tap playing
 * them in the stories viewer ([StoryViewerRoute] with the album). Pushed above the profile it opens from.
 */
@Serializable
data class StoryAlbumRoute(
    val chatId: Long,
    val albumId: Int,
)

/**
 * Picking stories for one of the user's own story albums (owner decision 2026-11-20), `:feature:media`, pushed above
 * the profile or the album it is opened from: without [albumId], the stories of a new album named [name], from those
 * on chat [chatId]'s profile; with it, stories to add to that album (those not in it yet), or with [removing] to take
 * out of it.
 */
@Serializable
data class StoryAlbumPickerRoute(
    val chatId: Long,
    val albumId: Int? = null,
    val name: String = "",
    val removing: Boolean = false,
)

/**
 * Posting a story (`docs/adr/0036-posting-stories.md`), `:feature:media`: the photos and videos picked with Android's
 * photo picker or taken with the camera app, reordered and sent on to the composer. Full screen, like the stories
 * viewer, without the navigation bar or rail.
 */
@Serializable
data object NewStoryRoute

/**
 * Making a sticker from the photo of file [fileId] (boards 14a, 14b), `:feature:media`: the photo cropped to a square
 * with text, emoji and an outline, then added to one of the user's sticker sets or a new one. Full screen, like the
 * stories viewer, without the navigation bar or rail; the media viewer's "Make a sticker" opens it in its place.
 */
@Serializable
data class MakeStickerRoute(
    val fileId: Int,
)

/**
 * The forward sheet (`REQUIREMENTS.md` FR-C6) for messages [messageIds] of chat [fromChatId], `:feature:chat`: a
 * dialog destination above the screen it is opened from, which stays visible below the sheet. The media viewer opens
 * it for its current item; the conversation shows the same sheet in place, for its own messages.
 */
@Serializable
data class ForwardRoute(
    val fromChatId: Long,
    val messageIds: List<Long>,
)

/**
 * A shared style of Telegram's AI editor by its [name] (`docs/DESIGN_SYSTEM.md` §6 "AI text editor"),
 * `:feature:chat`: a dialog destination above the screen it is opened from, whose sheet adds the style only on a tap.
 */
@Serializable
data class TextStyleRoute(
    val name: String,
)

/**
 * The share sheet (`REQUIREMENTS.md` FR-N2, direct share) for what another app shared, or a `t.me/share` link, kept in
 * memory under [shareId] (`ShareInbox` of `:feature:chat`): a dialog destination above the screen it is opened from,
 * which picks the chat or chats it goes to. After process death the share is gone and the sheet closes at once.
 */
@Serializable
data class ShareRoute(
    val shareId: Long,
)

/**
 * The chat picker of a Mini App's inline query switch (`docs/adr/0044-mini-apps.md` point 6), `:feature:chat`: a
 * dialog destination above whatever shows, of the chats where the user can write, of the kinds [users], [bots],
 * [groups] and [channels] allow. The chat picked opens with [text] ("@bot query") in its composer, nothing sent.
 */
@Serializable
data class SwitchInlineRoute(
    val text: String,
    val users: Boolean = true,
    val bots: Boolean = true,
    val groups: Boolean = true,
    val channels: Boolean = true,
) {
    // The query is the page's.
    override fun toString() = "SwitchInlineRoute(users=$users, bots=$bots, groups=$groups, channels=$channels)"
}

/**
 * The sheet of the message bot [botUserId] prepared as [preparedMessageId] for its Mini App to share
 * (`web_app_send_prepared_message`, `docs/adr/0044-mini-apps.md` point 6), `:feature:chat`: a dialog destination above
 * the Mini App, previewing the message and listing the chats it may go to, of which the user picks one and sends it.
 */
@Serializable
data class PreparedMessageRoute(
    val botUserId: Long,
    val preparedMessageId: String,
)

/**
 * How a [PreparedMessageRoute] sheet ended, which the app hands to the Mini App beneath it for its answer to the page:
 * in that destination's saved state under [KEY], as [toSaved] writes it and [fromSaved] reads it.
 */
sealed interface PreparedMessageResult {
    /** The message went to the chat the user picked. */
    data object Sent : PreparedMessageResult

    /** The user dismissed the sheet: nothing was sent. */
    data object Cancelled : PreparedMessageResult

    /** The message is of a kind Pingogram cannot show yet, so the sheet did not offer it: nothing was sent. */
    data object Unsupported : PreparedMessageResult

    /**
     * Reading or sending the message failed: nothing was sent. [notice] says why, for a snackbar; [telegramError] is
     * Telegram's own error text, where it gave one.
     */
    data class Failed(
        val notice: String,
        val telegramError: String?,
    ) : PreparedMessageResult

    /** This result as saved state: its kind, then a failure's notice and Telegram's text. */
    fun toSaved(): Array<String> =
        when (this) {
            Sent -> arrayOf(SENT)
            Cancelled -> arrayOf(CANCELLED)
            Unsupported -> arrayOf(UNSUPPORTED)
            is Failed -> listOfNotNull(FAILED, notice, telegramError).toTypedArray()
        }

    companion object {
        /** The key of the result in the Mini App destination's saved state. */
        const val KEY = "prepared_message_result"

        private const val SENT = "sent"
        private const val CANCELLED = "cancelled"
        private const val UNSUPPORTED = "unsupported"
        private const val FAILED = "failed"

        /** The result [saved] by [toSaved]; null for none, or for anything else. */
        fun fromSaved(saved: Array<String>?): PreparedMessageResult? =
            when (saved?.firstOrNull()) {
                SENT -> Sent
                CANCELLED -> Cancelled
                UNSUPPORTED -> Unsupported
                FAILED -> saved.getOrNull(1)?.let { Failed(it, saved.getOrNull(2)) }
                else -> null
            }
    }
}

/**
 * The chat picker of the Conversation widget [appWidgetId] (board 33), which the widget's "Choose a chat" opens: a
 * dialog destination of `:app` above whatever shows.
 */
@Serializable
data class WidgetChatPickerRoute(
    val appWidgetId: Int,
)

/**
 * The small reply sheet of chat [chatId] (board 33, owner decision 2026-11-15), which a Conversation widget's Reply
 * opens: a dialog destination of `:app` above whatever shows, in the chat's account.
 */
@Serializable
data class WidgetReplyRoute(
    val chatId: Long,
)

/**
 * Exporting the history of chat [chatId] (`REQUIREMENTS.md` §5.9, `docs/adr/0021-chat-export.md`), `:feature:chat`: a
 * settings-style page pushed above the profile or the info page it is opened from, with the shared axis on X, where the
 * user picks the format, the media, the dates and the folder, then follows the export running in the background.
 */
@Serializable
data class ChatExportRoute(
    val chatId: Long,
)

/**
 * A chat's own wallpaper (owner decision 2026-11-20, `feature:settings`): a settings-style page pushed above the
 * profile it is opened from, with the shared axis on X, where the user picks, previews, sets or resets the wallpaper
 * of chat [chatId].
 */
@Serializable
data class ChatWallpaperRoute(
    val chatId: Long,
)

/**
 * The scheduled messages of chat [chatId] (`REQUIREMENTS.md` FR-C5), `:feature:chat`: pushed above the conversation
 * whose "3 scheduled messages" bar opens it, with the shared axis on X, as bubbles under their send days, each to send
 * now, reschedule, edit, copy or delete.
 */
@Serializable
data class ScheduledMessagesRoute(
    val chatId: Long,
)

/**
 * Every pinned message of chat [chatId] (of its forum topic [topicId], message thread [threadId], Saved Messages topic
 * [savedTopicId] or direct messages topic [directTopicId], if one is given),
 * `:feature:chat`: pushed above the conversation whose pinned bar's "All pinned messages" opens it, with the shared
 * axis
 * on X, newest first under their months, filtered and searched on the device, each to jump to, copy or unpin
 * (`docs/DESIGN_SYSTEM.md` §6 "Pinned messages bar").
 */
@Serializable
data class PinnedMessagesRoute(
    val chatId: Long,
    val topicId: Int? = null,
    val threadId: Long? = null,
    val savedTopicId: Long? = null,
    val directTopicId: Long? = null,
)

/**
 * The profile of user [userId] (`REQUIREMENTS.md` FR-P2), `:feature:profile`: photos, bio, usernames, phone number and
 * birthday, sending a message, a secret chat, notifications, blocking and reporting, and the media shared in the
 * private chat. Pushed above the screen it is opened from (the conversation's title, a sender's avatar or name, a
 * mention), with the shared axis on X.
 */
@Serializable
data class ProfileRoute(
    val userId: Long,
)

/**
 * The info page of group or channel [chatId] (`REQUIREMENTS.md` FR-P3, FR-P4), `:feature:profile`: photo, title,
 * description and link, mute, the members, the shared media, administration for those whose rights allow it, and
 * leaving, deleting or clearing the history. Pushed above the conversation from its title, with the shared axis on X.
 */
@Serializable
data class ChatInfoRoute(
    val chatId: Long,
)

/**
 * The members of group or channel [chatId], pushed above its info page: [filter] is the name of a `MemberFilter` of
 * `:core:domain` (every member, administrators, restricted or removed users), which this module does not depend on.
 */
@Serializable
data class ChatMembersRoute(
    val chatId: Long,
    val filter: String,
)

/**
 * What member [userId] of group or channel [chatId] may do, pushed above the members: their administrator rights, or
 * their restrictions ([restrict]).
 */
@Serializable
data class MemberRightsRoute(
    val chatId: Long,
    val userId: Long,
    val restrict: Boolean,
)

/** Editing the title and description of group or channel [chatId], pushed above its info page. */
@Serializable
data class EditChatInfoRoute(
    val chatId: Long,
)

/** What members of group [chatId] may do by default, and its slow mode, pushed above its info page. */
@Serializable
data class ChatPermissionsRoute(
    val chatId: Long,
)

/**
 * The settings of group or channel [chatId] (reactions, saving content, signatures, topics, the discussion group,
 * upgrading), pushed above its info page.
 */
@Serializable
data class ChatSettingsRoute(
    val chatId: Long,
)

/** The requests to join group or channel [chatId], pushed above its info page. */
@Serializable
data class JoinRequestsRoute(
    val chatId: Long,
)

/** The recent actions of supergroup or channel [chatId], for its administrators, pushed above its info page. */
@Serializable
data class RecentActionsRoute(
    val chatId: Long,
)

/** The statistics of supergroup or channel [chatId], for its administrators, pushed above its info page. */
@Serializable
data class ChatStatisticsRoute(
    val chatId: Long,
)

/**
 * The statistics of the poll of message [messageId] in chat [chatId]: its votes over time and its totals, which
 * Telegram gives the chat's administrators (`MessageProperties.canGetPollVoteStatistics`).
 */
@Serializable
data class PollStatisticsRoute(
    val chatId: Long,
    val messageId: Long,
)

/** The invite links of group or channel [chatId], pushed above its info page. */
@Serializable
data class InviteLinksRoute(
    val chatId: Long,
)

/** Creating an invite link of group or channel [chatId], or editing [link], pushed above its invite links. */
@Serializable
data class EditInviteLinkRoute(
    val chatId: Long,
    val link: String? = null,
)

/**
 * The join sheet of invite link [inviteLink] (`REQUIREMENTS.md` FR-P5), `:feature:profile`: a dialog destination above
 * the screen the link was opened from, as the forward sheet is. It shows the chat and joins only on "Join".
 */
@Serializable
data class ChatInviteRoute(
    val inviteLink: String,
) {
    override fun toString() = "ChatInviteRoute(…)"
}

/** The page of community [communityId] (the owner's board 19a), pushed above the info page of one of its chats. */
@Serializable
data class CommunityRoute(
    val communityId: Long,
)

/** The boosts of channel or supergroup [chatId], read only (`REQUIREMENTS.md` FR-P5), pushed above its info page. */
@Serializable
data class ChatBoostRoute(
    val chatId: Long,
)

/**
 * The QR code scanner (`REQUIREMENTS.md` FR-P5, `docs/adr/0012-camerax-and-zxing-qr-scanner.md`), `:feature:scanner`,
 * full screen above the screen it is opened from: the Contacts tab, the user's own QR code, or Active sessions'
 * "Link desktop device", whose [purpose] is the name of a `ScanPurpose` (a login code only), which this module does
 * not depend on.
 */
@Serializable
data class QrScannerRoute(
    val purpose: String,
)

/**
 * Logging in another device with QR code login link [link] (`tg://login?token=…`), `:feature:settings`: a settings page
 * that asks before confirming it, then shows the new session.
 */
@Serializable
data class QrLoginRoute(
    val link: String,
) {
    override fun toString() = "QrLoginRoute(…)"
}

/**
 * A request to log in to a website or an app with the Telegram account ("Log in with Telegram", `:feature:settings`):
 * a dialog destination whose sheet asks before anything is shared. `toString()` leaves out the request's link.
 */
@Serializable
data class OauthLoginRoute(
    val url: String,
) {
    override fun toString() = "OauthLoginRoute(…)"
}

/** The user's own QR code, to share their profile, `:feature:settings`: pushed above the screen it is opened from. */
@Serializable
data object MyQrCodeRoute

/**
 * "Send feedback" (`docs/TESTING_GUIDE.md`), `:feature:feedback`: the report of the build, the device, the last crash
 * and TDLib's errors, which the user shares themselves; pushed above Settings → About.
 */
@Serializable
data object FeedbackRoute

/**
 * Recent calls (`docs/ARCHITECTURE.md`, Calls), `:feature:calls`: the user's one-to-one calls, newest first, to call
 * back; pushed above the screen it is opened from (Settings home, the Contacts tab).
 */
@Serializable
data object RecentCallsRoute

/** The welcome messages of group [chatId] (the owner's board 20), pushed above its info page. */
@Serializable
data class WelcomeMessagesRoute(
    val chatId: Long,
)

/** The user's name color (the owner's board 22b), pushed above Edit profile. */
@Serializable
data object ProfileColorRoute

/** Focus profiles (board 31), kept on this phone only: `:feature:settings`, pushed above the Settings tab. */
@Serializable
data object FocusRoute

/**
 * A Focus profile's editor, pushed above [FocusRoute]: profile [profileId], or a new one (0) started from [template]
 * (one of `FocusTemplate`'s names in `:feature:settings`; none: from scratch).
 */
@Serializable
data class FocusProfileRoute(
    val profileId: Long = 0,
    val template: String? = null,
)

/** Keyword alerts (board 30), kept on this phone only: `:feature:settings`, pushed above Settings. */
@Serializable
data object KeywordAlertsRoute

/**
 * The messages bookmarked on this phone (the owner's board 34), `:feature:chat`: pushed above Settings › On this phone
 * or Saved Messages, with the shared axis on X, the newest first, filtered by tag.
 */
@Serializable
data object BookmarksRoute

/** The bookmarks' tag editor (the owner's board 34c), pushed above the Bookmarks page. */
@Serializable
data object BookmarkTagsRoute

/**
 * Bot [botUserId]'s Mini App opened in chat [chatId] (`docs/adr/0044-mini-apps.md`), `:feature:miniapp`: full window
 * above the screen it is opened from, titled with the bot's name ([botName]). [source] names a `MiniAppSource` (which
 * this module does not depend on): a button's [url], a reply keyboard button's text ([buttonText], which its Mini App's
 * data answers), or a link's [shortName], [startParameter] and whether its bot asks to send the user messages
 * ([requestsWriteAccess]), which the user is asked first, and whether opening it adds the bot to the account's
 * attachment menu ([addsToAttachmentMenu]), only once the user agreed.
 */
@Serializable
data class MiniAppRoute(
    val botUserId: Long,
    val chatId: Long,
    val source: String,
    val url: String = "",
    val buttonText: String = "",
    val shortName: String = "",
    val startParameter: String = "",
    val requestsWriteAccess: Boolean = false,
    val botName: String = "",
    val addsToAttachmentMenu: Boolean = false,
) {
    // A start parameter may carry what the link's author put there.
    override fun toString() = "MiniAppRoute(botUserId=$botUserId, chatId=$chatId, source=$source)"

    companion object {
        /** An inline keyboard button or the bot's menu button: `MiniAppSource.Button`. */
        const val SOURCE_BUTTON = "Button"

        /** A reply keyboard button or an inline results' button: `MiniAppSource.Keyboard`. */
        const val SOURCE_KEYBOARD = "Keyboard"

        /** The bot's main Mini App: `MiniAppSource.Main`. */
        const val SOURCE_MAIN = "Main"

        /** A `t.me/bot/app` link: `MiniAppSource.Link`. */
        const val SOURCE_LINK = "Link"
    }
}
