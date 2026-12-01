package dev.kyralabs.pingogram.feature.profile.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.kyralabs.pingogram.core.common.Dispatcher
import dev.kyralabs.pingogram.core.common.PingogramDispatchers.Default
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.common.time.WallClock
import dev.kyralabs.pingogram.core.domain.model.Birthdate
import dev.kyralabs.pingogram.core.domain.model.Chat
import dev.kyralabs.pingogram.core.domain.model.ChatActionBar
import dev.kyralabs.pingogram.core.domain.model.FormattedText
import dev.kyralabs.pingogram.core.domain.model.MessageSender
import dev.kyralabs.pingogram.core.domain.model.SharedMediaKind
import dev.kyralabs.pingogram.core.domain.model.User
import dev.kyralabs.pingogram.core.domain.model.UserFullInfo
import dev.kyralabs.pingogram.core.domain.model.UserType
import dev.kyralabs.pingogram.core.domain.model.UsernameOwner
import dev.kyralabs.pingogram.core.domain.model.isOnlineAt
import dev.kyralabs.pingogram.core.domain.repository.BlockListRepository
import dev.kyralabs.pingogram.core.domain.repository.ChatRepository
import dev.kyralabs.pingogram.core.domain.repository.IdVisibilityRepository
import dev.kyralabs.pingogram.core.domain.repository.MessageActionRepository
import dev.kyralabs.pingogram.core.domain.repository.MiniAppSettingsRepository
import dev.kyralabs.pingogram.core.domain.repository.SearchRepository
import dev.kyralabs.pingogram.core.domain.repository.SecretChatRepository
import dev.kyralabs.pingogram.core.domain.repository.SharedMediaRepository
import dev.kyralabs.pingogram.core.domain.repository.UserProfileRepository
import dev.kyralabs.pingogram.core.domain.repository.UserRepository
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.core.navigation.ProfileRoute
import dev.kyralabs.pingogram.core.ui.text.MentionTarget
import dev.kyralabs.pingogram.core.ui.text.UiText
import dev.kyralabs.pingogram.core.ui.text.fullName
import dev.kyralabs.pingogram.core.ui.text.isDeleted
import dev.kyralabs.pingogram.core.ui.time.TimePatterns
import dev.kyralabs.pingogram.core.ui.time.UserStatusFormatter
import dev.kyralabs.pingogram.feature.profile.R
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import javax.inject.Inject
import dev.kyralabs.pingogram.core.ui.R as UiR

/**
 * The profile of user [userId] (`REQUIREMENTS.md` FR-P2) as [uiState], its shared media as [media] and its report
 * sheet as [reportSheet]. Events come in through [onEvent] and [onMediaEvent].
 *
 * - **The user** comes from [UserRepository.user], or [UserRepository.getUser] while TDLib has not announced them:
 *   [ProfileUiState.Error] for a user TDLib does not know, with a retry. Their full info (bio, birthday, block state,
 *   a bot's description) follows [UserProfileRepository.fullInfo]; while it is unknown, or if it fails, the rows it
 *   fills are left out, and a flood wait or a network failure is a snackbar.
 * - **Header**: the name ("Deleted Account" for a deleted one), the status as the conversation says it
 *   ([UserStatusFormatter], on the minute of [WallClock.minutes]), "bot" for bots, and the badges.
 * - **The private chat** is made on the device once the user is known ([ChatRepository.privateChat], as the official
 *   apps do when a profile opens): it is what "Message" opens, what the mute toggle and reporting act on, and where
 *   the shared media are searched ([ProfileSharedMedia]).
 * - **Actions**: "Message" opens the chat (Saved Messages on one's own profile); a secret chat starts after a
 *   confirmation ([SecretChatRepository.createSecretChat]) and opens; the mute toggle mutes the chat forever or
 *   unmutes it ([ChatRepository.setMuted]); blocking (after a confirmation) and unblocking go through
 *   [BlockListRepository], shown at once and kept until the full info says the same; reporting is [ProfileReporting].
 *   Each is one request per tap of the user's; a failure is a snackbar and leaves the state as it was.
 * - **Photos**: the user's profile photos a page at a time ([UserProfileRepository.profilePhotos]), the next one when
 *   the carousel reaches the last.
 * - **Birthday suggestions**: a contact without a birthday gets an offer to suggest one
 *   ([UserProfileRepository.suggestBirthdate]), one request per pick, a snackbar once Telegram sent it.
 * - **The note** the current user keeps about a contact shows last in the information rows; its dialog is
 *   [ProfileNote] ([noteEditor]), restored after process death once the contact is known.
 * - **Copying and sharing** usernames and the phone number, and dialing it, go out as effects; a mention tapped in the
 *   bio opens the profile it names, or the group or channel of an `@username` ([SearchRepository.publicChat]).
 * - **Starting**: the view model is created in the frame that first composes the profile; what it starts runs once
 *   that frame is done (dispatched), so the frame does not wait for it.
 *
 * It takes one repository per kind of data the profile shows or changes, plus the clock, time patterns, dispatcher
 * and language that tests replace, hence `LongParameterList` is suppressed. The shared media tab shown is kept in the
 * [SavedStateHandle].
 */
