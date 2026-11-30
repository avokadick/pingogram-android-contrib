package dev.kyralabs.pingogram.core.data.di

import dagger.Binds
import dagger.Module
import dagger.hilt.migration.DisableInstallInCheck
import dev.kyralabs.pingogram.core.data.emoji.AndroidEmojiCatalogRepository
import dev.kyralabs.pingogram.core.data.export.DocumentChatExporter
import dev.kyralabs.pingogram.core.data.repository.AndroidBatterySaverRepository
import dev.kyralabs.pingogram.core.data.repository.AndroidDeviceContactsRepository
import dev.kyralabs.pingogram.core.data.repository.AndroidDeviceLanguageDetector
import dev.kyralabs.pingogram.core.data.repository.AndroidDeviceLocationRepository
import dev.kyralabs.pingogram.core.data.repository.AndroidNetworkRepository
import dev.kyralabs.pingogram.core.data.repository.AndroidPickedPhotoRepository
import dev.kyralabs.pingogram.core.data.repository.AndroidSharedStorageRepository
import dev.kyralabs.pingogram.core.data.repository.DefaultAppLockRepository
import dev.kyralabs.pingogram.core.data.repository.DefaultAutoDownloadPolicy
import dev.kyralabs.pingogram.core.data.repository.DefaultChatLockRepository
import dev.kyralabs.pingogram.core.data.repository.DefaultPowerSavingPolicy
import dev.kyralabs.pingogram.core.data.repository.FileBirthdayReminderRepository
import dev.kyralabs.pingogram.core.data.repository.FileBookmarkRepository
import dev.kyralabs.pingogram.core.data.repository.FileChatNoteRepository
import dev.kyralabs.pingogram.core.data.repository.FileChatOpeningsRepository
import dev.kyralabs.pingogram.core.data.repository.FileReminderRepository
import dev.kyralabs.pingogram.core.data.repository.FileSnippetRepository
import dev.kyralabs.pingogram.core.data.repository.FileTranscriptRepository
import dev.kyralabs.pingogram.core.data.repository.FileMiniAppConsentRepository
import dev.kyralabs.pingogram.core.data.repository.FileUnansweredDismissalRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibAccentColorRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibAccountFreezeRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibAccountRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibAiTextRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibArchiveSettingsRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibAttachmentRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibAuthRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibBirthdayRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibBlockListRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibBotButtonRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibBotInfoRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibCallHistoryRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibCallRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibChannelFeedRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibChatActionBarRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibChatActionRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibChatBoostRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibChatCreationRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibChatEventLogRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibChatExportRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibChatFolderRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibChatJoinRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibChatMediaRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibChatRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibChatSearchRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibChatSettingsRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibChatStatisticsRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibChecklistRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibCommunityRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibConferenceCallRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibConnectedWebsiteRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibConnectionRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibContactJoinedRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibContactRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibContactSyncRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibCountryRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibCustomEmojiRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibDataOptionsRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibDirectMessagesTopicRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibFileRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibFileStreamRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibForumTopicRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibFrequentContactsRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibGiveawayRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibGroupAdministrationRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibGroupCallRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibGroupInfoRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibGroupRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibInlineBotRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibInviteLinkRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibJoinRequestRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibKeywordHitRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibLinkRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibLoginEmailRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibMentionRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibMessageActionRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibMessageInteractionRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibMessageRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibMessageThreadRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibMiniAppRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibNetworkUsageRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibNotificationRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibNotificationSettingsRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibOauthLoginRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibPasskeyRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibPersonalChannelRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibPhoneNumberChangeRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibPinnedMessageRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibPollRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibPrivacyRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibProfileMusicRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibProfileRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibProxyRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibPushRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibQuickReactionRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibReactionNotificationRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibSavedGifRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibSavedMessagesTagRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibSavedMessagesTopicRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibScheduledMessageRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibSearchRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibSecretChatRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibSendAsRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibSessionRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibShareRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibSharedMediaRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibSponsoredMessageRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibStickerMakerRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibStickerRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibStickerSetCreationRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibStickerSetRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibStorageRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibStoryAlbumRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibStoryPostRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibStoryRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibSuggestedPostRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibTransferRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibTranslationRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibTwoStepVerificationRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibUnreadPostsRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibUserProfileRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibUserRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibVideoNoteRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibVoiceNoteRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibWallpaperRepository
import dev.kyralabs.pingogram.core.data.repository.TdlibWelcomeMessageRepository
import dev.kyralabs.pingogram.core.domain.repository.AccentColorRepository
import dev.kyralabs.pingogram.core.domain.repository.AccountFreezeRepository
import dev.kyralabs.pingogram.core.domain.repository.AccountRepository
import dev.kyralabs.pingogram.core.domain.repository.AiTextRepository
import dev.kyralabs.pingogram.core.domain.repository.AppLockRepository
import dev.kyralabs.pingogram.core.domain.repository.ArchiveSettingsRepository
import dev.kyralabs.pingogram.core.domain.repository.AttachmentRepository
import dev.kyralabs.pingogram.core.domain.repository.AuthRepository
import dev.kyralabs.pingogram.core.domain.repository.AutoDownloadPolicy
import dev.kyralabs.pingogram.core.domain.repository.BatterySaverRepository
import dev.kyralabs.pingogram.core.domain.repository.BirthdayReminderRepository
import dev.kyralabs.pingogram.core.domain.repository.BirthdayRepository
import dev.kyralabs.pingogram.core.domain.repository.BlockListRepository
import dev.kyralabs.pingogram.core.domain.repository.BookmarkRepository
import dev.kyralabs.pingogram.core.domain.repository.BotButtonRepository
import dev.kyralabs.pingogram.core.domain.repository.BotInfoRepository
import dev.kyralabs.pingogram.core.domain.repository.CallHistoryRepository
import dev.kyralabs.pingogram.core.domain.repository.CallRepository
import dev.kyralabs.pingogram.core.domain.repository.ChannelFeedRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatActionBarRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatActionRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatBoostRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatCreationRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatEventLogRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatExportRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatExporter
import dev.kyralabs.pingogram.core.domain.repository.ChatFolderRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatJoinRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatLockRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatMediaRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatNoteRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatOpeningsRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatSearchRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatSettingsRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatStatisticsRepository
import dev.kyralabs.pingogram.core.domain.repository.ChecklistRepository
import dev.kyralabs.pingogram.core.domain.repository.CommunityRepository
import dev.kyralabs.pingogram.core.domain.repository.ConferenceCallRepository
import dev.kyralabs.pingogram.core.domain.repository.ConnectedWebsiteRepository
import dev.kyralabs.pingogram.core.domain.repository.ConnectionRepository
import dev.kyralabs.pingogram.core.domain.repository.ContactJoinedRepository
import dev.kyralabs.pingogram.core.domain.repository.ContactRepository
import dev.kyralabs.pingogram.core.domain.repository.ContactSyncRepository
import dev.kyralabs.pingogram.core.domain.repository.CountryRepository
import dev.kyralabs.pingogram.core.domain.repository.CustomEmojiRepository
import dev.kyralabs.pingogram.core.domain.repository.DataOptionsRepository
import dev.kyralabs.pingogram.core.domain.repository.DeviceContactsRepository
import dev.kyralabs.pingogram.core.domain.repository.DeviceLanguageDetector
import dev.kyralabs.pingogram.core.domain.repository.DeviceLocationRepository
import dev.kyralabs.pingogram.core.domain.repository.DirectMessagesTopicRepository
import dev.kyralabs.pingogram.core.domain.repository.EmojiCatalogRepository
import dev.kyralabs.pingogram.core.domain.repository.FileRepository
import dev.kyralabs.pingogram.core.domain.repository.FileStreamRepository
import dev.kyralabs.pingogram.core.domain.repository.ForumTopicRepository
import dev.kyralabs.pingogram.core.domain.repository.FrequentContactsRepository
import dev.kyralabs.pingogram.core.domain.repository.GiveawayRepository
import dev.kyralabs.pingogram.core.domain.repository.GroupAdministrationRepository
import dev.kyralabs.pingogram.core.domain.repository.GroupCallRepository
import dev.kyralabs.pingogram.core.domain.repository.GroupInfoRepository
import dev.kyralabs.pingogram.core.domain.repository.GroupRepository
import dev.kyralabs.pingogram.core.domain.repository.InlineBotRepository
import dev.kyralabs.pingogram.core.domain.repository.InviteLinkRepository
import dev.kyralabs.pingogram.core.domain.repository.JoinRequestRepository
import dev.kyralabs.pingogram.core.domain.repository.KeywordHitRepository
import dev.kyralabs.pingogram.core.domain.repository.LinkRepository
import dev.kyralabs.pingogram.core.domain.repository.LoginEmailRepository
import dev.kyralabs.pingogram.core.domain.repository.MentionRepository
import dev.kyralabs.pingogram.core.domain.repository.MessageActionRepository
import dev.kyralabs.pingogram.core.domain.repository.MessageInteractionRepository
import dev.kyralabs.pingogram.core.domain.repository.MessageRepository
import dev.kyralabs.pingogram.core.domain.repository.MessageThreadRepository
import dev.kyralabs.pingogram.core.domain.repository.MiniAppConsentRepository
import dev.kyralabs.pingogram.core.domain.repository.MiniAppRepository
import dev.kyralabs.pingogram.core.domain.repository.NetworkRepository
import dev.kyralabs.pingogram.core.domain.repository.NetworkUsageRepository
import dev.kyralabs.pingogram.core.domain.repository.NotificationRepository
import dev.kyralabs.pingogram.core.domain.repository.NotificationSettingsRepository
import dev.kyralabs.pingogram.core.domain.repository.OauthLoginRepository
import dev.kyralabs.pingogram.core.domain.repository.PasskeyRepository
import dev.kyralabs.pingogram.core.domain.repository.PersonalChannelRepository
import dev.kyralabs.pingogram.core.domain.repository.PhoneNumberChangeRepository
import dev.kyralabs.pingogram.core.domain.repository.PickedPhotoRepository
import dev.kyralabs.pingogram.core.domain.repository.PinnedMessageRepository
import dev.kyralabs.pingogram.core.domain.repository.PollRepository
import dev.kyralabs.pingogram.core.domain.repository.PowerSavingPolicy
import dev.kyralabs.pingogram.core.domain.repository.PrivacyRepository
import dev.kyralabs.pingogram.core.domain.repository.ProfileMusicRepository
import dev.kyralabs.pingogram.core.domain.repository.ProfileRepository
import dev.kyralabs.pingogram.core.domain.repository.ProxyRepository
import dev.kyralabs.pingogram.core.domain.repository.PushRepository
import dev.kyralabs.pingogram.core.domain.repository.QuickReactionRepository
import dev.kyralabs.pingogram.core.domain.repository.ReactionNotificationRepository
import dev.kyralabs.pingogram.core.domain.repository.ReminderRepository
import dev.kyralabs.pingogram.core.domain.repository.SavedGifRepository
import dev.kyralabs.pingogram.core.domain.repository.SavedMessagesTagRepository
import dev.kyralabs.pingogram.core.domain.repository.SavedMessagesTopicRepository
import dev.kyralabs.pingogram.core.domain.repository.ScheduledMessageRepository
import dev.kyralabs.pingogram.core.domain.repository.SearchRepository
import dev.kyralabs.pingogram.core.domain.repository.SecretChatRepository
import dev.kyralabs.pingogram.core.domain.repository.SendAsRepository
import dev.kyralabs.pingogram.core.domain.repository.SessionRepository
import dev.kyralabs.pingogram.core.domain.repository.ShareRepository
import dev.kyralabs.pingogram.core.domain.repository.SharedMediaRepository
import dev.kyralabs.pingogram.core.domain.repository.SharedStorageRepository
import dev.kyralabs.pingogram.core.domain.repository.SnippetRepository
import dev.kyralabs.pingogram.core.domain.repository.SponsoredMessageRepository
import dev.kyralabs.pingogram.core.domain.repository.StickerMakerRepository
import dev.kyralabs.pingogram.core.domain.repository.StickerRepository
import dev.kyralabs.pingogram.core.domain.repository.StickerSetCreationRepository
import dev.kyralabs.pingogram.core.domain.repository.StickerSetRepository
import dev.kyralabs.pingogram.core.domain.repository.StorageRepository
import dev.kyralabs.pingogram.core.domain.repository.StoryAlbumRepository
import dev.kyralabs.pingogram.core.domain.repository.StoryPostRepository
import dev.kyralabs.pingogram.core.domain.repository.StoryRepository
import dev.kyralabs.pingogram.core.domain.repository.SuggestedPostRepository
import dev.kyralabs.pingogram.core.domain.repository.TranscriptRepository
import dev.kyralabs.pingogram.core.domain.repository.TransferRepository
import dev.kyralabs.pingogram.core.domain.repository.TranslationRepository
import dev.kyralabs.pingogram.core.domain.repository.TwoStepVerificationRepository
import dev.kyralabs.pingogram.core.domain.repository.UnansweredDismissalRepository
import dev.kyralabs.pingogram.core.domain.repository.UnreadPostsRepository
import dev.kyralabs.pingogram.core.domain.repository.UserProfileRepository
import dev.kyralabs.pingogram.core.domain.repository.UserRepository
import dev.kyralabs.pingogram.core.domain.repository.VideoNoteRepository
import dev.kyralabs.pingogram.core.domain.repository.VoiceNoteRepository
import dev.kyralabs.pingogram.core.domain.repository.WallpaperRepository
import dev.kyralabs.pingogram.core.domain.repository.WelcomeMessageRepository

