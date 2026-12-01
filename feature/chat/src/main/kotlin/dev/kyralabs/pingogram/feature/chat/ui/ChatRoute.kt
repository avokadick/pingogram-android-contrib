package dev.kyralabs.pingogram.feature.chat.ui

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.os.Build
import android.text.format.DateFormat
import android.view.Surface
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalResources
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.kyralabs.pingogram.core.domain.model.MessageTopic
import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import dev.kyralabs.pingogram.core.ui.component.LocalMiniAppSettingsLauncher
import dev.kyralabs.pingogram.core.ui.component.LocalPollStatisticsLauncher
import dev.kyralabs.pingogram.core.ui.component.SecureWindow
import dev.kyralabs.pingogram.core.ui.file.ExternalFileResult
import dev.kyralabs.pingogram.core.ui.file.viewTdlibFile
import dev.kyralabs.pingogram.core.ui.sticker.CustomEmojiRenderer
import dev.kyralabs.pingogram.core.ui.sticker.LocalCustomEmoji
import dev.kyralabs.pingogram.core.ui.sticker.rememberCustomEmojiRenderer
import dev.kyralabs.pingogram.core.ui.text.IncognitoKeyboard
import dev.kyralabs.pingogram.core.ui.text.isDebuggable
import dev.kyralabs.pingogram.core.ui.theme.WallpaperColorsTheme
import dev.kyralabs.pingogram.core.ui.theme.isDarkTheme
import dev.kyralabs.pingogram.core.ui.trace.MediaViewerTrace
import dev.kyralabs.pingogram.core.ui.transition.LocalSharedMediaShapes
import dev.kyralabs.pingogram.core.ui.wallpaper.PhotoSeedEffect
import dev.kyralabs.pingogram.feature.chat.R
import dev.kyralabs.pingogram.feature.chat.ui.actionbar.ChatActionBarHost
import dev.kyralabs.pingogram.feature.chat.ui.actionbar.ChatActionBarViewModel
import dev.kyralabs.pingogram.feature.chat.ui.ai.AiEditorHost
import dev.kyralabs.pingogram.feature.chat.ui.ai.AiEditorViewModel
import dev.kyralabs.pingogram.feature.chat.ui.attach.AttachLaunchers
import dev.kyralabs.pingogram.feature.chat.ui.attach.AttachOption
import dev.kyralabs.pingogram.feature.chat.ui.attach.rememberAttachInputs
import dev.kyralabs.pingogram.feature.chat.ui.attach.rememberAttachLaunchers
import dev.kyralabs.pingogram.feature.chat.ui.birthday.BirthdayErrorsEffect
import dev.kyralabs.pingogram.feature.chat.ui.birthday.BirthdaySuggestionsViewModel
import dev.kyralabs.pingogram.feature.chat.ui.birthday.LocalBirthdaySuggestions
import dev.kyralabs.pingogram.feature.chat.ui.bookmarks.BookmarkSheetHost
import dev.kyralabs.pingogram.feature.chat.ui.bookmarks.BookmarkSheetViewModel
import dev.kyralabs.pingogram.feature.chat.ui.composer.ComposerFocusState
import dev.kyralabs.pingogram.feature.chat.ui.composer.LocalSendKeys
import dev.kyralabs.pingogram.feature.chat.ui.composer.LocalSendsSilently
import dev.kyralabs.pingogram.feature.chat.ui.composer.LocalShowsUndoRedo
import dev.kyralabs.pingogram.feature.chat.ui.composer.ReplaceMedia
import dev.kyralabs.pingogram.feature.chat.ui.composer.SendKeysViewModel
import dev.kyralabs.pingogram.feature.chat.ui.composer.rememberComposerFocusState
import dev.kyralabs.pingogram.feature.chat.ui.content.LocalVideoNoteSurface
import dev.kyralabs.pingogram.feature.chat.ui.dates.addToCalendar
import dev.kyralabs.pingogram.feature.chat.ui.emoji.EmojiPackEffects
import dev.kyralabs.pingogram.feature.chat.ui.emoji.EmojiPackViewModel
import dev.kyralabs.pingogram.feature.chat.ui.emoji.LocalEmojiPackOpener
import dev.kyralabs.pingogram.feature.chat.ui.emoji.rememberEmojiPackOpener
import dev.kyralabs.pingogram.feature.chat.ui.forward.ForwardBottomSheet
import dev.kyralabs.pingogram.feature.chat.ui.interactions.MessageInteractionsHost
import dev.kyralabs.pingogram.feature.chat.ui.interactions.MessageInteractionsRequest
import dev.kyralabs.pingogram.feature.chat.ui.interactions.MessageInteractionsViewModel
import dev.kyralabs.pingogram.feature.chat.ui.keyword.KeywordMatchViewModel
import dev.kyralabs.pingogram.feature.chat.ui.keyword.KeywordShown
import dev.kyralabs.pingogram.feature.chat.ui.keyword.LocalKeywordMatchBar
import dev.kyralabs.pingogram.feature.chat.ui.keyword.rememberKeywordMatchSlot
import dev.kyralabs.pingogram.feature.chat.ui.listen.ListenEffects
import dev.kyralabs.pingogram.feature.chat.ui.listen.ListenViewModel
import dev.kyralabs.pingogram.feature.chat.ui.listen.LocalListenBar
import dev.kyralabs.pingogram.feature.chat.ui.listen.LocalListenToUnread
import dev.kyralabs.pingogram.feature.chat.ui.listen.rememberListenSlot
import dev.kyralabs.pingogram.feature.chat.ui.listen.rememberListenToUnread
import dev.kyralabs.pingogram.feature.chat.ui.listen.routing
import dev.kyralabs.pingogram.feature.chat.ui.listen.withListen
import dev.kyralabs.pingogram.feature.chat.ui.location.ShareLocationViewModel
import dev.kyralabs.pingogram.feature.chat.ui.location.rememberLocationInputs
import dev.kyralabs.pingogram.feature.chat.ui.muted.ChatMutedWordsViewModel
import dev.kyralabs.pingogram.feature.chat.ui.muted.MutedMessages
import dev.kyralabs.pingogram.feature.chat.ui.panel.EmojiPanelViewModel
import dev.kyralabs.pingogram.feature.chat.ui.pinned.LocalPinnedMessagesLauncher
import dev.kyralabs.pingogram.feature.chat.ui.reminders.LocalReminderChips
import dev.kyralabs.pingogram.feature.chat.ui.reminders.ReminderChips
import dev.kyralabs.pingogram.feature.chat.ui.reminders.ReminderSheetHost
import dev.kyralabs.pingogram.feature.chat.ui.reminders.ReminderSheetViewModel
import dev.kyralabs.pingogram.feature.chat.ui.secret.SecretChatBottomSheet
import dev.kyralabs.pingogram.feature.chat.ui.sendas.SendAsBottomSheet
import dev.kyralabs.pingogram.feature.chat.ui.suggested.SuggestedPostAnswerDialog
import dev.kyralabs.pingogram.feature.chat.ui.suggested.SuggestedPostsViewModel
import dev.kyralabs.pingogram.feature.chat.ui.topics.TopicManagementDialogs
import dev.kyralabs.pingogram.feature.chat.ui.topics.rememberTopicActions
import dev.kyralabs.pingogram.feature.chat.ui.transcription.transcriptionNotice
import dev.kyralabs.pingogram.feature.chat.ui.translation.failureNotice
import dev.kyralabs.pingogram.feature.chat.ui.voice.voiceNoticeText
import dev.kyralabs.pingogram.feature.chat.ui.voice.voiceStartOrAsk
import dev.kyralabs.pingogram.feature.chat.ui.wallpaper.ChatWallpaperViewModel
import dev.kyralabs.pingogram.feature.chat.ui.wallpaper.LocalConversationWallpaper
import dev.kyralabs.pingogram.feature.chat.ui.welcome.WelcomePackViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import dev.kyralabs.pingogram.core.ui.R as UiR

