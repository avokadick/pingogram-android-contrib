package dev.kyralabs.pingogram.feature.chat.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.CreationExtras
import dev.kyralabs.pingogram.core.common.result.Outcome
import dev.kyralabs.pingogram.core.domain.model.AppInfo
import dev.kyralabs.pingogram.core.domain.model.Chat
import dev.kyralabs.pingogram.core.domain.model.ChatHistory
import dev.kyralabs.pingogram.core.domain.model.LanguageDetection
import dev.kyralabs.pingogram.core.domain.model.MessageTopic
import dev.kyralabs.pingogram.core.testing.FakeAppLanguageRepository
import dev.kyralabs.pingogram.core.testing.FakeComposerSettingsRepository
import dev.kyralabs.pingogram.core.testing.FakeCustomEmojiRepository
import dev.kyralabs.pingogram.core.testing.FakeDeviceLanguageDetector
import dev.kyralabs.pingogram.core.testing.FakeDeviceTextFinder
import dev.kyralabs.pingogram.core.testing.FakeDirectMessagesTopicRepository
import dev.kyralabs.pingogram.core.testing.FakePlaybackSettingsRepository
import dev.kyralabs.pingogram.core.testing.FakeSavedMessagesTopicRepository
import dev.kyralabs.pingogram.core.testing.FakeShownChatListRepository
import dev.kyralabs.pingogram.core.testing.FakeMiniAppSettingsRepository
import dev.kyralabs.pingogram.core.testing.FakeSnippetRepository
import dev.kyralabs.pingogram.core.testing.FakeSponsoredMessageRepository
import dev.kyralabs.pingogram.core.testing.FakeTranscriptRepository
import dev.kyralabs.pingogram.core.testing.FakeTranscriptionSettingsRepository
import dev.kyralabs.pingogram.core.testing.FakeTypingStatusRepository
import dev.kyralabs.pingogram.core.testing.FakeVoiceTranscriber
import dev.kyralabs.pingogram.core.ui.text.UiText
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.ME
import dev.kyralabs.pingogram.feature.chat.ui.ChatFixtures.NOW
import dev.kyralabs.pingogram.feature.chat.ui.bot.BotStartInbox
import dev.kyralabs.pingogram.feature.chat.ui.bot.SlashSources
import dev.kyralabs.pingogram.feature.chat.ui.inline.InlineBotRepositories
import dev.kyralabs.pingogram.feature.chat.ui.inline.InlineLocationConsent
import dev.kyralabs.pingogram.feature.chat.ui.location.FakeDeviceLocationRepository
import dev.kyralabs.pingogram.feature.chat.ui.pinned.PinnedJumps
import dev.kyralabs.pingogram.feature.chat.ui.search.ChatSearchRepositories
import dev.kyralabs.pingogram.feature.chat.ui.search.FakeChatSearchRepository
import dev.kyralabs.pingogram.feature.chat.ui.search.FakeGroupInfoRepository
import dev.kyralabs.pingogram.feature.chat.ui.share.ShareInbox
import dev.kyralabs.pingogram.feature.chat.ui.transcription.TranscriptionRepositories
import dev.kyralabs.pingogram.feature.chat.ui.translation.TranslationRepositories
import dev.kyralabs.pingogram.feature.chat.ui.videonote.VideoNoteRecording
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import java.time.LocalDate
import java.util.Locale
import kotlin.reflect.KClass
import kotlin.reflect.cast

/**
 * The fakes and helpers the tests of [ChatViewModel] share: the view model on fakes of the domain repositories, of
 * the player and of the voice and video recorders (whose clock is the test's), a fake wall clock at [NOW] in UTC,
 * fixed English time patterns and a log that keeps what it is told.
 */
@OptIn(ExperimentalCoroutinesApi::class)
abstract class ChatViewModelHarness {
    protected val chats = FakeChatRepository()
    protected val shownLists = FakeShownChatListRepository()
    protected val messages = FakeMessageRepository()
    protected val messageActions = FakeMessageActionRepository()
    protected val attachments = FakeAttachmentRepository()
    protected val voiceNotes = FakeVoiceNoteRepository()
    protected val videoNotes = FakeVideoNoteRepository()
    protected val composerSettings = FakeComposerSettingsRepository()
    protected val sendAs = FakeSendAsRepository()
    protected val secretChats = FakeSecretChatRepository()
    protected val sponsored = FakeSponsoredMessageRepository()
    protected val users = FakeUserRepository().apply { myUserId.value = ME }
    protected val groups = FakeGroupRepository()
    protected val actions = FakeChatActionRepository()
    protected val files = FakeFileRepository()
    protected val search = FakeSearchRepository()
    protected val sharedStorage = FakeSharedStorageRepository()
    protected val clock = FakeWallClock(NOW)
    protected val savedState = SavedStateHandle()

    /** The account the screens show, for where [chatPlaces] keeps each conversation's place. */
    protected var activeAccount = 0