/**
 * Binds each account's repositories to their interfaces, in [AccountComponent] (`docs/adr/0031-multiple-accounts.md`).
 * Caching ones also join the set in [UpdateCacheModule]; [ActiveAccountModule] hands the active account's to the rest
 * of the app; what belongs to the device is bound in [DeviceModule]. One binding per repository, hence
 * `TooManyFunctions` is suppressed.
 */
@Suppress("TooManyFunctions")
@Module
@DisableInstallInCheck
interface RepositoryModule {
    @Binds
    fun authRepository(repository: TdlibAuthRepository): AuthRepository

    @Binds
    fun chatLockRepository(repository: DefaultChatLockRepository): ChatLockRepository

    @Binds
    fun connectionRepository(repository: TdlibConnectionRepository): ConnectionRepository

    @Binds
    fun countryRepository(repository: TdlibCountryRepository): CountryRepository

    @Binds
    fun userRepository(repository: TdlibUserRepository): UserRepository

    @Binds
    fun fileRepository(repository: TdlibFileRepository): FileRepository

    @Binds
    fun fileStreamRepository(repository: TdlibFileStreamRepository): FileStreamRepository

    @Binds
    fun transferRepository(repository: TdlibTransferRepository): TransferRepository

    @Binds
    fun chatRepository(repository: TdlibChatRepository): ChatRepository