/**
 * The conversation of chat [chatId] (of its forum topic or message thread [topic], if not null; [ChatRoute] decides
 * what a chat opens to), pushed above the Chats tab or in its detail pane, opened at [messageId] when search found it
 * there (the view model then anchors the list there instead of the unread divider): hoists its
 * [ChatViewModel], and
 * tells it when the screen is started and stopped, which opens and closes the chat in TDLib (`docs/PERFORMANCE.md`
 * §3). The effect follows the screen's lifecycle rather than the view model's: the screen stops when another screen
 * covers it or the app goes to the background, and stops and disposes when it is left, or when the pane shows another
 * chat, whose view model replaces this one. A rotation stops and starts it again with the same view model, so the chat
 * ends up open; the composer's text lives in the view model too. [onBack] leaves it; null shows no back button. The
 * view model's [ChatEffect]s show snackbars, open a downloaded document in another app or a location in a maps app, or
 * open a photo, video or GIF in the media viewer through [onOpenMedia], which the app navigates with (features do not
 * know each other). The attach menu's options open the system's pickers and the camera app ([AttachLaunchers]); a
 * snackbar says when no app opens; the "Location" sheet has its own view model ([ShareLocationViewModel], keyed by
 * the chat like this one), which finds the location the conversation then sends; so does the emoji and sticker panel
 * ([EmojiPanelViewModel]), whose stickers the conversation sends. The forward sheet
 * ([ForwardBottomSheet]) shows over the screen while the view model has one; the snackbar after forwarding to one other
 * chat opens it through [onOpenChat]. So does the send-as picker ([SendAsBottomSheet]), a secret chat's timer and
 * key ([SecretChatBottomSheet]), the bots' commands (`BotCommandsBottomSheet`), and the members whose messages the
 * search in the chat finds (`SearchSenderSheet`). Who saw a group message and who reacted to it has its own view model
 * ([MessageInteractionsViewModel], keyed by the chat), whose rows open a profile through [onOpenProfile] or a
 * channel's info through [onOpenChatInfo] ([onOpenChat] without it). Custom emoji draw through a [CustomEmojiRenderer]
 * ([LocalCustomEmoji]) that follows the view model's. While a secret chat is open, the
 * window is secure ([SecureWindow]): no screenshots. A forum topic's conversation adds "Manage topic" to the top bar
 * ([rememberTopicActions], a view model of its own); a deleted topic leaves through [onBack].
 * Profiles (the title of a private or secret chat, a sender's avatar or name, a mention) open through
 * [onOpenProfile]; the title of a group or channel opens its info page through [onOpenChatInfo]; without them the
 * title opens nothing. The bar of the chat's scheduled messages opens their list through [onOpenScheduledMessages]
 * (without it there is no bar). A bubble's "12 comments" opens that thread's conversation through [onOpenThread], which
 * the app navigates with; the original of a post forwarded from a channel opens through [onOpenMessage] ([onOpenChat]
 * without it). With [focusComposer] (a chat opened from the list with a hardware keyboard) the composer's
 * text field takes the focus once it shows.
 */