    /** Where the user left each conversation, shared by the view models of a test as by those of a process. */
    protected val chatPlaces = ChatPlaces { activeAccount }

    /** What the device finds in messages' texts: nothing unless a test says so. */
    protected val textFinder = FakeDeviceTextFinder()
    protected val playbackSettings = FakePlaybackSettingsRepository()
    protected val typingStatus = FakeTypingStatusRepository()

    /** The app's scope the view models get, where clearing one finishes its work; none unless a test sets it. */
    protected var appScope: CoroutineScope? = null
    internal val player = FakeAudioPlayer()
    internal val recorder = FakeVoiceRecorder()
    internal val camera = FakeVideoNoteRecorder()
    protected val autoDownloads = FakeAutoDownloadPolicy()
    protected val joins = FakeChatJoinRepository()
    protected val pinnedMessages = FakePinnedMessageRepository()
    protected val hiddenPins = FakeHiddenPinsRepository()
    protected val forumTopics = FakeForumTopicRepository()
    protected val threads = FakeMessageThreadRepository()
    protected val savedTopics = FakeSavedMessagesTopicRepository()
    protected val directTopics = FakeDirectMessagesTopicRepository()

    private fun threadRepositories() =
        ThreadRepositories(
            pinnedMessages,
            hiddenPins,
            forumTopics,
            threads,
            savedTopics,
            directTopics,
            users,
            chats,
            shownLists,
            pinnedJumps,
        )

    protected val shareInbox = ShareInbox()
    internal val pinnedJumps = PinnedJumps()
    protected val botButtons = FakeBotButtonRepository()
    protected val bots = FakeBotInfoRepository()
    protected val snippets = FakeSnippetRepository()
    protected val miniAppSettings = FakeMiniAppSettingsRepository()
    protected val botStarts = BotStartInbox()
    protected val inlineBots = FakeInlineBotRepository()
    internal val deviceLocation = FakeDeviceLocationRepository()
    protected val locationConsent = InlineLocationConsent()
    protected val translations = FakeTranslationRepository()
    protected val transcriber = FakeVoiceTranscriber()
    protected val transcripts = FakeTranscriptRepository()
    protected val transcriptionSettings = FakeTranscriptionSettingsRepository()
    private val transcription get() = TranscriptionRepositories(transcriber, transcripts, transcriptionSettings, files)

    /** Texts are in English, the user's language, unless a test says otherwise. */
    protected val languageDetector = FakeDeviceLanguageDetector(default = LanguageDetection.Detected("en"))
    protected val appLanguage = FakeAppLanguageRepository()
    protected val hiddenTranslateBars = FakeHiddenTranslateBarsRepository()
    internal val chatSearch = FakeChatSearchRepository()
    internal val groupMembers = FakeGroupInfoRepository()
    protected val customEmoji = FakeCustomEmojiRepository()
    protected val polls = FakePollRepository()
    protected val checklists = FakeChecklistRepository()
    protected val scheduledMessages = FakeScheduledMessageRepository()
    protected val giveaways = FakeGiveawayRepository()

    /** Every message logged, in order. */
    protected val logged = mutableListOf<String>()