    @Binds
    fun messageRepository(repository: TdlibMessageRepository): MessageRepository

    @Binds
    fun messageActionRepository(repository: TdlibMessageActionRepository): MessageActionRepository

    @Binds
    fun sponsoredMessageRepository(repository: TdlibSponsoredMessageRepository): SponsoredMessageRepository

    @Binds
    fun pinnedMessageRepository(repository: TdlibPinnedMessageRepository): PinnedMessageRepository

    @Binds
    fun scheduledMessageRepository(repository: TdlibScheduledMessageRepository): ScheduledMessageRepository

    @Binds
    fun forumTopicRepository(repository: TdlibForumTopicRepository): ForumTopicRepository

    @Binds
    fun savedMessagesTopicRepository(repository: TdlibSavedMessagesTopicRepository): SavedMessagesTopicRepository

    @Binds
    fun directMessagesTopicRepository(repository: TdlibDirectMessagesTopicRepository): DirectMessagesTopicRepository

    @Binds
    fun messageThreadRepository(repository: TdlibMessageThreadRepository): MessageThreadRepository

    @Binds
    fun messageInteractionRepository(repository: TdlibMessageInteractionRepository): MessageInteractionRepository

    @Binds
    fun attachmentRepository(repository: TdlibAttachmentRepository): AttachmentRepository