@Suppress(
    "LongParameterList", // The chat and where in it, what it opens elsewhere, and its view models.
    // Wires the view models' state, effects and sheets in one place, the screen and its sheets in the provider of
    // the custom emoji they draw.
    "LongMethod",
)
@Composable
internal fun ConversationRoute(
    chatId: Long,
    onBack: (() -> Unit)?,
    onOpenMedia: (chatId: Long, messageId: Long) -> Unit,
    modifier: Modifier = Modifier,
    onOpenChat: (chatId: Long) -> Unit = {},
    messageId: Long? = null,
    topic: MessageTopic? = null,
    onOpenThread: (chatId: Long, topic: MessageTopic) -> Unit = { _, _ -> },
    onOpenProfile: ((userId: Long) -> Unit)? = null,
    onOpenChatInfo: ((chatId: Long) -> Unit)? = null,
    focusComposer: Boolean = false,
    onOpenScheduledMessages: ((chatId: Long) -> Unit)? = null,
    onOpenNextChat: ((chatId: Long) -> Unit)? = null,
    onOpenNextTopic: (chatId: Long, topicId: Int) -> Unit = { chat, topicId ->
        onOpenThread(chat, MessageTopic.Forum(topicId))
    },
    onOpenMessage: ((chatId: Long, messageId: Long) -> Unit)? = null,
    onOpenMiniApp: ((MiniAppRoute) -> Unit)? = null,
    viewModel: ChatViewModel =
        hiltViewModel<ChatViewModel, ChatViewModel.Factory>(key = "chat-$chatId-$topic") {
            it.create(chatId, messageId, topic)
        },
    locationViewModel: ShareLocationViewModel = hiltViewModel(key = "location-$chatId"),
    panelViewModel: EmojiPanelViewModel =
        hiltViewModel<EmojiPanelViewModel, EmojiPanelViewModel.Factory>(key = "emoji-panel-$chatId") {
            it.create(chatId)
        },
    connectionViewModel: ChatConnectionViewModel = hiltViewModel(),
    interactionsViewModel: MessageInteractionsViewModel = hiltViewModel(key = "interactions-$chatId-$topic"),
    sendKeysViewModel: SendKeysViewModel = hiltViewModel(),
    doubleTapViewModel: DoubleTapViewModel = hiltViewModel(),
    welcomeViewModel: WelcomePackViewModel =
        hiltViewModel<WelcomePackViewModel, WelcomePackViewModel.Factory>(key = "welcome-$chatId") {
            it.create(chatId)
        },
    suggestedPostsViewModel: SuggestedPostsViewModel =
        hiltViewModel<SuggestedPostsViewModel, SuggestedPostsViewModel.Factory>(key = "suggested-$chatId") {
            it.create(chatId)
        },
    birthdaysViewModel: BirthdaySuggestionsViewModel =
        hiltViewModel<BirthdaySuggestionsViewModel, BirthdaySuggestionsViewModel.Factory>(key = "birthdays-$chatId") {
            it.create(chatId)
        },
    actionBarViewModel: ChatActionBarViewModel =
        hiltViewModel<ChatActionBarViewModel, ChatActionBarViewModel.Factory>(key = "actionbar-$chatId") {
            it.create(chatId)
        },
    aiEditorViewModel: AiEditorViewModel =
        hiltViewModel<AiEditorViewModel, AiEditorViewModel.Factory>(key = "ai-editor-$chatId") {
            it.create(chatId)
        },
    bookmarkViewModel: BookmarkSheetViewModel =
        hiltViewModel<BookmarkSheetViewModel, BookmarkSheetViewModel.Factory>(key = "bookmark-$chatId") {
            it.create(chatId)
        },
    reminderViewModel: ReminderSheetViewModel =
        hiltViewModel<ReminderSheetViewModel, ReminderSheetViewModel.Factory>(key = "reminder-$chatId") {
            it.create(chatId)
        },
    keywordMatchViewModel: KeywordMatchViewModel =
        hiltViewModel<KeywordMatchViewModel, KeywordMatchViewModel.Factory>(key = "keyword-$chatId-$messageId") {
            it.create(chatId, messageId)
        },
    wallpaperViewModel: ChatWallpaperViewModel =
        hiltViewModel<ChatWallpaperViewModel, ChatWallpaperViewModel.Factory>(key = "wallpaper-$chatId") {
            it.create(chatId)
        },
    localNameViewModel: ChatLocalNameViewModel =
        hiltViewModel<ChatLocalNameViewModel, ChatLocalNameViewModel.Factory>(key = "local-name-$chatId") {
            it.create(chatId)
        },
    mutedWordsViewModel: ChatMutedWordsViewModel =
        hiltViewModel<ChatMutedWordsViewModel, ChatMutedWordsViewModel.Factory>(key = "muted-words-$chatId") {
            it.create(chatId)
        },
    listenViewModel: ListenViewModel =
        hiltViewModel<ListenViewModel, ListenViewModel.Factory>(key = "listen-$chatId") { it.create(chatId) },
    emojiPackViewModel: EmojiPackViewModel = hiltViewModel(key = "emoji-pack-$chatId"),
) {
    val conversation by viewModel.uiState.collectAsStateWithLifecycle()
    // The chat's name on this phone (REQUIREMENTS.md FR-X20) titles its own conversation; a topic or thread keeps its
    // header.
    val localName by localNameViewModel.name.collectAsStateWithLifecycle()
    // A group's messages with a muted word collapse into a line until tapped (REQUIREMENTS.md FR-X21).
    val mutedFilter by mutedWordsViewModel.filter.collectAsStateWithLifecycle()
    val mutedMessages = remember { MutedMessages() }
    // "Listen" in the message menu while Listen to messages is on (REQUIREMENTS.md FR-X26).
    val listens by listenViewModel.enabled.collectAsStateWithLifecycle()
    val state =
        remember(conversation, localName, topic, mutedFilter, listens) {
            mutedMessages.apply(conversation.withLocalName(localName, topic != null), mutedFilter).withListen(listens)
        }
    // A suggested post's answers and bookmarks go to view models of their own (docs/DESIGN_SYSTEM.md §6 "Suggested
    // posts", "Bookmarks"); "Bookmark" also puts the message's actions away.
    val sharedMedia = LocalSharedMediaShapes.current
    val onEvent: (ChatEvent) -> Unit =
        remember(
            viewModel,
            suggestedPostsViewModel,
            bookmarkViewModel,
            reminderViewModel,
            mutedWordsViewModel,
            listenViewModel,
            sharedMedia,
        ) {
            // A tap on a muted message's line goes to its own view model too (REQUIREMENTS.md FR-X21), and so does
            // "Listen", which puts the message's actions away (FR-X26).
            val listenRouting = listenViewModel.routing { viewModel.onEvent(ChatEvent.DismissMessageActions) }
            sharedMedia.readyingOpenedMedia(
                listenRouting(
                    mutedWordsViewModel.routing { event ->
                        when (event) {
                            is SuggestedPostEvent -> {
                                suggestedPostsViewModel.onEvent(event)
                            }

                            is BookmarkEvent -> {
                                viewModel.onEvent(ChatEvent.DismissMessageActions)
                                bookmarkViewModel.onEvent(event)
                            }

                            is ReminderEvent -> {
                                viewModel.onEvent(ChatEvent.DismissMessageActions)
                                reminderViewModel.onEvent(event)
                            }

                            else -> {
                                viewModel.onEvent(event)
                            }
                        }
                    },
                ),
            )
        }
    val sendKeys by sendKeysViewModel.sendKeys.collectAsStateWithLifecycle()
    val sendsSilently by sendKeysViewModel.sendsSilently.collectAsStateWithLifecycle()
    val showsUndoRedo by sendKeysViewModel.showsUndoRedo.collectAsStateWithLifecycle()
    val doubleTap by doubleTapViewModel.doubleTap.collectAsStateWithLifecycle()
    ChatStartedEffect(viewModel)
    OpenChatTraceEffect(chatId, shown = state.content !is ChatContent.Loading)
    SendMessageTraceEffect(state.content)
    val snackbarHostState = remember { SnackbarHostState() }
    val jumpState = rememberMessageJumpState()
    val composerFocus = rememberComposerFocusState(requestAtStart = focusComposer)
    val currentOnOpenMedia by rememberUpdatedState(onOpenMedia)
    val currentOnOpenChat by rememberUpdatedState(onOpenChat)
    val currentOnOpenProfile by rememberUpdatedState(onOpenProfile)
    val currentOnOpenThread by rememberUpdatedState(onOpenThread)
    val currentOnOpenNextChat by rememberUpdatedState(onOpenNextChat ?: onOpenChat)
    val currentOnOpenNextTopic by rememberUpdatedState(onOpenNextTopic)
    val currentOnOpenMessage by rememberUpdatedState(onOpenMessage)
    val launchers = rememberAttachLaunchers(viewModel::onEvent, snackbarHostState)
    val attach =
        rememberAttachInputs(
            launchers = launchers,
            onEvent = viewModel::onEvent,
            caption = viewModel.attachCaption,
            pollEditor = viewModel.pollEditor,
            checklistEditor = viewModel.checklistEditor,
            snackbarHostState = snackbarHostState,
            location = rememberLocationInputs(locationViewModel, snackbarHostState),
        )
    ChatEffects(
        effects = viewModel.effects,
        snackbarHostState = snackbarHostState,
        onOpenMedia = { currentOnOpenMedia(chatId, it) },
        onOpenChat = { currentOnOpenChat(it) },
        onOpenProfile = { currentOnOpenProfile?.invoke(it) },
        onOpenThread = { chat, thread -> currentOnOpenThread(chat, thread) },
        onOpenNextChat = { currentOnOpenNextChat(it) },
        onOpenNextTopic = { chat, topic -> currentOnOpenNextTopic(chat, topic) },
        onOpenMessage = { chat, message -> currentOnOpenMessage?.invoke(chat, message) ?: currentOnOpenChat(chat) },
        onOpenMiniApp = onOpenMiniApp,
        composerFocus = composerFocus,
        onEvent = viewModel::onEvent,
        onShareLocation = { attach.onPick(AttachOption.Location) },
        onOpenInteractions = interactionsViewModel::open,
        onLaunchCamera = launchers::takePhoto,
        onPickReplacement = launchers::replace,
    )
    BirthdayErrorsEffect(birthdaysViewModel.errors, snackbarHostState)
    BookmarkSheetHost(bookmarkViewModel, snackbarHostState)
    ReminderSheetHost(reminderViewModel, snackbarHostState)
    // Listen to posts: its player bar, a channel's "Listen to unread posts", its snackbars; it stops with the screen.
    ListenEffects(listenViewModel, snackbarHostState)
    val listenBar = rememberListenSlot(listenViewModel)
    val listenToUnread = rememberListenToUnread(listenViewModel)
    // A tapped custom emoji opens its pack while Settings allows it (REQUIREMENTS.md FR-X29).
    EmojiPackEffects(emojiPackViewModel, snackbarHostState)
    val emojiPackOpener = rememberEmojiPackOpener(emojiPackViewModel)
    // A forum topic's own actions (rename, close, pin, delete), from a view model of their own.
    val topicActions =
        (topic as? MessageTopic.Forum)?.let { forum ->
            rememberTopicActions(chatId, forum.topicId, snackbarHostState, onDeleted = { onBack?.invoke() })
        }
    // The bubbles, reactions and composer draw custom emoji as the view model loads them, without composing again.
    val customEmoji = rememberCustomEmojiRenderer(viewModel.customEmoji)
    val videoNoteSurface = remember(viewModel) { { surface: Surface? -> viewModel.videoNoteSurface = surface } }
    // The bubbles' reminder chips; a tap opens the reminder in the Remind me sheet.
    val reminderLabels = reminderViewModel.chips.collectAsStateWithLifecycle()
    val reminderChips =
        remember(reminderViewModel, reminderLabels) {
            ReminderChips(reminderLabels) { reminderViewModel.onEvent(ReminderEvent.Open(it)) }
        }
    // Where a keyword alert opened the chat: its matches, each step shown as a tapped reply quote's message.
    val keywordMatch =
        rememberKeywordMatchSlot(keywordMatchViewModel) { viewModel.onEvent(ChatEvent.OpenReply(it)) }
            .takeIf { topic == null }
    // The match the bar shows marks its word in its bubble.
    LaunchedEffect(keywordMatchViewModel, viewModel, topic) {
        if (topic != null) return@LaunchedEffect
        keywordMatchViewModel.bar
            .map { bar -> bar?.let { KeywordShown(it.messageId, it.word) } }
            .distinctUntilChanged()
            .collect { viewModel.onEvent(ChatEvent.KeywordMatchShown(it)) }
    }
    val conversationWallpaper by wallpaperViewModel.wallpaper.collectAsStateWithLifecycle()
    val shownWallpaper = conversationWallpaper.forTheme(isDarkTheme())
    // The first time a chat with someone else's photo wallpaper opens, its seed is found once and kept.
    PhotoSeedEffect(shownWallpaper.wallpaper, seedKnown = shownWallpaper.seed != null, wallpaperViewModel::keepSeed)
    CompositionLocalProvider(
        LocalKeywordMatchBar provides keywordMatch,
        LocalListenBar provides listenBar,
        LocalListenToUnread provides listenToUnread,
        LocalEmojiPackOpener provides emojiPackOpener,
        LocalCustomEmoji provides customEmoji,
        LocalSendKeys provides sendKeys,
        LocalSendsSilently provides sendsSilently,
        LocalShowsUndoRedo provides showsUndoRedo,
        LocalDoubleTapReaction provides doubleTap,
        LocalBirthdaySuggestions provides birthdaysViewModel,
        LocalReminderChips provides reminderChips,
        LocalVideoNoteSurface provides videoNoteSurface,
        LocalConversationWallpaper provides conversationWallpaper,
    ) {
        // What TDLib suggests about a chat someone new started; a topic's or thread's conversation has no bar.
        // The conversation in its wallpaper's colors (docs/adr/0041-chat-colors-from-the-wallpaper.md).
        // A secret chat's text fields never let the keyboard learn, whatever the setting (REQUIREMENTS.md FR-X7).
        IncognitoKeyboard(enabled = state.header?.secret != null) {
            WallpaperColorsTheme(shownWallpaper.seed) {
                ChatActionBarHost(actionBarViewModel, onEvent, snackbarHostState, shown = topic == null) {
                    AiEditorHost(aiEditorViewModel, viewModel.composerText, snackbarHostState) {
                        ChatScreen(
                            state = state,
                            onEvent = onEvent,
                            onBack = onBack,
                            modifier = modifier,
                            snackbarHostState = snackbarHostState,
                            jumpState = jumpState,
                            composerText = viewModel.composerText,
                            composerFocus = composerFocus,
                            attach = attach,
                            recording = viewModel.voiceRecording.collectAsStateWithLifecycle().value,
                            reportComment = viewModel.reportComment,
                            emojiPanel = panelViewModel.uiState.collectAsStateWithLifecycle().value,
                            onEmojiPanelEvent = panelViewModel::onEvent,
                            onOpenProfile = onOpenProfile,
                            onOpenChatInfo = onOpenChatInfo,
                            commandSuggestions = viewModel.commandSuggestions.collectAsStateWithLifecycle().value,
                            inlineResults = viewModel.inlineResults.collectAsStateWithLifecycle().value,
                            search = viewModel.searchState.collectAsStateWithLifecycle().value,
                            searchQuery = viewModel.searchQuery,
                            botReply = viewModel.botReply.collectAsStateWithLifecycle().value,
                            topicAction = topicActions?.button,
                            connection = connectionViewModel.status.collectAsStateWithLifecycle().value,
                            onOpenScheduledMessages = onOpenScheduledMessages?.let { open -> { open(chatId) } },
                            // A topic's or thread's conversation is not where a new member lands.
                            welcome =
                                welcomeViewModel.pack
                                    .collectAsStateWithLifecycle()
                                    .value
                                    .takeIf { topic == null },
                            onWelcomeEvent = welcomeViewModel::onEvent,
                            nextChannel = viewModel.nextChannel.collectAsStateWithLifecycle().value,
                            recordMode = viewModel.recordMode.collectAsStateWithLifecycle().value,
                            videoNotePreview = viewModel.videoNotePreview.collectAsStateWithLifecycle().value,
                        )
                    }
                }
            }
        }
        ChatSheets(viewModel)
        val suggestedPostDialog by suggestedPostsViewModel.dialog.collectAsStateWithLifecycle()
        suggestedPostDialog?.let {
            SuggestedPostAnswerDialog(it, suggestedPostsViewModel.comment, suggestedPostsViewModel::onEvent)
        }
        topicActions?.let { TopicManagementDialogs(it.management, it.onEvent) }
        MessageInteractionsHost(interactionsViewModel, onOpenProfile, onOpenChatInfo ?: onOpenChat)
    }
    // No screenshots, screen recordings or recent-apps thumbnails of a secret chat (REQUIREMENTS.md FR-E1).
    SecureWindow(secure = state.header?.secret != null)
}

