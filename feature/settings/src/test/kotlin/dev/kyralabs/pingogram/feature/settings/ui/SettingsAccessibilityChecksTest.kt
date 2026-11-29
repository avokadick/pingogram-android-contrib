package dev.kyralabs.pingogram.feature.settings.ui

import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import dev.kyralabs.pingogram.core.domain.model.AppearanceSettings
import dev.kyralabs.pingogram.core.domain.model.ChatAppearance
import dev.kyralabs.pingogram.core.domain.model.ColorSource
import dev.kyralabs.pingogram.core.domain.model.ContactSyncStatus
import dev.kyralabs.pingogram.core.domain.model.FileRef
import dev.kyralabs.pingogram.core.domain.model.PrivacyExceptionSide
import dev.kyralabs.pingogram.core.domain.model.PrivacySetting
import dev.kyralabs.pingogram.core.domain.model.StickerSetKind
import dev.kyralabs.pingogram.core.domain.model.Wallpaper
import dev.kyralabs.pingogram.core.domain.model.WallpaperImage
import dev.kyralabs.pingogram.core.domain.repository.RaiseToListenSettings
import dev.kyralabs.pingogram.core.testing.assertAccessible
import dev.kyralabs.pingogram.core.ui.theme.PingogramTheme
import dev.kyralabs.pingogram.feature.settings.ui.account.DeleteAccountScreen
import dev.kyralabs.pingogram.feature.settings.ui.account.autodelete.AutoDeleteScreen
import dev.kyralabs.pingogram.feature.settings.ui.account.email.LoginEmailScreen
import dev.kyralabs.pingogram.feature.settings.ui.account.phone.ChangePhoneNumberScreen
import dev.kyralabs.pingogram.feature.settings.ui.chatlist.SwipeActionsPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.chatlist.SwipeActionsScreen
import dev.kyralabs.pingogram.feature.settings.ui.chats.ChatsPageScreen
import dev.kyralabs.pingogram.feature.settings.ui.chats.ChatsPageUiState
import dev.kyralabs.pingogram.feature.settings.ui.focus.FocusChatPickerContent
import dev.kyralabs.pingogram.feature.settings.ui.focus.FocusEditScreen
import dev.kyralabs.pingogram.feature.settings.ui.focus.FocusPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.focus.FocusScreen
import dev.kyralabs.pingogram.feature.settings.ui.folders.ChatFolderEditScreen
import dev.kyralabs.pingogram.feature.settings.ui.folders.ChatFoldersScreen
import dev.kyralabs.pingogram.feature.settings.ui.folders.invite.FolderInviteContent
import dev.kyralabs.pingogram.feature.settings.ui.keywords.KeywordAlertsPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.keywords.KeywordAlertsScreen
import dev.kyralabs.pingogram.feature.settings.ui.keywords.KeywordFoldersContent
import dev.kyralabs.pingogram.feature.settings.ui.lockedchats.ChatUnlockScreen
import dev.kyralabs.pingogram.feature.settings.ui.lockedchats.ChatUnlockUiState
import dev.kyralabs.pingogram.feature.settings.ui.lockedchats.LockedChatsPickerContent
import dev.kyralabs.pingogram.feature.settings.ui.lockedchats.LockedChatsPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.lockedchats.LockedChatsScreen
import dev.kyralabs.pingogram.feature.settings.ui.lockedchats.LockedChatsUiState
import dev.kyralabs.pingogram.feature.settings.ui.mutedwords.MutedWordsPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.mutedwords.MutedWordsScreen
import dev.kyralabs.pingogram.feature.settings.ui.network.DataOptionsUiState
import dev.kyralabs.pingogram.feature.settings.ui.network.EditProxyScreen
import dev.kyralabs.pingogram.feature.settings.ui.network.NetworkUsageScreen
import dev.kyralabs.pingogram.feature.settings.ui.network.ProxiesScreen
import dev.kyralabs.pingogram.feature.settings.ui.network.ProxyLinkContent
import dev.kyralabs.pingogram.feature.settings.ui.notifications.ReactionNotificationsPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.notifications.ReactionNotificationsScreen
import dev.kyralabs.pingogram.feature.settings.ui.passcode.PasscodeInput
import dev.kyralabs.pingogram.feature.settings.ui.passkeys.PasskeysPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.passkeys.PasskeysScreen
import dev.kyralabs.pingogram.feature.settings.ui.personal.PersonalChannelPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.personal.PersonalChannelScreen
import dev.kyralabs.pingogram.feature.settings.ui.preview.AccountPagePreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.preview.ChangePhoneNumberPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.preview.ChatFolderEditPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.preview.ChatFoldersPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.preview.DeleteAccountPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.preview.FolderInvitePreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.preview.NetworkUsagePreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.preview.PrivacyPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.preview.ProxyPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.preview.SettingsPreviewData
import dev.kyralabs.pingogram.feature.settings.ui.preview.StickerSetSheetPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.preview.StickersPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.privacy.exceptions.PrivacyExceptionsPickerContent
import dev.kyralabs.pingogram.feature.settings.ui.privacy.exceptions.PrivacyExceptionsScreen
import dev.kyralabs.pingogram.feature.settings.ui.privacy.messages.NewChatPrivacyScreen
import dev.kyralabs.pingogram.feature.settings.ui.profilecolor.ProfileColorPreviewData
import dev.kyralabs.pingogram.feature.settings.ui.profilecolor.ProfileColorScreen
import dev.kyralabs.pingogram.feature.settings.ui.raisetolisten.RaiseToListenScreen
import dev.kyralabs.pingogram.feature.settings.ui.raisetolisten.RaiseToListenUiState
import dev.kyralabs.pingogram.feature.settings.ui.reactions.QuickReactionPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.reactions.QuickReactionScreen
import dev.kyralabs.pingogram.feature.settings.ui.shownfirst.ChatsShownFirstPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.shownfirst.ChatsShownFirstScreen
import dev.kyralabs.pingogram.feature.settings.ui.shownfirst.ShownFirstPickerContent
import dev.kyralabs.pingogram.feature.settings.ui.snippets.SnippetEditorContent
import dev.kyralabs.pingogram.feature.settings.ui.snippets.SnippetsPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.snippets.SnippetsScreen
import dev.kyralabs.pingogram.feature.settings.ui.stickers.StickerSetListScreen
import dev.kyralabs.pingogram.feature.settings.ui.stickers.StickersScreen
import dev.kyralabs.pingogram.feature.settings.ui.stickers.create.EmojiChoices
import dev.kyralabs.pingogram.feature.settings.ui.stickers.create.NewStickerSetPreviewData
import dev.kyralabs.pingogram.feature.settings.ui.stickers.create.NewStickerSetScreen
import dev.kyralabs.pingogram.feature.settings.ui.stickers.create.NewStickerSetUiState
import dev.kyralabs.pingogram.feature.settings.ui.stickers.set.StickerSetContent
import dev.kyralabs.pingogram.feature.settings.ui.transcription.TranscriptionSettingsPreviewData
import dev.kyralabs.pingogram.feature.settings.ui.transcription.TranscriptionSettingsScreen
import dev.kyralabs.pingogram.feature.settings.ui.wallpaper.SavedWallpaper
import dev.kyralabs.pingogram.feature.settings.ui.wallpaper.WallpaperPageScreen
import dev.kyralabs.pingogram.feature.settings.ui.wallpaper.WallpaperPageUiState
import dev.kyralabs.pingogram.feature.settings.ui.wallpaper.WallpaperPickerState
import dev.kyralabs.pingogram.feature.settings.ui.websites.ConnectedWebsitesPreviewStates
import dev.kyralabs.pingogram.feature.settings.ui.websites.ConnectedWebsitesScreen
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Every settings page's controls have a name and a 48 dp touch target ([assertAccessible],
 * `docs/audit/accessibility.md`), on a compact phone, where targets are tightest.
 */