    @Binds
    fun voiceNoteRepository(repository: TdlibVoiceNoteRepository): VoiceNoteRepository

    @Binds
    fun videoNoteRepository(repository: TdlibVideoNoteRepository): VideoNoteRepository

    @Binds
    fun chatActionRepository(repository: TdlibChatActionRepository): ChatActionRepository

    @Binds
    fun chatMediaRepository(repository: TdlibChatMediaRepository): ChatMediaRepository

    @Binds
    fun groupRepository(repository: TdlibGroupRepository): GroupRepository

    @Binds
    fun searchRepository(repository: TdlibSearchRepository): SearchRepository

    @Binds
    fun mentionRepository(repository: TdlibMentionRepository): MentionRepository

    @Binds
    fun channelFeedRepository(repository: TdlibChannelFeedRepository): ChannelFeedRepository

    @Binds
    fun unreadPostsRepository(repository: TdlibUnreadPostsRepository): UnreadPostsRepository

    @Binds
    fun contactRepository(repository: TdlibContactRepository): ContactRepository

    @Binds
    fun contactSyncRepository(repository: TdlibContactSyncRepository): ContactSyncRepository

    @Binds
    fun chatCreationRepository(repository: TdlibChatCreationRepository): ChatCreationRepository

    @Binds
    fun storageRepository(repository: TdlibStorageRepository): StorageRepository