/**
 * Handles [effects]: a snackbar for errors, for a file that cannot be played, for a replied or found message that is
 * gone, for a scheduled message's time ([scheduledTime]), for an action that is not allowed and for what is not there
 * yet, the newest replacing the one shown; a downloaded document opens in another app through [openFile] (the app's
 * `FileProvider`, [viewTdlibFile]) and a location in a maps app, or a snackbar says that no app can; a copied text goes
 * to the clipboard through [copyText], with a snackbar before Android 13, which confirms copies itself; a focus request
 * goes to [composerFocus]; media to open goes to [onOpenMedia], a profile to [onOpenProfile], a chat a mention named to
 * [onOpenChat], a message's thread to [onOpenThread], the next unread channel to [onOpenNextChat], the next unread
 * forum topic to [onOpenNextTopic] and a forwarded post's original to [onOpenMessage]; the camera app opens through
 * [onLaunchCamera], which asks for the camera permission first and says in a snackbar why no camera app opened; a bot's
 * keyboard button that asks for the location opens the "Location" sheet through [onShareLocation]. After forwarding a
 * snackbar says to how many chats, or to which one, with an action that opens it through [onOpenChat] if it is another
 * chat; or for how many it failed, and why. A link to open goes through [openUri] (the app's handler), a sponsored
 * message's through [openUriUnchanged], exactly as Telegram sent it, or a snackbar says that no app can; what came of
 * reporting one is a snackbar too. Selecting, reporting and saving messages ([SelectionEffect], [selectionNotice]) copy
 * several texts at once, thank for a report, and say how saving to Downloads went, with an action that opens the one
 * file saved; the storage permission that saving needs on Android 8–9 is asked for here, after a snackbar that explains
 * it where the system wants that, and its answer goes to [onEvent]. The voice recording's snackbars explain the
 * microphone permission with an action that asks for it (its answer goes to [onEvent] too), offer the app's settings
 * once it is refused, and say to hold the button or that recording failed. A message's link goes to the clipboard
 * through [copyText] too ("Link copied" before Android 13); the picker of the media that replaces the edited message's
 * opens through [onPickReplacement], or a snackbar says that no app can. The sheet of who saw a group message and who
 * reacted to it opens through [onOpenInteractions]. A message that failed to send while the screen is shown gets a
 * `Reject` haptic on Android 14 and later (`docs/DESIGN_SYSTEM.md` §5), and a quiz's answer once Telegram took it a
 * `Confirm` (right) or `Reject` (wrong).
 */