@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = COMPACT)
class SettingsAccessibilityChecksTest {
    @get:Rule(order = 0)
    val activityRegistration = ComponentActivityRegistration()

    @get:Rule(order = 1)
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun settingsHome() = check { SettingsScreen(state = SettingsPreviewData.content, onEvent = {}, onOpenPage = {}) }

    @Test
    fun settingsHomeWithOtherAccounts() =
        check {
            SettingsScreen(
                state = SettingsPreviewData.withOtherAccounts.copy(canAddAccount = true),
                onEvent = {},
                onOpenPage = {},
            )
        }

    @Test
    fun settingsHomeWithValues() =
        check {
            SettingsScreen(
                state = SettingsPreviewData.withOtherAccounts.copy(canAddAccount = true),
                onEvent = {},
                onOpenPage = {},
                summaries = SettingsPreviewData.homeSummaries,
            )
        }

    @Test
    fun appearance() = check { AppearanceScreen(AppearanceUiState.Content(AppearanceSettings()), {}, {}) }

    @Test
    fun chats() = check { ChatsPageScreen(ChatsPageUiState.Content(), {}, {}) }

    @Test
    fun raiseToListenOn() =
        check { RaiseToListenScreen(RaiseToListenUiState.Content(RaiseToListenSettings(enabled = true)), {}, {}) }