    @Binds
    fun privacyRepository(repository: TdlibPrivacyRepository): PrivacyRepository

    @Binds
    fun archiveSettingsRepository(repository: TdlibArchiveSettingsRepository): ArchiveSettingsRepository

    @Binds
    fun blockListRepository(repository: TdlibBlockListRepository): BlockListRepository

    @Binds
    fun userProfileRepository(repository: TdlibUserProfileRepository): UserProfileRepository

    @Binds
    fun groupInfoRepository(repository: TdlibGroupInfoRepository): GroupInfoRepository

    @Binds
    fun groupAdministrationRepository(repository: TdlibGroupAdministrationRepository): GroupAdministrationRepository

    @Binds
    fun inviteLinkRepository(repository: TdlibInviteLinkRepository): InviteLinkRepository

    @Binds
    fun chatJoinRepository(repository: TdlibChatJoinRepository): ChatJoinRepository

    @Binds
    fun chatBoostRepository(repository: TdlibChatBoostRepository): ChatBoostRepository

    @Binds
    fun storyPostRepository(repository: TdlibStoryPostRepository): StoryPostRepository

    @Binds
    fun storyAlbumRepository(repository: TdlibStoryAlbumRepository): StoryAlbumRepository

    @Binds
    fun profileMusicRepository(repository: TdlibProfileMusicRepository): ProfileMusicRepository

    @Binds
    fun sharedMediaRepository(repository: TdlibSharedMediaRepository): SharedMediaRepository