@Suppress(
    // One branch per effect, all in one place: the compiler sees none is missed.
    "CyclomaticComplexMethod",
    "LongMethod",
)
@Composable
internal fun ChatEffects(
    effects: Flow<ChatEffect>,
    snackbarHostState: SnackbarHostState,
    onOpenMedia: (messageId: Long) -> Unit,
    onOpenChat: (chatId: Long) -> Unit = {},
    onOpenProfile: (userId: Long) -> Unit = {},
    onOpenThread: (chatId: Long, topic: MessageTopic) -> Unit = { _, _ -> },
    onOpenNextChat: (chatId: Long) -> Unit = onOpenChat,
    onOpenNextTopic: (chatId: Long, topicId: Int) -> Unit = { chatId, topicId ->
        onOpenThread(chatId, MessageTopic.Forum(topicId))
    },
    onOpenMessage: (chatId: Long, messageId: Long) -> Unit = { chatId, _ -> onOpenChat(chatId) },
    onOpenMiniApp: ((MiniAppRoute) -> Unit)? = null,
    openFile: Context.(path: String, mimeType: String?, chooserTitle: String) -> ExternalFileResult =
        Context::viewTdlibFile,
    copyText: Context.(text: String) -> Unit = Context::copyPlainText,
    composerFocus: ComposerFocusState = rememberComposerFocusState(),
    onLaunchCamera: (path: String) -> Unit = {},
    openUri: (uri: String) -> Boolean = rememberUriOpener(),
    openUriUnchanged: (uri: String) -> Boolean = rememberUriOpener(unchanged = true),
    onEvent: (ChatEvent) -> Unit = {},
    onShareLocation: () -> Unit = {},
    onPickReplacement: (ReplaceMedia) -> Boolean = { false },
    onOpenInteractions: (MessageInteractionsRequest) -> Unit = {},
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val showErrorDetails = isDebuggable()
    val noticeActions = rememberNoticeActions(onOpenChat, NoticeFiles(openFile, copyText), showErrorDetails, onEvent)
    val haptics = LocalHapticFeedback.current
    val openPollStatistics by rememberUpdatedState(LocalPollStatisticsLauncher.current)
    val openPinnedMessages by rememberUpdatedState(LocalPinnedMessagesLauncher.current)
    val openMiniApp by rememberUpdatedState(onOpenMiniApp)
    val openMiniAppSettings by rememberUpdatedState(LocalMiniAppSettingsLauncher.current)
    LaunchedEffect(effects) {
        var snackbar: Job? = null
        effects.collect { effect ->
            val message =
                when (effect) {
                    is ChatEffect.ShowError, is TranslationEffect -> {
                        failureNotice(resources, effect, showErrorDetails)
                    }

                    is ChatEffect.OpenFile -> {
                        context.openedFileNotice(effect, resources, openFile)
                    }

                    ChatEffect.PlaybackFailed, ChatEffect.MessageUnavailable, ChatEffect.ActionUnavailable,
                    ChatEffect.JoinRequestSent, ChatEffect.JoinRefused, ChatEffect.PinnedHidden,
                    ChatEffect.MiniAppsUnsupported, ChatEffect.MiniAppsOff, ChatEffect.GamesUnsupported,
                    ChatEffect.NoMessagesForDay,
                    ChatEffect.PollPhotoOnly, ChatEffect.ForwardSourceHidden, is ChatEffect.SponsoredNotice,
                    is VoiceEffect, is VideoNoteEffect,
                    -> {
                        resources.getString(effect.noticeText())
                    }

                    is ChatEffect.OpenLocation -> {
                        context.openMap(effect, resources)
                    }

                    is ChatEffect.AddToCalendar -> {
                        context.addToCalendar(effect.unixTime, resources)
                    }

                    is ChatEffect.MessageScheduled -> {
                        resources.getString(R.string.composer_scheduled, context.scheduledTime(effect.at))
                    }

                    is ChatEffect.CopyText -> {
                        context.copyText(effect.text)
                        copiedNotice(resources)
                    }

                    is ChatEffect.OpenPinnedMessages -> {
                        openPinnedMessages?.invoke(effect.route)
                        ""
                    }

                    is ChatEffect.OpenPollStatistics -> {
                        openPollStatistics?.invoke(effect.chatId, effect.messageId)
                        ""
                    }

                    // Where the app has no Mini App screen to open (a preview), as while they are off.
                    is ChatEffect.OpenMiniApp -> {
                        openMiniApp?.invoke(effect.route)?.let { "" }
                            ?: resources.getString(R.string.bot_mini_apps_unsupported)
                    }

                    is ChatEffect.MiniAppRestricted -> {
                        effect.reason
                    }

                    is ChatEffect.OpenProfile, is ChatEffect.OpenChat, is ChatEffect.OpenThread -> {
                        openNamed(effect, onOpenProfile, onOpenChat, onOpenThread)
                    }

                    is ChatEffect.OpenNextChannel -> {
                        val topicId = effect.topicId
                        if (topicId != null) onOpenNextTopic(effect.chatId, topicId) else onOpenNextChat(effect.chatId)
                        ""
                    }

                    is ChatEffect.OpenMessage -> {
                        onOpenMessage(effect.chatId, effect.messageId)
                        ""
                    }

                    ChatEffect.RecordVoiceNow -> {
                        onEvent(voiceStartOrAsk(context))
                        ""
                    }

                    is ChatEffect.OpenMedia, ChatEffect.FocusComposer, is ChatEffect.LaunchCamera,
                    is BotKeyboardEffect,
                    -> {
                        handOver(effect, onOpenMedia, composerFocus, onLaunchCamera, onShareLocation)
                        ""
                    }

                    is ChatEffect.OpenUrl -> {
                        val opener = if (effect.sponsored) openUriUnchanged else openUri
                        if (opener(effect.url)) "" else resources.getString(UiR.string.sponsored_no_app)
                    }

                    is ChatEffect.Forwarded, is ChatEffect.ForwardFailed, is SelectionEffect, is BotButtonEffect -> {
                        noticeActions.noticeOf(effect)
                    }

                    ChatEffect.SendFailed -> {
                        haptics.rejectSend()
                    }

                    is ReplyEffect -> {
                        context.replyNotice(effect, resources, copyText, onPickReplacement)
                    }

                    is ChatEffect.OpenInteractions -> {
                        onOpenInteractions(effect.request)
                        ""
                    }

                    is PollEffect.QuizAnswered -> {
                        haptics.quizAnswered(effect.correct)
                    }

                    is TranscriptionEffect -> {
                        context.transcriptionNotice(effect, resources)
                    }
                }
            if (message.isNotEmpty()) {
                // Cancelling showSnackbar dismisses its snackbar.
                snackbar?.cancel()
                snackbar =
                    launch {
                        snackbarHostState.showNotice(
                            message = message,
                            effect = effect,
                            resources = resources,
                            openMiniAppSettings = openMiniAppSettings,
                            onAction = noticeActions::onAction,
                        )
                    }
            }
        }
    }
}