    @Test
    fun raiseToListenOff() =
        check { RaiseToListenScreen(RaiseToListenUiState.Content(RaiseToListenSettings(enabled = false)), {}, {}) }

    @Test
    fun chatAppearance() =
        check {
            ChatAppearanceScreen(
                state = ChatAppearanceUiState.Content(ChatAppearance()),
                onTextScale = {},
                onBubbleCorners = {},
                onOpenWallpaper = {},
                onBack = {},
            )
        }

    @Test
    fun wallpaperPage() =
        check {
            WallpaperPageScreen(
                state =
                    WallpaperPageUiState(
                        isChat = false,
                        picker = WallpaperPickerState(forDarkTheme = true),
                        saved = SavedWallpaper(wallpaper = Wallpaper.Photo(1, WallpaperImage(FileRef(10, 0)), false)),
                    ),
                onEvent = {},
                onPickPhoto = {},
                onApply = {},
                onBack = {},
            )
        }

    @Test
    fun colorTheme() =
        check {
            ColorThemeScreen(
                ColorThemeUiState.Content(AppearanceSettings(colorSource = ColorSource.Basic)),
                {},
                {},
            )
        }

    @Test
    fun privacySecurity() =
        check {
            PrivacySecurityScreen(
                state = SettingsPreviewData.privacySecurity,
                onEvent = {},
                onOpen = {},
                onBack = {},
                cleanLinks = true,
                typingStatus = true,
            )
        }

    @Test
    fun privacySecurityFrequentContacts() =
        check {
            PrivacySecurityScreen(
                state = SettingsPreviewData.privacySecurity,
                onEvent = {},
                onOpen = {},
                onBack = {},
                contactSync = ContactSyncStatus.On(lastSyncedAt = null),
                suggestsFrequent = true,
            )
        }

    @Test
    fun privacySecurityOnScreen() =
        check {
            PrivacySecurityScreen(
                state = SettingsPreviewData.privacySecurity,
                onEvent = {},
                onOpen = {},
                onBack = {},
                phoneNumbersHidden = false,
                idsShown = true,
                directShare = true,
            )
        }

    @Test
    fun changePhoneNumber() =
        check { ChangePhoneNumberScreen(state = ChangePhoneNumberPreviewStates.number, onEvent = {}, onBack = {}) }

    @Test
    fun changePhoneNumberCode() =
        check { ChangePhoneNumberScreen(state = ChangePhoneNumberPreviewStates.code, onEvent = {}, onBack = {}) }

    @Test
    fun loginEmailAddress() =
        check { LoginEmailScreen(state = AccountPagePreviewStates.loginEmailAddress, onEvent = {}, onBack = {}) }

    @Test
    fun loginEmailCode() =
        check { LoginEmailScreen(state = AccountPagePreviewStates.loginEmailCode, onEvent = {}, onBack = {}) }