@Suppress("LongParameterList", "TooManyFunctions") // Its repositories and fakes; a function per action of the profile.
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProfileViewModel internal constructor(
    private val userId: Long,
    private val savedStateHandle: SavedStateHandle,
    private val userRepository: UserRepository,
    private val profileRepository: UserProfileRepository,
    private val secretChatRepository: SecretChatRepository,
    private val chatRepository: ChatRepository,
    private val blockListRepository: BlockListRepository,
    messageActionRepository: MessageActionRepository,
    sharedMediaRepository: SharedMediaRepository,
    private val searchRepository: SearchRepository,
    private val idVisibility: IdVisibilityRepository,
    private val miniAppSettings: MiniAppSettingsRepository,
    private val clock: WallClock,
    private val timePatterns: TimePatterns,
    dispatcher: CoroutineDispatcher,
    private val locale: () -> Locale,
) : ViewModel() {
    @Inject
    constructor(
        savedStateHandle: SavedStateHandle,
        userRepository: UserRepository,
        profileRepository: UserProfileRepository,
        secretChatRepository: SecretChatRepository,
        chatRepository: ChatRepository,
        blockListRepository: BlockListRepository,
        messageActionRepository: MessageActionRepository,
        sharedMediaRepository: SharedMediaRepository,
        searchRepository: SearchRepository,
        idVisibility: IdVisibilityRepository,
        miniAppSettings: MiniAppSettingsRepository,
        clock: WallClock,
        timePatterns: TimePatterns,
        @Dispatcher(Default) dispatcher: CoroutineDispatcher,
    ) : this(
        savedStateHandle.toRoute<ProfileRoute>().userId,
        savedStateHandle,
        userRepository,
        profileRepository,
        secretChatRepository,
        chatRepository,
        blockListRepository,
        messageActionRepository,
        sharedMediaRepository,
        searchRepository,
        idVisibility,
        miniAppSettings,
        clock,
        timePatterns,
        dispatcher,
        Locale::getDefault,
    )

    private val effectChannel = Channel<ProfileEffect>(Channel.BUFFERED)

    /** One-off effects for the screen: opening a chat, snackbars, copying, sharing and dialing. */
    val effects: Flow<ProfileEffect> = effectChannel.receiveAsFlow()

    /** Each retry of finding the user starts it again. */
    private val attempts = MutableStateFlow(0)

    /** Set once the view model's work starts, after the first frame. */
    private val started = MutableStateFlow(false)

    private val chatId = MutableStateFlow<Long?>(null)
    private val overlay = MutableStateFlow(Overlay())
    private val photos = MutableStateFlow(PhotosLoad())

    private var statusFormatter: UserStatusFormatter? = null
    private var mediaMapper: SharedMediaMapper? = null

    private val reporting = ProfileReporting(messageActionRepository, viewModelScope) { effectChannel.trySend(it) }

    /** The comment of the report sheet, while it asks for one. */
    val reportComment get() = reporting.comment

    /** The open report sheet; null while none is. */
    val reportSheet: StateFlow<ProfileReportSheet?> = reporting.sheet

    private val note = ProfileNote(profileRepository, userId, savedStateHandle, viewModelScope)

    /** The open note dialog; null while none is. */
    val noteEditor: StateFlow<ProfileNoteEditor?> = note.editor

    private val sharedMedia =
        ProfileSharedMedia(
            repository = sharedMediaRepository,
            scope = viewModelScope,
            initial =
                savedStateHandle
                    .get<String>(
                        KEY_MEDIA_TAB,
                    )?.let(::mediaKindOf) ?: SharedMediaKind.PhotosAndVideos,
            onSelected = { savedStateHandle[KEY_MEDIA_TAB] = it.name },
            mapItems = { kind, messages -> mediaMapper().items(kind, messages) },
        )

    /** The profile's shared media, then every change. */
    val media: StateFlow<SharedMediaUiState> =
        sharedMedia.state
            .flowOn(dispatcher)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SharedMediaUiState())

    private val user: Flow<UserLookup> =
        combine(started, attempts) { isStarted, _ -> isStarted }.flatMapLatest { isStarted ->
            if (!isStarted) flowOf(UserLookup.Loading) else lookUpUser()
        }

    private val fullInfo: Flow<UserFullInfo?> =
        started.flatMapLatest { isStarted ->
            if (!isStarted) {
                flowOf(null)
            } else {
                profileRepository.fullInfo(userId).map { outcome ->
                    when (outcome) {
                        is Outcome.Success -> {
                            outcome.value
                        }

                        is Outcome.Failure -> {
                            if (outcome.error.isWorthTelling()) {
                                effectChannel.trySend(
                                    ProfileEffect.ShowError(outcome.error),
                                )
                            }
                            null
                        }
                    }
                }
            }
        }

    private val chat: Flow<Chat?> = chatId.flatMapLatest { id -> id?.let(chatRepository::chat) ?: flowOf(null) }

    val uiState: StateFlow<ProfileUiState> =
        combine(user, fullInfo, chat, userRepository.myUserId, clock.minutes) { user, info, chat, myId, now ->
            Sources(user, info, chat, myId, now)
        }.flatMapLatest { it.withPersonalChannel() }
            .combine(overlay) { sources, overlay -> sources.toUiState(overlay) }
            .combine(photos) { state, photos -> state.withPhotos(photos) }
            .combine(idVisibility.shown) { state, shown -> state.withId(shown) }
            .flowOn(dispatcher)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ProfileUiState.Loading)

    init {
        // The screen creates the view model in the frame that first composes it. What it starts runs once that frame is
        // done (dispatched, not at once as the main thread's immediate dispatcher would), so the frame does not wait.
        viewModelScope.launch(Dispatchers.Main) { started.value = true }
        viewModelScope.launch { restoreNote() }
    }

    fun onEvent(event: ProfileEvent) {
        when (event) {
            ProfileEvent.Retry -> attempts.update { it + 1 }
            ProfileEvent.SendMessage -> openChat()
            ProfileEvent.OpenMiniApp -> openMiniApp()
            ProfileEvent.StartSecretChat -> showDialog(ProfileDialog.SecretChat)
            ProfileEvent.ConfirmSecretChat -> startSecretChat()
            ProfileEvent.ToggleMute -> toggleMute()
            ProfileEvent.Block -> showDialog(ProfileDialog.Block(nameOf(uiState.value)))
            ProfileEvent.ConfirmBlock -> setBlocked(true)
            ProfileEvent.Unblock -> setBlocked(false)
            ProfileEvent.DeleteChat -> showDialog(ProfileDialog.DeleteChat)
            ProfileEvent.ConfirmDeleteChat -> deleteChat()
            ProfileEvent.DismissDialog -> overlay.update { it.copy(dialog = null) }
            ProfileEvent.LoadMorePhotos -> loadPhotos()
            is ProfileEvent.OpenMention -> openMention(event.target)
            is ProfileEvent.SuggestBirthdate -> suggestBirthdate(event.birthdate)
            ProfileEvent.EditNote -> contactNote()?.let { note.open(it.firstName, it.text) }
            is ProfileEvent.NoteChanged -> note.edit(event.text)
            ProfileEvent.SaveNote -> note.save()
            ProfileEvent.DismissNote -> note.dismiss()
            else -> onRowEvent(event)
        }
    }

    /** The events of the information rows and the report sheet, which [onEvent] hands on. */
    private fun onRowEvent(event: ProfileEvent) {
        when (event) {
            ProfileEvent.Report -> {
                chatId.value?.let(reporting::start)
            }

            is ProfileEvent.ChooseReportOption -> {
                reporting.choose(event.index)
            }

            ProfileEvent.SendReportComment -> {
                reporting.sendComment()
            }

            ProfileEvent.DismissReport -> {
                reporting.dismiss()
            }

            is ProfileEvent.CopyUsername -> {
                copy("@${event.username}", CopiedText.Username)
            }

            is ProfileEvent.OpenPersonalChannel -> {
                effectChannel.trySend(ProfileEffect.OpenChat(event.chatId))
            }

            is ProfileEvent.ShareUsername -> {
                effectChannel.trySend(
                    ProfileEffect.Share("https://t.me/${event.username}"),
                )
            }

            ProfileEvent.CopyId -> {
                copy(userId.toString(), CopiedText.Id)
            }

            ProfileEvent.CopyPhone -> {
                phoneNumber()?.let { copy(it, CopiedText.Phone) }
            }

            ProfileEvent.CallPhone -> {
                phoneNumber()?.let { effectChannel.trySend(ProfileEffect.Dial(it)) }
            }

            ProfileEvent.CopyBio -> {
                bioText()?.let { copy(it, CopiedText.Bio) }
            }

            // The other events are handled by onEvent.
            else -> {}
        }
    }

    fun onMediaEvent(event: SharedMediaEvent) {
        when (event) {
            is SharedMediaEvent.Select -> sharedMedia.select(event.kind)
            SharedMediaEvent.LoadMore -> sharedMedia.loadMore()
            SharedMediaEvent.Retry -> sharedMedia.retry()
        }
    }

    /**
     * The user from memory, else from TDLib, then every change; once found, the private chat is made and the photos
     * load.
     */
    private fun lookUpUser(): Flow<UserLookup> =
        flow {
            emit(UserLookup.Loading)
            when (val found = userRepository.getUser(userId)) {
                is Outcome.Failure -> {
                    emit(UserLookup.Failed(found.error))
                }

                is Outcome.Success -> {
                    onUserFound(found.value)
                    emitAll(userRepository.user(userId).map { UserLookup.Found(it ?: found.value) })
                }
            }
        }

    /** Makes the private chat on the device (its shared media then load) and loads the photos, on the main thread. */
    private fun onUserFound(user: User) {
        viewModelScope.launch {
            if (user.profilePhoto != null && photos.value == PhotosLoad()) loadPhotos()
            if (chatId.value != null) return@launch
            when (val chat = chatRepository.privateChat(userId)) {
                is Outcome.Success -> {
                    chatId.value = chat.value.id
                    sharedMedia.start(chat.value.id)
                }

                // A deleted account Telegram has no chat with: no messages, no shared media.
                is Outcome.Failure -> {
                    if (!user.isDeleted && chat.error.isWorthTelling()) showError(chat.error)
                }
            }
        }
    }

    private fun loadPhotos() {
        val current = photos.value
        val loadedAll = current.totalCount != null && current.items.size >= current.totalCount
        if (current.isLoading || loadedAll || current.failed) return
        photos.update { it.copy(isLoading = true) }
        viewModelScope.launch {
            when (val page = profileRepository.profilePhotos(userId, offset = current.items.size)) {
                is Outcome.Success -> {
                    photos.update { loaded ->
                        val known = loaded.items.map { it.id }.toSet()
                        val added =
                            page.value.photos.filterNot { it.id in known }.map {
                                ProfilePhotoItem(
                                    it.id,
                                    it.photo,
                                )
                            }
                        loaded.copy(
                            items = loaded.items + added,
                            // A page that adds nothing ends the carousel, whatever the count says.
                            totalCount = if (added.isEmpty()) loaded.items.size else page.value.totalCount,
                            isLoading = false,
                        )
                    }
                }

                // The carousel is extra: without its photos the avatar still shows.
                is Outcome.Failure -> {
                    photos.update { it.copy(isLoading = false, failed = true) }
                }
            }
        }
    }

    /**
     * "Open app" (`docs/adr/0044-mini-apps.md`): the bot's main Mini App in its private chat, only while Settings'
     * "Mini Apps" is on; a bot restricted for the user shows Telegram's reason, and TDLib is not asked for the Mini
     * App. Where the bot cannot be read (no network), its error shows and nothing opens.
     */
    private fun openMiniApp() {
        val name = (uiState.value as? ProfileUiState.Content)?.actions?.miniAppBotName ?: return
        viewModelScope.launch {
            val route = MiniAppRoute(userId, chatId.value ?: 0, MiniAppRoute.SOURCE_MAIN, botName = name)
            val bot = userRepository.getUser(userId)
            val restriction = (bot as? Outcome.Success)?.value?.restrictionReason.orEmpty()
            effectChannel.send(
                when {
                    !miniAppSettings.enabled.first() -> ProfileEffect.MiniAppsOff
                    bot is Outcome.Failure -> ProfileEffect.ShowError(bot.error)
                    restriction.isNotEmpty() -> ProfileEffect.MiniAppRestricted(restriction)
                    else -> ProfileEffect.OpenMiniApp(route)
                },
            )
        }
    }

    private fun openChat() {
        val id = chatId.value
        if (id != null) {
            effectChannel.trySend(ProfileEffect.OpenChat(id))
            return
        }
        viewModelScope.launch {
            when (val chat = chatRepository.privateChat(userId)) {
                is Outcome.Success -> effectChannel.trySend(ProfileEffect.OpenChat(chat.value.id))
                is Outcome.Failure -> showError(chat.error)
            }
        }
    }

    /** Opens who a mention names: a user's profile, or the chat of a group or channel with that username. */
    private fun openMention(target: MentionTarget) {
        when (target) {
            is MentionTarget.User -> {
                effectChannel.trySend(ProfileEffect.OpenProfile(target.userId))
            }

            is MentionTarget.Username -> {
                viewModelScope.launch {
                    when (val owner = searchRepository.publicChat(target.username)) {
                        is Outcome.Success -> {
                            when (val found = owner.value) {
                                is UsernameOwner.User -> effectChannel.trySend(ProfileEffect.OpenProfile(found.userId))
                                is UsernameOwner.Chat -> effectChannel.trySend(ProfileEffect.OpenChat(found.chatId))
                            }
                        }

                        is Outcome.Failure -> {
                            showError(owner.error)
                        }
                    }
                }
            }
        }
    }

    private fun showDialog(dialog: ProfileDialog) {
        overlay.update { it.copy(dialog = dialog) }
    }

    private fun startSecretChat() {
        overlay.update { it.copy(dialog = null) }
        if (overlay.value.isStartingSecretChat) return
        overlay.update { it.copy(isStartingSecretChat = true) }
        viewModelScope.launch {
            val created = secretChatRepository.createSecretChat(userId)
            overlay.update { it.copy(isStartingSecretChat = false) }
            when (created) {
                is Outcome.Success -> effectChannel.trySend(ProfileEffect.OpenChat(created.value))
                is Outcome.Failure -> showError(created.error)
            }
        }
    }

    /** Suggests [birthdate] to the contact, once per pick; a snackbar says it went, or why it did not. */
    private fun suggestBirthdate(birthdate: Birthdate) {
        val offer = (uiState.value as? ProfileUiState.Content)?.info?.birthdaySuggestion ?: return
        if (overlay.value.isSuggestingBirthday) return
        overlay.update { it.copy(isSuggestingBirthday = true) }
        viewModelScope.launch {
            val sent = profileRepository.suggestBirthdate(userId, birthdate)
            overlay.update { it.copy(isSuggestingBirthday = false) }
            when (sent) {
                is Outcome.Success -> effectChannel.trySend(ProfileEffect.BirthdaySuggested(offer.firstName))
                is Outcome.Failure -> showError(sent.error)
            }
        }
    }

    /** Deletes the private chat with a deleted account for the user, then leaves the profile; a snackbar if not. */
    private fun deleteChat() {
        overlay.update { it.copy(dialog = null) }
        val id = chatId.value ?: return
        viewModelScope.launch {
            when (val deleted = chatRepository.deleteChat(id, forEveryone = false)) {
                is Outcome.Success -> effectChannel.trySend(ProfileEffect.ChatDeleted)
                is Outcome.Failure -> showError(deleted.error)
            }
        }
    }

    /** Mutes the chat forever or unmutes it; the chat's update shows the change. */
    private fun toggleMute() {
        val id = chatId.value
        val isMuted = (uiState.value as? ProfileUiState.Content)?.actions?.isMuted
        if (id == null || isMuted == null) return
        viewModelScope.launch {
            val changed = chatRepository.setMuted(id, !isMuted)
            if (changed is Outcome.Failure) showError(changed.error)
        }
    }

    /** Blocks or unblocks the user, shown at once ([Overlay.blocked]) once TDLib took it. */
    private fun setBlocked(blocked: Boolean) {
        overlay.update { it.copy(dialog = null) }
        if (overlay.value.isChangingBlock) return
        val name = nameOf(uiState.value)
        overlay.update { it.copy(isChangingBlock = true) }
        viewModelScope.launch {
            val sender = MessageSender.User(userId)
            val changed = if (blocked) blockListRepository.block(sender) else blockListRepository.unblock(sender)
            when (changed) {
                is Outcome.Success -> {
                    overlay.update { it.copy(isChangingBlock = false, blocked = blocked) }
                    effectChannel.trySend(ProfileEffect.BlockChanged(name, blocked))
                }

                is Outcome.Failure -> {
                    overlay.update { it.copy(isChangingBlock = false) }
                    showError(changed.error)
                }
            }
        }
    }

    private fun copy(
        text: String,
        what: CopiedText,
    ) {
        effectChannel.trySend(ProfileEffect.CopyText(text, what))
    }

    private fun contactNote(): ContactNote? = (uiState.value as? ProfileUiState.Content)?.info?.note

    /** Reopens the note dialog that was open before process death, once the contact's note is known. */
    private suspend fun restoreNote() {
        if (!note.hasSavedText()) return
        val known =
            uiState
                .filterIsInstance<ProfileUiState.Content>()
                .first { it.info.note != null }
                .info.note
        known?.let { note.restore(it.firstName, it.text) }
    }

    private fun phoneNumber(): String? = (uiState.value as? ProfileUiState.Content)?.info?.phoneNumber

    private fun bioText(): String? =
        (uiState.value as? ProfileUiState.Content)
            ?.info
            ?.bio
            ?.text
            ?.takeIf { it.isNotBlank() }

    private fun showError(error: DomainError) {
        if (error != DomainError.Silent) effectChannel.trySend(ProfileEffect.ShowError(error))
    }

    private fun Sources.toUiState(overlay: Overlay): ProfileUiState =
        when (user) {
            UserLookup.Loading -> ProfileUiState.Loading
            is UserLookup.Failed -> ProfileUiState.Error(user.error)
            is UserLookup.Found -> content(user.user, overlay)
        }

    private fun Sources.content(
        user: User,
        overlay: Overlay,
    ): ProfileUiState.Content {
        val isBot = user.type == UserType.Bot
        val phoneNumber = user.phoneNumber.takeIf { it.isNotBlank() }?.let { "+$it" }
        return ProfileUiState.Content(
            header = header(user),
            info =
                ProfileInfo(
                    bio = bio(info, isBot),
                    isBot = isBot,
                    usernames = user.usernames,
                    phoneNumber = phoneNumber,
                    // Once the full info is known, so the row does not show before Telegram sent the number.
                    phoneHiddenBy =
                        user.firstName.takeIf {
                            phoneNumber == null && info != null &&
                                isPersonOtherThanMe(user)
                        },
                    birthday = info?.birthdate?.let(::birthday),
                    personalChannel = personalChannel?.let { PersonalChannel(it.id, it.title) },
                    birthdaySuggestion = info?.let { birthdaySuggestionOf(user, it, overlay) },
                    note = info?.let { contactNoteOf(user, it) },
                    // The chat's "Disable sharing" (Telegram Premium), as it is: forwarding, copying and saving off.
                    isSharingDisabled = chat?.hasProtectedContent == true && user.id != myUserId,
                ),
            actions = actions(user, overlay),
            dialog = overlay.dialog,
            isDeletedAccount = user.isDeleted,
            stranger = strangerOf(user),
        )
    }

    /** The card about someone not in the contacts who wrote first (the owner's board 24c); null for anyone else. */
    private fun Sources.strangerOf(user: User): ProfileStranger? =
        ProfileStranger(user.firstName, info?.groupsInCommon ?: 0).takeIf {
            chat?.actionBar is ChatActionBar.ReportAddBlock && !user.isContact && isPersonOtherThanMe(user)
        }

    /** [user] is a person (not a bot or a deleted account) other than the current user. */
    private fun Sources.isPersonOtherThanMe(user: User): Boolean =
        user.type == UserType.Regular && !user.isDeleted && user.id != myUserId

    /** What can be done on the profile of [user]: nothing to block, report or start a secret chat with oneself. */
    private fun Sources.actions(
        user: User,
        overlay: Overlay,
    ): ProfileActions {
        val isSelf = user.id == myUserId
        val isDeleted = user.isDeleted
        val isRegular = user.type == UserType.Regular && !isDeleted
        val blockedNow = overlay.blocked?.takeIf { info == null || info.isBlocked != it } ?: info?.isBlocked
        return ProfileActions(
            isSelf = isSelf,
            // A deleted account's one action is deleting the chat (board 24): its messages stay readable there.
            canMessage = user.haveAccess && !isDeleted,
            isMuted = mutedOf(user),
            canStartSecretChat = isRegular && !isSelf && user.haveAccess,
            isStartingSecretChat = overlay.isStartingSecretChat,
            contact = contactAction(user).takeIf { isRegular && !isSelf },
            isBlocked = blockedNow.takeIf { !isSelf && !isDeleted },
            isChangingBlock = overlay.isChangingBlock,
            canReport = !isSelf && !isDeleted && chat != null,
            callUserId = user.id.takeIf { isRegular && !isSelf && info?.canBeCalled == true },
            exportChatId = exportChatIdOf(user),
            canDeleteChat = isDeleted && chat != null,
            shareUsername = botLinkOf(user),
            isBot = user.type == UserType.Bot,
            blockName = user.firstName.ifBlank { user.lastName }.trim(),
            miniAppBotName = miniAppBotNameOf(user),
        )
    }

    /** A bot's name where it has a main Mini App, for its "Open app" pill; null for everyone else. */
    private fun miniAppBotNameOf(user: User): String? =
        listOf(user.firstName, user.lastName)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .takeIf { user.type == UserType.Bot && user.hasMainMiniApp && !user.isDeleted }

    /** Whether the private chat is muted; null where it cannot be changed: Saved Messages, a deleted account's chat. */
    private fun Sources.mutedOf(user: User): Boolean? = chat?.isMuted?.takeIf { user.id != myUserId && !user.isDeleted }

    /** The private chat "Export chat" exports: none where its content may not be saved, or with a deleted account. */
    private fun Sources.exportChatIdOf(user: User): Long? =
        chat?.takeIf { !it.hasProtectedContent && !user.isDeleted }?.id

    /** The username a bot's "Share" pill shares; null for anyone but a bot (board 24d). */
    private fun botLinkOf(user: User): String? =
        user.usernames.firstOrNull()?.takeIf { user.type == UserType.Bot && !user.isDeleted }

    private fun Sources.header(user: User): ProfileHeader {
        val isDeleted = user.isDeleted
        return ProfileHeader(
            userId = user.id,
            name = if (isDeleted) UiText.resource(UiR.string.user_deleted_account) else user.fullName(),
            photo = user.profilePhoto,
            placeholderIcon = if (isDeleted) UiR.drawable.ic_person_off_filled else null,
            status =
                when {
                    isDeleted -> null
                    user.type == UserType.Bot -> UiText.resource(R.string.profile_status_bot)
                    user.isSupport -> UiText.resource(R.string.profile_status_support)
                    else -> statusFormatter().status(user.status, now)
                },
            isOnline = !isDeleted && user.type != UserType.Bot && user.status.isOnlineAt(now.epochSecond),
            isVerified = user.isVerified,
            isPremium = user.isPremium,
            warning =
                when {
                    user.isScam -> ProfileWarning.Scam
                    user.isFake -> ProfileWarning.Fake
                    else -> null
                },
            emojiStatusId = if (isDeleted) 0 else user.emojiStatusId,
            profileColor = if (isDeleted) -1 else user.profileAccentColorId,
        )
    }

    /** The offer to suggest a birthday to a contact who shows none; null for anyone else. */
    private fun Sources.birthdaySuggestionOf(
        user: User,
        full: UserFullInfo,
        overlay: Overlay,
    ): BirthdaySuggestionOffer? =
        BirthdaySuggestionOffer(user.firstName, overlay.isSuggestingBirthday).takeIf {
            full.birthdate == null && isContactOf(user)
        }

    /** [user] is a contact the current user keeps notes about and may suggest a birthday to: a person, not oneself. */
    private fun Sources.isContactOf(user: User): Boolean = user.isContact && isPersonOtherThanMe(user)

    /** The note row of a contact (a regular user, not oneself); null for anyone else. */
    private fun Sources.contactNoteOf(
        user: User,
        full: UserFullInfo,
    ): ContactNote? = ContactNote(full.note.text, user.firstName).takeIf { isContactOf(user) }

    /** The bio, or a bot's description as plain text; null without one. */
    private fun bio(
        info: UserFullInfo?,
        isBot: Boolean,
    ): FormattedText? {
        if (info == null) return null
        val description = info.botDescription
        return when {
            isBot && description != null -> FormattedText(description, persistentListOf())
            info.bio.text.isNotBlank() -> info.bio
            else -> null
        }
    }

    /**
     * "December 10, 1815", or "December 10" without a year, in the user's language; null for a date that does not
     * exist.
     */
    private fun birthday(birthdate: Birthdate): String? {
        val locale = locale()
        val year = birthdate.year
        return runCatching {
            val date = LocalDate.of(year ?: LEAP_YEAR, birthdate.month, birthdate.day)
            val formatter =
                runCatching {
                    DateTimeFormatter.ofPattern(
                        timePatterns.bestPattern(
                            locale,
                            if (year !=
                                null
                            ) {
                                "yMMMMd"
                            } else {
                                "MMMMd"
                            },
                        ),
                        locale,
                    )
                }.getOrElse { DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale) }
            formatter.format(date)
        }.getOrNull()
    }

    private fun statusFormatter(): UserStatusFormatter {
        val zone = clock.zone()
        val locale = locale()
        val is24HourClock = timePatterns.is24HourClock()
        return statusFormatter?.takeIf { it.isFor(zone, locale, is24HourClock) }
            ?: UserStatusFormatter(zone, locale, is24HourClock, timePatterns).also { statusFormatter = it }
    }

    private fun mediaMapper(): SharedMediaMapper {
        val zone = clock.zone()
        val locale = locale()
        val year = clock.now().atZone(zone).year
        return mediaMapper?.takeIf { it.isFor(zone, locale, year) }
            ?: SharedMediaMapper(zone, locale, timePatterns, year).also { mediaMapper = it }
    }

    /** What the profile is made from, as of one emission. */
    private class Sources(
        val user: UserLookup,
        val info: UserFullInfo?,
        val chat: Chat?,
        val myUserId: Long?,
        val now: Instant,
        val personalChannel: Chat? = null,
    )

    /** [this] with the channel the user shows on their profile, asked for once where TDLib has not announced it. */
    private fun Sources.withPersonalChannel(): Flow<Sources> {
        val id = info?.personalChatId ?: 0L
        if (id == 0L) return flowOf(this)
        return flow {
            if (chatRepository.chat(id).first() == null) chatRepository.getChat(id)
            emitAll(chatRepository.chat(id).map { Sources(user, info, chat, myUserId, now, it) })
        }
    }

    /** The user as far as found. */
    private sealed interface UserLookup {
        data object Loading : UserLookup

        data class Found(
            val user: User,
        ) : UserLookup

        data class Failed(
            val error: DomainError,
        ) : UserLookup
    }

    /**
     * What the user started on the profile: the dialog shown, and the requests on their way.
     *
     * @property blocked what blocking or unblocking set, shown until the full info says the same; null before.
     */
    private data class Overlay(
        val dialog: ProfileDialog? = null,
        val isStartingSecretChat: Boolean = false,
        val isChangingBlock: Boolean = false,
        val blocked: Boolean? = null,
        val isSuggestingBirthday: Boolean = false,
    )

    /** The carousel's photos as far as loaded; [totalCount] null before the first page. */
    private data class PhotosLoad(
        val items: List<ProfilePhotoItem> = emptyList(),
        val totalCount: Int? = null,
        val isLoading: Boolean = false,
        val failed: Boolean = false,
    )

    /** The user's ID in the information rows while [shown] ("Show IDs"). */
    private fun ProfileUiState.withId(shown: Boolean): ProfileUiState =
        if (shown && this is ProfileUiState.Content) copy(info = info.copy(id = userId)) else this

    private fun ProfileUiState.withPhotos(load: PhotosLoad): ProfileUiState =
        if (this is ProfileUiState.Content) {
            copy(photos = ProfilePhotos(load.items.toImmutableList(), load.totalCount ?: 0))
        } else {
            this
        }

    private companion object {
        /** Keeps the state flowing through a configuration change, as the conversation does. */
        const val STOP_TIMEOUT_MILLIS = 5_000L

        const val KEY_MEDIA_TAB = "profile.mediaTab"

        /** A year with February 29, for a birthday shown without its year. */
        const val LEAP_YEAR = 2000
    }
}

/** "Edit contact" for a contact, "Add to contacts" for anyone else. */
private fun contactAction(user: User): ContactAction = if (user.isContact) ContactAction.Edit else ContactAction.Add

/** The name the dialogs and snackbars use. */
private fun nameOf(state: ProfileUiState): UiText =
    (state as? ProfileUiState.Content)?.header?.name ?: UiText.resource(UiR.string.user_deleted_account)

private fun mediaKindOf(name: String): SharedMediaKind? = SharedMediaKind.entries.firstOrNull { it.name == name }

/** Errors a snackbar tells about: those the user can do something about, unlike a user Telegram hides. */
private fun DomainError.isWorthTelling(): Boolean = this is DomainError.FloodWait || this == DomainError.Network