    @Binds
    fun sessionRepository(repository: TdlibSessionRepository): SessionRepository

    @Binds
    fun chatFolderRepository(repository: TdlibChatFolderRepository): ChatFolderRepository

    @Binds
    fun accountRepository(repository: TdlibAccountRepository): AccountRepository

    @Binds
    fun phoneNumberChangeRepository(repository: TdlibPhoneNumberChangeRepository): PhoneNumberChangeRepository

    @Binds
    fun loginEmailRepository(repository: TdlibLoginEmailRepository): LoginEmailRepository

    @Binds
    fun joinRequestRepository(repository: TdlibJoinRequestRepository): JoinRequestRepository

    @Binds
    fun chatEventLogRepository(repository: TdlibChatEventLogRepository): ChatEventLogRepository

    @Binds
    fun chatStatisticsRepository(repository: TdlibChatStatisticsRepository): ChatStatisticsRepository

    @Binds
    fun chatSettingsRepository(repository: TdlibChatSettingsRepository): ChatSettingsRepository

    @Binds
    fun reactionNotificationRepository(repository: TdlibReactionNotificationRepository): ReactionNotificationRepository

    @Binds
    fun accountFreezeRepository(repository: TdlibAccountFreezeRepository): AccountFreezeRepository

    @Binds
    fun oauthLoginRepository(repository: TdlibOauthLoginRepository): OauthLoginRepository

    @Binds
    fun quickReactionRepository(repository: TdlibQuickReactionRepository): QuickReactionRepository

    @Binds
    fun birthdayRepository(repository: TdlibBirthdayRepository): BirthdayRepository

    @Binds
    fun connectedWebsiteRepository(repository: TdlibConnectedWebsiteRepository): ConnectedWebsiteRepository

    @Binds
    fun passkeyRepository(repository: TdlibPasskeyRepository): PasskeyRepository

    @Binds
    fun contactJoinedRepository(repository: TdlibContactJoinedRepository): ContactJoinedRepository

    @Binds
    fun dataOptionsRepository(repository: TdlibDataOptionsRepository): DataOptionsRepository

    @Binds
    fun frequentContactsRepository(repository: TdlibFrequentContactsRepository): FrequentContactsRepository

    @Binds
    fun personalChannelRepository(repository: TdlibPersonalChannelRepository): PersonalChannelRepository

    @Binds
    fun proxyRepository(repository: TdlibProxyRepository): ProxyRepository

    @Binds
    fun networkUsageRepository(repository: TdlibNetworkUsageRepository): NetworkUsageRepository

    @Binds
    fun twoStepVerificationRepository(repository: TdlibTwoStepVerificationRepository): TwoStepVerificationRepository

    @Binds
    fun sendAsRepository(repository: TdlibSendAsRepository): SendAsRepository

    @Binds
    fun chatSearchRepository(repository: TdlibChatSearchRepository): ChatSearchRepository

    @Binds
    fun botButtonRepository(repository: TdlibBotButtonRepository): BotButtonRepository

    @Binds
    fun pollRepository(repository: TdlibPollRepository): PollRepository

    @Binds
    fun checklistRepository(repository: TdlibChecklistRepository): ChecklistRepository

    @Binds
    fun chatActionBarRepository(repository: TdlibChatActionBarRepository): ChatActionBarRepository

    @Binds
    fun suggestedPostRepository(repository: TdlibSuggestedPostRepository): SuggestedPostRepository

    @Binds
    fun giveawayRepository(repository: TdlibGiveawayRepository): GiveawayRepository

    @Binds
    fun botInfoRepository(repository: TdlibBotInfoRepository): BotInfoRepository

    @Binds
    fun inlineBotRepository(repository: TdlibInlineBotRepository): InlineBotRepository

    @Binds
    fun miniAppRepository(repository: TdlibMiniAppRepository): MiniAppRepository