/**
 * Hands [effect] to the screen: media to the viewer through [onOpenMedia], the focus to the composer through
 * [composerFocus], a photo to take to the camera app through [onLaunchCamera] (which says in a snackbar why the camera
 * app did not open), a bot's request for the location to the "Location" sheet through [onShareLocation], which asks
 * the user first.
 */
private fun handOver(
    effect: ChatEffect,
    onOpenMedia: (messageId: Long) -> Unit,
    composerFocus: ComposerFocusState,
    onLaunchCamera: (path: String) -> Unit,
    onShareLocation: () -> Unit = {},
) {
    when (effect) {
        BotKeyboardEffect.ShareLocation -> {
            onShareLocation()
        }

        is ChatEffect.OpenMedia -> {
            // The viewer ends the section once it has drawn the media's page (docs/PERFORMANCE.md §9).
            MediaViewerTrace.beginOpen()
            onOpenMedia(effect.messageId)
        }

        ChatEffect.FocusComposer -> {
            composerFocus.request()
        }

        is ChatEffect.LaunchCamera -> {
            onLaunchCamera(effect.path)
        }

        else -> {}
    }
}

/**
 * Opens the downloaded document of [effect] in another app through [openFile], with the chooser's title; the snackbar
 * when no app takes it or the file is gone, else nothing.
 */