    /** The view models the test made, for [runViewModelTest]. */
    private val created = mutableListOf<ChatViewModel>()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(StandardTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    /**
     * A view model of [chatId] (of its forum topic or message thread [topic], if not null), opened at [messageId] if
     * not null, whose state is collected, as by the screen.
     */
    protected fun TestScope.viewModel(
        chatId: Long = ChatFixtures.PRIVATE_CHAT,
        handle: SavedStateHandle = savedState,
        messageId: Long? = null,
        topic: MessageTopic? = null,
        originalQuality: Boolean = false,
        appInfo: AppInfo = AppInfo(versionName = ""),
    ): ChatViewModel {
        val viewModel =
            ChatViewModel(
                chatId = chatId,
                savedStateHandle = handle,
                chatRepository = chats,
                messages = messages,
                messageActionRepository = messageActions,
                sponsoredMessageRepository = sponsored,
                attachmentRepository = attachments,
                userRepository = users,
                groupRepository = groups,
                chatActionRepository = actions,
                fileRepository = files,
                searchRepository = search,
                sharedStorageRepository = sharedStorage,
                clock = clock,
                timePatterns = FakeTimePatterns(),
                dispatcher = StandardTestDispatcher(testScheduler),
                locale = { Locale.US },
                audioPlayer = player,
                voiceRecorder = recorder,
                voiceNoteRepository = voiceNotes,
                videoNotes = VideoNoteRecording(camera, videoNotes, composerSettings),
                confirmsBotCommands = composerSettings.confirmsBotCommands,
                sendAsRepository = sendAs,
                secretChatRepository = secretChats,
                autoDownloadPolicy = autoDownloads,
                chatJoinRepository = joins,
                threadRepositories = threadRepositories(),
                shareInbox = shareInbox,
                botButtonRepository = botButtons,
                slashSources = SlashSources(bots, snippets, miniAppSettings),
                botStartInbox = botStarts,
                inlineBotRepositories = InlineBotRepositories(inlineBots, deviceLocation, locationConsent, botStarts),
                translationRepositories =
                    TranslationRepositories(translations, languageDetector, appLanguage, hiddenTranslateBars),
                searchRepositories = ChatSearchRepositories(chatSearch, groupMembers),
                customEmojiRepository = customEmoji,
                pollRepository = polls,
                checklistRepository = checklists,
                scheduledMessageRepository = scheduledMessages,
                giveawayRepository = giveaways,
                log = { logged += it },
                initialMessageId = messageId,
                recordingClock = { testScheduler.currentTime },
                topic = topic,
                sendsPhotosInOriginalQuality = flowOf(originalQuality),
                sendsTypingStatus = typingStatus.enabled,
                cleanupScope = appScope,
                appInfo = appInfo,
                transcriptionRepositories = transcription,
                places = chatPlaces,
                textFinder = textFinder,
                playbackSettings = playbackSettings,
            )
        opened(viewModel)
        return viewModel
    }

    /** Keeps [viewModel] for [runViewModelTest] and collects it as the screen does. */
    private fun TestScope.opened(viewModel: ChatViewModel) {
        created += viewModel
        collectAsTheScreen(viewModel)
        runCurrent()
    }

    /**
     * Collects what the screen collects of [viewModel]: its state, and the transfers that the list reads apart from it
     * ([ChatTransfers.collect]).
     */
    private fun TestScope.collectAsTheScreen(viewModel: ChatViewModel) {
        val screen = UnconfinedTestDispatcher(testScheduler)
        backgroundScope.launch(screen) { viewModel.uiState.collect {} }
        backgroundScope.launch(screen) { viewModel.transfers.fileStates.collect {} }
        backgroundScope.launch(screen) { viewModel.transfers.uploads.collect {} }
    }

    /**
     * [runTest] that clears every view model the test made once [testBody] ends, which stops what still runs in their
     * scopes: [runTest] runs every task left before it returns, and the progress ticker of something playing never
     * runs out.
     */
    protected fun runViewModelTest(testBody: suspend TestScope.() -> Unit) =
        runTest {
            try {
                testBody()
            } finally {
                created.forEach(::clear)
            }
        }

    /** A view model of [chat] showing [history]. */
    protected fun TestScope.showing(
        chat: Chat,
        history: ChatHistory,
    ): ChatViewModel {
        chats.setChats(chat)
        messages.setHistory(chat.id, history)
        return viewModel(chat.id)
    }

    protected fun TestScope.send(
        viewModel: ChatViewModel,
        vararg events: ChatEvent,
    ) {
        events.forEach {
            viewModel.onEvent(it)
            runCurrent()
        }
    }

    /** Clears [viewModel] as leaving the screen does: through a [ViewModelStore], which closes what it holds. */
    protected fun clear(viewModel: ChatViewModel) {
        val store = ViewModelStore()
        val factory =
            object : ViewModelProvider.Factory {
                override fun <T : ViewModel> create(
                    modelClass: KClass<T>,
                    extras: CreationExtras,
                ): T = modelClass.cast(viewModel)
            }
        ViewModelProvider.create(store, factory)[ChatViewModel::class]
        store.clear()
    }

    protected val ChatViewModel.state get() = uiState.value

    protected val ChatViewModel.fileStates get() = transfers.fileStates.value

    protected val ChatViewModel.uploads get() = transfers.uploads.value

    protected val ChatViewModel.content get() = state.content as ChatContent.Content

    protected val ChatViewModel.items get() = content.items

    protected val ChatViewModel.anchor get() = content.anchor

    protected val ChatViewModel.bubbles get() = items.filterIsInstance<ChatItem.Bubble>()

    protected fun ChatViewModel.bubble(id: Long) = bubbles.single { it.id == id }

    protected val ChatViewModel.subtitle get() = state.header?.subtitle

    /**
     * The items as short descriptions, newest first: `m<id>`, `s<id>` for service messages, dates, the divider and
     * `ad<id>` for sponsored messages.
     */
    protected fun ChatViewModel.outline(): List<String> =
        items.map { item ->
            when (item) {
                is ChatItem.Bubble -> "m${item.id}"
                is ChatItem.Service -> "s${item.id}"
                is ChatItem.DateSeparator -> "date:${LocalDate.ofEpochDay(item.epochDay)}"
                is ChatItem.UnreadDivider -> "unread"
                is ChatItem.Sponsored -> "ad${item.card.id}"
            }
        }

    protected fun res(
        id: Int,
        vararg args: Any,
    ) = UiText.resource(id, *args)

    protected fun plural(
        id: Int,
        count: Int,
    ) = UiText.plural(id, count, count)

    /** A loadOlder that never answers. */
    protected val loadsForever: suspend (Long) -> Outcome<Unit> = {
        CompletableDeferred<Outcome<Unit>>().await()
    }
}