    @Test
    fun autoDelete() =
        check { AutoDeleteScreen(state = AccountPagePreviewStates.autoDelete, onEvent = {}, onBack = {}) }

    @Test
    fun newChatPrivacy() =
        check { NewChatPrivacyScreen(state = PrivacyPreviewStates.newChatsWithoutPremium, onEvent = {}, onBack = {}) }

    @Test
    fun privacyExceptions() =
        check {
            PrivacyExceptionsScreen(
                PrivacySetting.LastSeen,
                PrivacyExceptionSide.Never,
                PrivacyPreviewStates.exceptions,
                onEvent = {},
                onBack = {},
            )
        }

    @Test
    fun privacyExceptionsPicker() =
        check {
            PrivacyExceptionsPickerContent(PrivacyPreviewStates.exceptionsPicker, onEvent = {})
        }

    @Test
    fun lockedChats() =
        check {
            LockedChatsScreen(
                LockedChatsPreviewStates.content,
                onEvent = {},
                onOpenChat = {},
                onOpenPasscodeLock = {},
                onBack = {},
            )
        }

    @Test
    fun lockedChatsNoPasscode() =
        check {
            LockedChatsScreen(
                LockedChatsUiState.NoPasscode,
                onEvent = {},
                onOpenChat = {},
                onOpenPasscodeLock = {},
                onBack = {},
            )
        }

    @Test
    fun lockedChatsPicker() = check { LockedChatsPickerContent(LockedChatsPreviewStates.picker, onEvent = {}) }

    @Test
    fun chatsShownFirst() =
        check { ChatsShownFirstScreen(ChatsShownFirstPreviewStates.content, onEvent = {}, onBack = {}) }

    @Test
    fun snippets() = check { SnippetsScreen(SnippetsPreviewStates.content, onEvent = {}, onBack = {}) }

    @Test
    fun snippetEditor() = check { SnippetEditorContent(SnippetsPreviewStates.editing, onEvent = {}) }

    @Test
    fun focus() =
        check { FocusScreen(FocusPreviewStates.content, onEvent = {}, onOpenProfile = { _, _ -> }, onBack = {}) }

    @Test
    fun focusEdit() = check { FocusEditScreen(FocusPreviewStates.editing, onEvent = {}, onBack = {}) }

    @Test
    fun focusChatPicker() = check { FocusChatPickerContent(FocusPreviewStates.chatPicker, onEvent = {}) }

    @Test
    fun keywordAlerts() = check { KeywordAlertsScreen(KeywordAlertsPreviewStates.words, onEvent = {}, onBack = {}) }

    @Test
    fun keywordAlertsEmpty() =
        check { KeywordAlertsScreen(KeywordAlertsPreviewStates.empty, onEvent = {}, onBack = {}) }

    @Test
    fun mutedWords() = check { MutedWordsScreen(MutedWordsPreviewStates.words, onEvent = {}, onBack = {}) }

    @Test
    fun mutedWordsEmpty() = check { MutedWordsScreen(MutedWordsPreviewStates.empty, onEvent = {}, onBack = {}) }

    @Test
    fun keywordFolders() =
        check { KeywordFoldersContent(KeywordAlertsPreviewStates.words, persistentSetOf(1), onEvent = {}) }

    @Test
    fun chatsShownFirstPicker() = check { ShownFirstPickerContent(ChatsShownFirstPreviewStates.picker, onEvent = {}) }

    @Test
    fun chatUnlock() =
        check {
            ChatUnlockScreen(
                title = "This chat is locked",
                state = ChatUnlockUiState(biometricUnlock = true),
                input = remember { PasscodeInput() },
                onEvent = {},
                onBiometricUnlock = {},
                onCancel = {},
            )
        }

    @Test
    fun deleteAccount() =
        check { DeleteAccountScreen(state = DeleteAccountPreviewStates.withPassword, onEvent = {}, onBack = {}) }

    @Test
    fun deleteAccountConfirmation() =
        check { DeleteAccountScreen(state = DeleteAccountPreviewStates.confirming, onEvent = {}, onBack = {}) }