internal fun Context.openedFileNotice(
    effect: ChatEffect.OpenFile,
    resources: Resources,
    openFile: Context.(path: String, mimeType: String?, chooserTitle: String) -> ExternalFileResult,
): String {
    val chooserTitle = resources.getString(R.string.content_open_with)
    return when (openFile(effect.path, effect.mimeType, chooserTitle)) {
        ExternalFileResult.Started -> ""
        ExternalFileResult.NoApp -> resources.getString(R.string.content_no_app_for_file)
        ExternalFileResult.Unavailable -> resources.getString(R.string.content_file_unavailable)
    }
}

/** The snackbar after reporting a sponsored message. */
private val SponsoredReportNotice.text: Int
    get() =
        when (this) {
            SponsoredReportNotice.Reported -> UiR.string.sponsored_reported
            SponsoredReportNotice.AdsHidden -> UiR.string.sponsored_ads_hidden
            SponsoredReportNotice.PremiumRequired -> UiR.string.sponsored_premium_required
            SponsoredReportNotice.ReportFailed -> UiR.string.sponsored_report_failed
        }

/** The text of a snackbar that only tells something. */
private fun ChatEffect.noticeText(): Int =
    when (this) {
        ChatEffect.PlaybackFailed -> R.string.content_playback_failed
        ChatEffect.ActionUnavailable -> R.string.message_action_unavailable
        ChatEffect.JoinRequestSent -> R.string.composer_join_request_sent
        ChatEffect.JoinRefused -> R.string.composer_join_refused
        ChatEffect.PinnedHidden -> R.string.pinned_hidden
        ChatEffect.MiniAppsUnsupported -> R.string.bot_mini_apps_unsupported
        ChatEffect.MiniAppsOff -> R.string.bot_mini_apps_off
        ChatEffect.GamesUnsupported -> R.string.inline_games_unsupported
        ChatEffect.NoMessagesForDay -> R.string.search_no_messages_for_day
        ChatEffect.PollPhotoOnly -> R.string.poll_photo_only
        ChatEffect.ForwardSourceHidden -> R.string.chat_forward_source_hidden
        is ChatEffect.SponsoredNotice -> notice.text
        is VoiceEffect -> voiceNoticeText(this)
        VideoNoteEffect.RecordingFailed -> R.string.video_note_recording_failed
        VideoNoteEffect.FlipFailed -> R.string.video_note_flip_failed
        else -> R.string.chat_message_unavailable
    }