    @Binds
    fun miniAppConsentRepository(repository: FileMiniAppConsentRepository): MiniAppConsentRepository

    @Binds
    fun secretChatRepository(repository: TdlibSecretChatRepository): SecretChatRepository

    @Binds
    fun communityRepository(repository: TdlibCommunityRepository): CommunityRepository

    @Binds
    fun accentColorRepository(repository: TdlibAccentColorRepository): AccentColorRepository

    @Binds
    fun wallpaperRepository(repository: TdlibWallpaperRepository): WallpaperRepository

    @Binds
    fun aiTextRepository(repository: TdlibAiTextRepository): AiTextRepository

    @Binds
    fun stickerSetCreationRepository(repository: TdlibStickerSetCreationRepository): StickerSetCreationRepository

    @Binds
    fun stickerMakerRepository(repository: TdlibStickerMakerRepository): StickerMakerRepository

    @Binds
    fun welcomeMessageRepository(repository: TdlibWelcomeMessageRepository): WelcomeMessageRepository

    @Binds
    fun storyRepository(repository: TdlibStoryRepository): StoryRepository

    @Binds
    fun callRepository(repository: TdlibCallRepository): CallRepository

    @Binds
    fun callHistoryRepository(repository: TdlibCallHistoryRepository): CallHistoryRepository

    @Binds
    fun groupCallRepository(repository: TdlibGroupCallRepository): GroupCallRepository

    @Binds
    fun conferenceCallRepository(repository: TdlibConferenceCallRepository): ConferenceCallRepository

    @Binds
    fun profileRepository(repository: TdlibProfileRepository): ProfileRepository

    @Binds
    fun notificationRepository(repository: TdlibNotificationRepository): NotificationRepository

    @Binds
    fun notificationSettingsRepository(repository: TdlibNotificationSettingsRepository): NotificationSettingsRepository

    @Binds
    fun stickerRepository(repository: TdlibStickerRepository): StickerRepository

    @Binds
    fun savedGifRepository(repository: TdlibSavedGifRepository): SavedGifRepository

    @Binds
    fun savedMessagesTagRepository(repository: TdlibSavedMessagesTagRepository): SavedMessagesTagRepository

    @Binds
    fun stickerSetRepository(repository: TdlibStickerSetRepository): StickerSetRepository

    @Binds
    fun linkRepository(repository: TdlibLinkRepository): LinkRepository

    @Binds
    fun shareRepository(repository: TdlibShareRepository): ShareRepository

    @Binds
    fun translationRepository(repository: TdlibTranslationRepository): TranslationRepository

    @Binds
    fun transcriptRepository(repository: FileTranscriptRepository): TranscriptRepository

    @Binds
    fun reminderRepository(repository: FileReminderRepository): ReminderRepository

    @Binds
    fun birthdayReminderRepository(repository: FileBirthdayReminderRepository): BirthdayReminderRepository

    @Binds
    fun chatNoteRepository(repository: FileChatNoteRepository): ChatNoteRepository

    @Binds
    fun unansweredDismissalRepository(repository: FileUnansweredDismissalRepository): UnansweredDismissalRepository

    @Binds
    fun chatOpeningsRepository(repository: FileChatOpeningsRepository): ChatOpeningsRepository

    @Binds
    fun bookmarkRepository(repository: FileBookmarkRepository): BookmarkRepository

    @Binds
    fun snippetRepository(repository: FileSnippetRepository): SnippetRepository

    @Binds
    fun keywordHitRepository(repository: TdlibKeywordHitRepository): KeywordHitRepository

    @Binds
    fun customEmojiRepository(repository: TdlibCustomEmojiRepository): CustomEmojiRepository

    @Binds
    fun chatExportRepository(repository: TdlibChatExportRepository): ChatExportRepository

    @Binds
    fun chatExporter(exporter: DocumentChatExporter): ChatExporter

    @Binds
    fun pushRepository(repository: TdlibPushRepository): PushRepository
}