    @Test
    fun chatFolders() =
        check {
            ChatFoldersScreen(state = ChatFoldersPreviewStates.content, onEvent = {}, onOpenFolder = {}, onBack = {})
        }

    @Test
    fun chatFolderEdit() =
        check {
            ChatFolderEditScreen(state = ChatFolderEditPreviewStates.editing, picker = null, onEvent = {}, onBack = {})
        }

    @Test
    fun chatFolderPicker() =
        check {
            ChatFolderEditScreen(
                state = ChatFolderEditPreviewStates.editing,
                picker = ChatFolderEditPreviewStates.picker,
                onEvent = {},
                onBack = {},
            )
        }

    @Test
    fun folderInvite() =
        check { FolderInviteContent(state = FolderInvitePreviewStates.newFolder, onEvent = {}, onCancel = {}) }

    @Test
    fun folderInviteFailed() =
        check { FolderInviteContent(state = FolderInvitePreviewStates.offline, onEvent = {}, onCancel = {}) }

    @Test
    fun stickers() =
        check {
            StickersScreen(StickersPreviewStates.content, onEvent = {}, onOpenList = {}, onShare = {}, onBack = {})
        }

    @Test
    fun stickerSettings() =
        check {
            StickersScreen(StickersPreviewStates.withSettings, onEvent = {}, onOpenList = {}, onShare = {}, onBack = {})
        }

    @Test
    fun emojiSets() =
        check {
            StickersScreen(
                StickersPreviewStates.emoji,
                onEvent = {},
                onOpenList = {},
                onShare = {},
                onBack = {},
                kind = StickerSetKind.Emoji,
            )
        }

    @Test
    fun trendingStickers() =
        check {
            StickerSetListScreen(archived = false, state = StickersPreviewStates.trending, onEvent = {}, onBack = {})
        }

    @Test
    fun proxies() =
        check {
            ProxiesScreen(
                ProxyPreviewStates.proxies,
                onEvent = {},
                onAddProxy = {},
                onEditProxy = {},
                onBack = {},
            )
        }

    @Test
    fun proxiesEmpty() =
        check {
            ProxiesScreen(ProxyPreviewStates.proxiesEmpty, onEvent = {}, onAddProxy = {}, onEditProxy = {}, onBack = {})
        }

    @Test
    fun editProxy() = check { EditProxyScreen(ProxyPreviewStates.editProxy, onEvent = {}, onBack = {}) }

    @Test
    fun editProxyErrors() = check { EditProxyScreen(ProxyPreviewStates.mtprotoErrors, onEvent = {}, onBack = {}) }

    @Test
    fun networkUsage() = check { NetworkUsageScreen(NetworkUsagePreviewStates.wifi, onEvent = {}, onBack = {}) }

    @Test
    fun reactionNotifications() =
        check { ReactionNotificationsScreen(ReactionNotificationsPreviewStates.content, onEvent = {}, onBack = {}) }

    @Test
    fun quickReaction() = check { QuickReactionScreen(QuickReactionPreviewStates.content, onEvent = {}, onBack = {}) }

    @Test
    fun swipeActions() = check { SwipeActionsScreen(SwipeActionsPreviewStates.content, onEvent = {}, onBack = {}) }

    @Test
    fun connectedWebsites() =
        check { ConnectedWebsitesScreen(ConnectedWebsitesPreviewStates.content, onEvent = {}, onBack = {}) }

    @Test
    fun passkeys() =
        check {
            PasskeysScreen(
                PasskeysPreviewStates.content,
                canAdd = true,
                onEvent = {},
                onOpen = {},
                onBack = {},
            )
        }

    @Test
    fun personalChannel() =
        check { PersonalChannelScreen(PersonalChannelPreviewStates.content, onEvent = {}, onBack = {}) }

    @Test
    fun proxyLink() = check { ProxyLinkContent(ProxyPreviewStates.link, onEvent = {}, onClose = {}) }

    @Test
    fun proxyLinkConnected() = check { ProxyLinkContent(ProxyPreviewStates.linkConnected, onEvent = {}, onClose = {}) }