/**
 * When a message scheduled for [epochSeconds] goes out, in the device's time zone, language and 12- or 24-hour clock:
 * "Oct 19, 9:41 AM", with the year when it is not this year's.
 */
internal fun Context.scheduledTime(
    epochSeconds: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): String {
    val locale = resources.configuration.locales[0]
    val time = Instant.ofEpochSecond(epochSeconds).atZone(zone)
    val date = if (time.year == ZonedDateTime.now(zone).year) "MMMd" else "yMMMd"
    val clock = if (DateFormat.is24HourFormat(this)) "Hm" else "hm"
    val pattern = DateFormat.getBestDateTimePattern(locale, date + clock)
    return DateTimeFormatter.ofPattern(pattern, locale).format(time)
}

/** Puts [text] on the clipboard as plain text, labelled for the system's clipboard preview. */
internal fun Context.copyPlainText(text: String) {
    val clipboard = getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(getString(R.string.message_copy_label), text))
}

/**
 * Opens [location] in a maps app with a `geo:` link; the snackbar's text if no app on the device handles one, else
 * nothing.
 */
private fun Context.openMap(
    location: ChatEffect.OpenLocation,
    resources: Resources,
): String =
    try {
        startActivity(Intent(Intent.ACTION_VIEW, geoUri(location).toUri()))
        ""
    } catch (_: ActivityNotFoundException) {
        resources.getString(R.string.content_no_maps_app)
    }

/**
 * `geo:lat,long?q=lat,long(label)`, which maps apps show as a pin named [ChatEffect.OpenLocation.label]; coordinates
 * with a dot whatever the language.
 */
internal fun geoUri(location: ChatEffect.OpenLocation): String {
    val point = String.format(Locale.ROOT, "%.6f,%.6f", location.latitude, location.longitude)
    val label = location.label?.let { "(${uriEncoded(it)})" }.orEmpty()
    return "geo:$point?q=$point$label"
}

/** [text] percent-encoded for a URI. `URLEncoder` writes spaces as "+", which maps apps would show as such. */
private fun uriEncoded(text: String): String = URLEncoder.encode(text, Charsets.UTF_8.name()).replace("+", "%20")