    @Test
    fun profileColor() = check { ProfileColorScreen(ProfileColorPreviewData.content, onEvent = {}, onBack = {}) }

    @Test
    fun newStickerSetName() = check { NewStickerSet(NewStickerSetPreviewData.name) }

    @Test
    fun newStickerSetStickers() = check { NewStickerSet(NewStickerSetPreviewData.stickers) }

    @Test
    fun newStickerSetPublished() = check { NewStickerSet(NewStickerSetPreviewData.published) }

    @Test
    fun newStickerSetEmoji() = check { EmojiChoices(index = 0, groups = NewStickerSetPreviewData.emoji, onEvent = {}) }

    @Test
    fun stickerSet() =
        check {
            StickerSetContent(StickerSetSheetPreviewStates.notAdded, onEvent = {}, onShare = {}, onClose = {})
        }

    @Test
    fun stickerSetNotFound() =
        check {
            StickerSetContent(StickerSetSheetPreviewStates.notFound, onEvent = {}, onShare = {}, onClose = {})
        }

    @Test
    fun notifications() =
        check {
            NotificationSettingsScreen(
                state = SettingsPreviewData.notifications,
                onEvent = {},
                onOpen = {},
                onBack = {},
            )
        }

    @Test
    fun notificationsWithAccounts() =
        check {
            NotificationSettingsScreen(
                state = SettingsPreviewData.notificationsWithAccounts.copy(scopes = ScopeSettingsState.Loading),
                onEvent = {},
                onOpen = {},
                onBack = {},
            )
        }

    @Test
    fun dataStorage() =
        check {
            DataStorageScreen(
                SettingsPreviewData.storage,
                onEvent = {},
                onOpenAutoDownload = {},
                onOpenProxies = {},
                onOpenNetworkUsage = {},
                onBack = {},
            )
        }

    @Test
    fun dataStorageOptions() =
        check {
            DataStorageScreen(
                SettingsPreviewData.storageChanged,
                onEvent = {},
                onOpenAutoDownload = {},
                onOpenProxies = {},
                onOpenNetworkUsage = {},
                onBack = {},
                options = DataOptionsUiState(prefersIpv6 = true),
            )
        }

    @Test
    fun autoDownload() = check { AutoDownloadScreen(SettingsPreviewData.autoDownloadWiFi, onEvent = {}, onBack = {}) }

    @Test
    fun powerSaving() = check { PowerSavingScreen(SettingsPreviewData.powerSaving, onEvent = {}, onBack = {}) }

    @Test
    fun transcription() =
        check {
            TranscriptionSettingsScreen(TranscriptionSettingsPreviewData.content, onEvent = {}, onBack = {})
        }

    @Test
    fun activeSessions() = check { ActiveSessionsScreen(SettingsPreviewData.sessions, onEvent = {}, onBack = {}) }

    @Test
    fun blockedUsers() = check { BlockedUsersScreen(SettingsPreviewData.blockedUsers, onEvent = {}, onBack = {}) }

    @Test
    fun editProfile() = check { EditProfileScreen(SettingsPreviewData.editProfile, onEvent = {}, onPickPhoto = {}) }

    @Test
    fun about() =
        check {
            AboutScreen(
                state = AboutUiState(versionName = "0.3.0"),
                onEvent = {},
                onOpenLicenses = {},
                onBack = {},
                onOpenLinkSettings = {},
            )
        }

    @Test
    fun openSourceLicenses() =
        check {
            OpenSourceLicensesScreen(
                SettingsPreviewData.openSourceLicenses,
                onEvent = {},
                onOpenLibrary = {},
                onBack = {},
            )
        }

    private fun check(content: @Composable () -> Unit) {
        composeRule.setContent { PingogramTheme(dynamicColor = false) { content() } }
        composeRule.assertAccessible()
    }
}

@Composable
private fun NewStickerSet(state: NewStickerSetUiState) {
    NewStickerSetScreen(
        state = state,
        emoji = persistentListOf(),
        onEvent = {},
        onShare = {},
        onOpenSet = {},
    )
}
