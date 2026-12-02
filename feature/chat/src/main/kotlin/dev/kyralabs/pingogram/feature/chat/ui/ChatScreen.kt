package dev.kyralabs.pingogram.feature.chat.ui

import androidx.annotation.StringRes
import androidx.camera.core.SurfaceRequest
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.IntState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import dev.kyralabs.pingogram.core.common.result.DomainError
import dev.kyralabs.pingogram.core.domain.model.ConnectionStatus
import dev.kyralabs.pingogram.core.domain.model.SendOptions
import dev.kyralabs.pingogram.core.ui.component.ContentSheet
import dev.kyralabs.pingogram.core.ui.component.DelayedLoadingIndicator
import dev.kyralabs.pingogram.core.ui.component.VoiceChatBarSlot
import dev.kyralabs.pingogram.core.ui.component.rememberScrollingListState
import dev.kyralabs.pingogram.core.ui.component.rememberSelectionBack
import dev.kyralabs.pingogram.core.ui.preview.PingogramPreview
import dev.kyralabs.pingogram.core.ui.preview.PingogramPreviews
import dev.kyralabs.pingogram.core.ui.preview.PingogramVariantPreviews
import dev.kyralabs.pingogram.core.ui.text.errorText
import dev.kyralabs.pingogram.core.ui.text.resolve
import dev.kyralabs.pingogram.core.ui.theme.chatStyle
import dev.kyralabs.pingogram.core.ui.theme.sizes
import dev.kyralabs.pingogram.core.ui.theme.spacing
import dev.kyralabs.pingogram.core.ui.transition.sharedMediaViewport
import dev.kyralabs.pingogram.feature.chat.R
import dev.kyralabs.pingogram.feature.chat.ui.attach.AttachInputs
import dev.kyralabs.pingogram.feature.chat.ui.attach.AttachOption
import dev.kyralabs.pingogram.feature.chat.ui.attach.AttachSheets
import dev.kyralabs.pingogram.feature.chat.ui.birthday.BirthdaySuggestionRow
import dev.kyralabs.pingogram.feature.chat.ui.bot.BotIntroArea
import dev.kyralabs.pingogram.feature.chat.ui.bot.CommandSuggestions
import dev.kyralabs.pingogram.feature.chat.ui.bots.BotReplyUiState
import dev.kyralabs.pingogram.feature.chat.ui.bots.keyboardPresses
import dev.kyralabs.pingogram.feature.chat.ui.composer.BotInput
import dev.kyralabs.pingogram.feature.chat.ui.composer.ChatBottomBar
import dev.kyralabs.pingogram.feature.chat.ui.composer.ComposerBar
import dev.kyralabs.pingogram.feature.chat.ui.composer.ComposerFocusState
import dev.kyralabs.pingogram.feature.chat.ui.composer.ComposerText
import dev.kyralabs.pingogram.feature.chat.ui.composer.ComposerUiState
import dev.kyralabs.pingogram.feature.chat.ui.composer.rememberComposerFocusState
import dev.kyralabs.pingogram.feature.chat.ui.composer.withoutCameraUnless
import dev.kyralabs.pingogram.feature.chat.ui.content.Playback
import dev.kyralabs.pingogram.feature.chat.ui.content.PreviewImages
import dev.kyralabs.pingogram.feature.chat.ui.content.downloadableFileId
import dev.kyralabs.pingogram.feature.chat.ui.content.isBare
import dev.kyralabs.pingogram.feature.chat.ui.content.isEdgeToEdge
import dev.kyralabs.pingogram.feature.chat.ui.gif.LocalChatGifs
import dev.kyralabs.pingogram.feature.chat.ui.gif.rememberChatGifs
import dev.kyralabs.pingogram.feature.chat.ui.inline.InlineBotInput
import dev.kyralabs.pingogram.feature.chat.ui.inline.InlineBotUiState
import dev.kyralabs.pingogram.feature.chat.ui.keyword.ConversationCards
import dev.kyralabs.pingogram.feature.chat.ui.muted.MutedMessageRow
import dev.kyralabs.pingogram.feature.chat.ui.panel.EmojiPanelEvent
import dev.kyralabs.pingogram.feature.chat.ui.panel.EmojiPanelUiState
import dev.kyralabs.pingogram.feature.chat.ui.pinned.PinnedBarSlot
import dev.kyralabs.pingogram.feature.chat.ui.preview.ChatPreviewStates
import dev.kyralabs.pingogram.feature.chat.ui.saved.ConversationTabsSlot
import dev.kyralabs.pingogram.feature.chat.ui.saved.LocalConversationTabs
import dev.kyralabs.pingogram.feature.chat.ui.scheduled.ScheduledBarSlot
import dev.kyralabs.pingogram.feature.chat.ui.search.ChatSearchUiState
import dev.kyralabs.pingogram.feature.chat.ui.search.SearchBottomBarSlot
import dev.kyralabs.pingogram.feature.chat.ui.search.SearchTopBarSlot
import dev.kyralabs.pingogram.feature.chat.ui.search.rememberSearchBack
import dev.kyralabs.pingogram.feature.chat.ui.secret.SecretChatIntro
import dev.kyralabs.pingogram.feature.chat.ui.translation.TranslateBarSlot
import dev.kyralabs.pingogram.feature.chat.ui.videonote.RoundVideoPreview
import dev.kyralabs.pingogram.feature.chat.ui.videonote.VideoNotePermissionSheet
import dev.kyralabs.pingogram.feature.chat.ui.voice.RecordModeUiState
import dev.kyralabs.pingogram.feature.chat.ui.voice.VoiceRecordingUiState
import dev.kyralabs.pingogram.feature.chat.ui.voice.voiceEvents
import dev.kyralabs.pingogram.feature.chat.ui.wallpaper.ConversationBackdropBox
import dev.kyralabs.pingogram.feature.chat.ui.wallpaper.ConversationBarSlot
import dev.kyralabs.pingogram.feature.chat.ui.wallpaper.ConversationSheet
import dev.kyralabs.pingogram.feature.chat.ui.wallpaper.ConversationWallpaperLayer
import dev.kyralabs.pingogram.feature.chat.ui.welcome.WelcomePackEvent
import dev.kyralabs.pingogram.feature.chat.ui.welcome.WelcomePackSlot
import dev.kyralabs.pingogram.feature.chat.ui.welcome.WelcomePackUi
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableList

/**
 * The conversation (`REQUIREMENTS.md` FR-C1–C3, FR-C5, FR-C8; `docs/DESIGN_SYSTEM.md` §5–6): the [ChatTopBar] on
 * `surfaceContainer` over the messages, newest at the bottom, on a rounded `surface` sheet ([ContentSheet]) that they
 * scroll in, and the composer below them ([ChatBottomBar]), above the keyboard and the system bars.
 *
 * - **List**: a reverse-layout `LazyColumn` with a key and a content type per entry, each animating to its place on
 *   the motion scheme's springs, so a new message comes in from the bottom. It reports whether the oldest or the
 *   newest loaded message is within [LOAD_MORE_THRESHOLD] entries ([ChatEvent.NearOldestChanged],
 *   [ChatEvent.NearNewestChanged]) and which messages it shows ([ChatEvent.MessagesVisible]), with the state of older
 *   pages above the oldest message and of newer ones below the newest. It goes where the content's [ListAnchor] says,
 *   once per anchor ([FollowListAnchor]): the unread divider near the top, a message in the middle, or the newest
 *   message; a rotation or process death keeps the position.
 * - **Date pill**: while the list scrolls, the date of the topmost message floats at the top, fading in and out on the
 *   motion scheme's effects springs, read in the draw phase.
 * - **Jump to bottom**: a small FAB, with the unread count as badge, springs in once the newest message is out of
 *   view, or not loaded, and scrolls back to it; when the loaded messages do not reach it, it asks for the newest ones
 *   ([ChatEvent.ShowNewest]), which come with their anchor.
 * - **Jump to a message** ([jumpState]): a tapped quote's message, or the message the conversation was opened at,
 *   comes as an anchor: the list centres it and highlights it.
 * - **States**: a loading indicator once loading takes a moment ([DelayedLoadingIndicator]; messages from TDLib's
 *   local database come sooner), an empty state, an error with retry, and a chat that does not exist. A secret chat
 *   shows what it is ([SecretChatIntro]) in place of the empty state, and above its oldest message once the list
 *   reaches it.
 * - **Composer** ([composerText], the view model's): where the user can write, whatever the messages' state; sending a
 *   message now scrolls to the newest one, where it shows (asking for it when the loaded messages do not reach it).
 *   Where they cannot, a label says why; in a channel they only
 *   read, there is nothing. Its reply or edit bar shows its message in the list when tapped, as a reply quote does;
 *   [composerFocus] gives its text field the focus when the user starts a reply or an edit. Its microphone records
 *   voice messages ([recording], the view model's, kept apart from [state]); one sent scrolls to the newest message
 *   too. Its emoji button opens the emoji and sticker panel ([emojiPanel], from its own view model, which gets
 *   [onEmojiPanelEvent]) in the keyboard's place; a sticker tapped there is sent and scrolls to the newest message.
 * - **Message actions**: a long press on a bubble lifts it with its actions in a floating menu over the blurred
 *   conversation ([MessageActionsMenu], [lift]); screen readers and short windows get them in a sheet
 *   ([MessageActionsBottomSheet]). Deleting asks first ([DeleteMessagesAlert]); tapping a bubble's reaction chip
 *   toggles the user's reaction; swiping a bubble toward the end replies to it ([swipeToReply]).
 * - **Attach menu**: the composer's attach button opens it, with what [attach] gives; picked photos, videos and
 *   files show in their preview, a new poll in its form ([AttachSheets]). Sending them now scrolls to the newest
 *   message, as sending a text does. Bubbles being sent show their uploads ([ChatUiState.transfers]).
 * - **Selection mode** ([ChatUiState.selection]): the top bar shows how many messages are selected with a close
 *   button, the bubbles a check, and the selection toolbar ([SelectionBottomBar]) takes the composer's place, which
 *   leaves with the keyboard. Back (predictive, the toolbar following the gesture) and the close button leave it.
 * - **Report** of messages: its sheet ([ReportMessagesSheet]) with the reasons Telegram asks for, and the comment
 *   ([reportComment]).
 * - **Pinned messages** (`REQUIREMENTS.md` FR-C9): their bar sits at the top of the sheet, above the messages
 *   ([PinnedBarSlot]); a tap shows its message in the list and moves on to the next older one, and its list button
 *   opens the page of them all (`PinnedMessagesRoute`, through the route's `LocalPinnedMessagesLauncher`).
 * - **Translation** (`REQUIREMENTS.md` FR-C3): where Telegram suggests translating the chat, the translate bar sits
 *   below the pinned messages bar ([TranslateBarSlot]); translated bubbles show the translation with its label in the
 *   meta, and "Translate" or "Show original" are among a message's actions.
 * - **Bots** (`REQUIREMENTS.md` FR-C5): the composer's bot button opens their commands or menu
 *   ([BotEvent.OpenMenu]), the commands that a command being typed starts show above the composer
 *   ([commandSuggestions], the view model's, kept apart from [state]), and a bot's empty chat shows what it does
 *   ([BotIntroArea]) with "Start" in the composer's place. While the field holds an inline query ("@gif cats"), the
 *   bot's results show above the composer ([inlineResults], the view model's, kept apart from [state]); sending one
 *   scrolls to the newest message. A bot's keyboard ([botReply], the view model's too) shows in the system keyboard's
 *   place, with a toggle in the composer's pill, and gives way to the inline results.
 * - **Scheduled messages** (`REQUIREMENTS.md` FR-C5): where the chat holds messages the user scheduled, "3 scheduled
 *   messages" sits below those bars ([ScheduledBarSlot]), and a tap opens their list through [onOpenScheduledMessages];
 *   without it (a screen without the list) the bar is left out.
 * - **Search in the chat** (`REQUIREMENTS.md` §5.9, [search], the view model's, kept apart from [state]): the top
 *   bar's search button opens it; the search field ([searchQuery]) takes the top bar's place and the search's bar the
 *   composer's ([SearchTopBarSlot], [SearchBottomBarSlot]), with the result shown in the list as a tapped quote's
 *   message, its words marked. Back (predictive, the bar following the gesture) and the field's back button close it.
 * - **Keyboard and mouse** (`docs/DESIGN_SYSTEM.md` §9): a bubble takes the keyboard's focus with its focus ring, and
 *   Enter, the Menu key, Shift+F10 or a right click open its actions in the floating menu, which Esc closes; Ctrl+F
 *   opens the search, and Esc leaves selection mode or the search ([conversationKeys]).
 * - **Sponsored messages** of channels and bots (`REQUIREMENTS.md` §2) are cards among the messages
 *   ([SponsoredMessageCard]); one goes to TDLib as viewed once it is wholly on screen ([ReportSponsoredViews]), and
 *   its info button opens "About this ad" ([SponsoredMessageSheet]).
 *
 * - **Connection** (audit A11): while TDLib is not connected ([connection], the app's, not the view model's), the top
 *   bar says "Connecting…" and the like in place of the chat's status, and screen readers hear it change.
 *
 * [onBack] is the top bar's back button; null hides it, beside the chat list on expanded windows. [onOpenProfile],
 * where the app has profiles, is what the title of a private chat opens, [onOpenChatInfo] what that of a group or
 * channel opens; tapped mentions, senders' avatars and names
 * go to the view model ([ChatEvent.OpenMention], [ChatEvent.OpenProfile]). A forum topic's conversation adds
 * [topicAction] ("Manage topic") to the top bar, after search.
 */
@Composable
internal fun ChatScreen(
    state: ChatUiState,
    onEvent: (ChatEvent) -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberScrollingListState(),
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    jumpState: MessageJumpState = rememberMessageJumpState(),
    composerText: ComposerText = remember { ComposerText() },
    composerFocus: ComposerFocusState = rememberComposerFocusState(),
    attach: AttachInputs = remember { AttachInputs() },
    recording: VoiceRecordingUiState? = null,
    reportComment: TextFieldState = remember { TextFieldState() },
    emojiPanel: EmojiPanelUiState = EmojiPanelUiState(),
    onEmojiPanelEvent: (EmojiPanelEvent) -> Unit = {},
    lift: MessageLiftState = rememberMessageLiftState(),
    onOpenProfile: ((userId: Long) -> Unit)? = null,
    onOpenChatInfo: ((chatId: Long) -> Unit)? = null,
    commandSuggestions: CommandSuggestions? = null,
    inlineResults: InlineBotUiState? = null,
    search: ChatSearchUiState? = null,
    searchQuery: TextFieldState = remember { TextFieldState() },
    botReply: BotReplyUiState = BotReplyUiState(),
    topicAction: (@Composable () -> Unit)? = null,
    connection: ConnectionStatus = ConnectionStatus.Ready,
    onOpenScheduledMessages: (() -> Unit)? = null,
    welcome: WelcomePackUi? = null,
    onWelcomeEvent: (WelcomePackEvent) -> Unit = {},
    nextChannel: NextChannel? = null,
    recordMode: RecordModeUiState = RecordModeUiState(),
    videoNotePreview: SurfaceRequest? = null,
) {
    val content = state.content
    val selectionBack = rememberSelectionBack(enabled = state.selection != null) { onEvent(SelectionEvent.Clear) }
    LeaveComposerWhileSelecting(selecting = state.selection != null)
    val showJump by remember(listState) { derivedStateOf { listState.canScrollBackward } }
    val scrollToNewest = rememberJumpToNewest(listState, content, onEvent)
    var attachMenuOpen by rememberSaveable { mutableStateOf(false) }
    val scrollToSent = scrollingToSent(content, scrollToNewest)
    val bubbleResources = rememberChatBubbleResources(state, jumpState, lift, onEvent)
    val lifted = liftedBubble(state, lift)
    Box(modifier.conversationKeys(state, searching = search != null, onEvent)) {
        PausedUnderMenu(lift) {
            ChatScaffold(
                state = state,
                onEvent = onEvent,
                onBack = onBack,
                listState = listState,
                snackbarHostState = snackbarHostState,
                bubbleResources = bubbleResources,
                onOpenProfile = onOpenProfile,
                onOpenChatInfo = onOpenChatInfo,
                search = search,
                searchQuery = searchQuery,
                topicAction = topicAction,
                connection = connection,
                // A read channel's next unread one, outside selection mode and search.
                nextChannel = nextChannel.takeIf { state.selection == null && search == null },
                bottomBar = {
                    ChatScreenBottomBar(
                        state = state,
                        search = search,
                        recording = recording,
                        recordMode = recordMode,
                        composerText = composerText,
                        composerFocus = composerFocus,
                        selectionBack = { selectionBack.value },
                        onEvent = onEvent,
                        onSent = scrollToSent,
                        emojiPanel = emojiPanel,
                        onEmojiPanelEvent = onEmojiPanelEvent,
                        commandSuggestions = commandSuggestions,
                        inlineResults = inlineResults,
                        botReply = botReply,
                        hasCamera = attach.hasCamera,
                    ) { option -> if (option == null) attachMenuOpen = true else attach.onPick(option) }
                },
                onOpenScheduledMessages = onOpenScheduledMessages,
                welcome = welcome,
                onWelcomeEvent = onWelcomeEvent,
                jumpButton = { JumpButtonSlot(content, showJump, state, scrollToNewest, onEvent) },
                modifier = Modifier.fillMaxSize().blurBehindMenu(lift, MaterialTheme.sizes.messageMenuBlur),
                // Over the messages, above the composer, while a video message records.
                overlay = { RoundVideoPreview(recording, videoNotePreview) },
            )
        }
        if (lifted != null) LiftedMessageMenu(state, lifted, lift, bubbleResources, onEvent)
    }
    ChatSheets(state, onEvent, reportComment, actionsInSheet = lifted == null)
    recordMode.rationale?.let { VideoNotePermissionSheet(it, onEvent) }
    AttachSheets(state, attach, attachMenuOpen, onCloseMenu = { attachMenuOpen = false }, onEvent, scrollToSent)
}

/**
 * The screen's [Scaffold]: the top bar (with the selection's count), the [bottomBar], the [jumpButton] and the
 * snackbars around the messages on their sheet; [modifier] blurs it all behind the floating message menu. Over a
 * Telegram wallpaper ([ConversationBackdropBox]) the wallpaper fills it, blurred behind the top bar.
 */
@Suppress("LongParameterList") // The state, back, list, snackbars, what the bubbles share, search, connection, slots.
@Composable
private fun ChatScaffold(
    state: ChatUiState,
    onEvent: (ChatEvent) -> Unit,
    onBack: (() -> Unit)?,
    listState: LazyListState,
    snackbarHostState: SnackbarHostState,
    bubbleResources: BubbleResources,
    onOpenProfile: ((userId: Long) -> Unit)?,
    onOpenChatInfo: ((chatId: Long) -> Unit)?,
    search: ChatSearchUiState?,
    searchQuery: TextFieldState,
    topicAction: (@Composable () -> Unit)?,
    connection: ConnectionStatus,
    nextChannel: NextChannel?,
    bottomBar: @Composable () -> Unit,
    jumpButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    onOpenScheduledMessages: (() -> Unit)? = null,
    welcome: WelcomePackUi? = null,
    onWelcomeEvent: (WelcomePackEvent) -> Unit = {},
    overlay: @Composable () -> Unit = {},
) {
    val selection = state.selection
    // Over a Telegram wallpaper (docs/DESIGN_SYSTEM.md §13.5) the wallpaper fills the window, blurred behind the top
    // bar, which takes the scheme of its brightness, and the sheet and the composer let it show through.
    ConversationBackdropBox(modifier) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            topBar = {
                ConversationBarSlot { barColor ->
                    Column {
                        SearchTopBarSlot(
                            searching = search != null && selection == null,
                            query = searchQuery,
                            height = titleHeight(),
                            onClose = { onEvent(ChatSearchEvent.Close) },
                        ) {
                            ChatTopBar(
                                header = state.header,
                                onBack = onBack,
                                selectedCount = selection?.messageIds?.size,
                                onClearSelection = { onEvent(SelectionEvent.Clear) },
                                onOpenProfile = onOpenProfile,
                                onSecretChatEvent = onEvent,
                                onOpenChatInfo = onOpenChatInfo,
                                onSearch = { onEvent(ChatSearchEvent.Open) },
                                topicAction = topicAction,
                                connection = connection,
                                onSetMuted = { onEvent(ChatEvent.SetMuted(it)) },
                                containerColor = barColor,
                            )
                        }
                        // Saved Messages' and a forum's tabs, below its top bar as the folder tabs below the chat
                        // list's; they grow in once loaded instead of pushing the conversation down at once.
                        ConversationTabsSlot(LocalConversationTabs.current)
                    }
                }
            },
            bottomBar = bottomBar,
            // The sheet paints the top bar's container around itself (ContentSheet), so nothing lies under it; the
            // content keeps the color it had on that container. Over a wallpaper, the sheet and its surround are clear.
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onSurface,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = jumpButton,
        ) { innerPadding ->
            // The messages' sheet on the conversation's wallpaper, which shows blurred around it over a Telegram one.
            ConversationSheet(innerPadding, Modifier.consumeWindowInsets(innerPadding)) { contentPadding ->
                Column(Modifier.fillMaxSize()) {
                    MessagesArea(state, onEvent, listState, bubbleResources, contentPadding, nextChannel, overlay) {
                        // What TDLib suggests about a chat someone new started, then a keyword alert's matches (board
                        // 30).
                        ConversationCards(contentPadding)
                        // The chat's voice chat, joined on feature:calls' screen (ADR 0023).
                        state.header?.let { VoiceChatBarSlot(it.chatId, contentPadding) }
                        PinnedBarSlot(state.pinnedBar, onEvent, contentPadding)
                        TranslateBarSlot(state.translateBar, onEvent, contentPadding)
                        ScheduledBarSlot(state.scheduledBar, onOpenScheduledMessages, contentPadding)
                        WelcomePackSlot(welcome, onWelcomeEvent, contentPadding)
                    }
                }
            }
        }
    }
}

/**
 * The bottom of the screen: the composer ([ChatBottomBar]), or in selection mode the selection toolbar in its place
 * ([SelectionBottomBar]), which shrinks with the predictive back gesture's [selectionBack]. Sending reports through
 * [onSent], except an edit, whose message stays where it is; so does sending the voice message being [recording].
 * [onAttach] gets the option the composer's gallery button picks at once, or null for its "+", the attach menu. A
 * command sent from the [commandSuggestions] reports through [onSent] too, and so do a result of the
 * [inlineResults] and a button of the bot's keyboard ([botReply]) that sends its text.
 */
@Suppress("LongParameterList") // The state, search, the recording, the composer's text and focus, the panel, buttons.
@Composable
private fun ChatScreenBottomBar(
    state: ChatUiState,
    search: ChatSearchUiState?,
    recording: VoiceRecordingUiState?,
    recordMode: RecordModeUiState,
    composerText: ComposerText,
    composerFocus: ComposerFocusState,
    selectionBack: () -> Float,
    onEvent: (ChatEvent) -> Unit,
    onSent: (SendOptions) -> Unit,
    emojiPanel: EmojiPanelUiState,
    onEmojiPanelEvent: (EmojiPanelEvent) -> Unit,
    commandSuggestions: CommandSuggestions?,
    inlineResults: InlineBotUiState?,
    botReply: BotReplyUiState,
    hasCamera: Boolean,
    onAttach: (option: AttachOption?) -> Unit,
) {
    // The composer's camera button only where the device has a camera, as the attach menu's.
    val composer = remember(state.composer, hasCamera) { state.composer.withoutCameraUnless(hasCamera) }
    val bots = rememberBotInput(commandSuggestions, botReply, onEvent, onSent)
    val inline = rememberInlineInput(inlineResults, state.composer, onEvent, onSent)
    // Not while selecting: selection mode shows over search, and back leaves it first.
    val searchBack = rememberSearchBack(open = search != null, selecting = state.selection != null, onEvent)
    SelectionBottomBar(
        actions = state.selection?.actions,
        backProgress = selectionBack,
        onAction = { onEvent(SelectionEvent.Act(it)) },
    ) {
        SearchBottomBarSlot(search, onEvent, { searchBack.value }) {
            val editing = (state.composer as? ComposerUiState.Available)?.bar is ComposerBar.Edit
            ChatBottomBar(
                composer = composer,
                text = composerText,
                onSend = { options ->
                    onEvent(ChatEvent.Send(options))
                    if (!editing) onSent(options)
                },
                onFocusChanged = { onEvent(ChatEvent.ComposerFocusChanged(it)) },
                focus = composerFocus,
                onShowBarMessage = { onEvent(ChatEvent.OpenReply(it)) },
                onCloseBar = { onEvent(if (editing) ChatEvent.CancelEdit else ChatEvent.CancelReply) },
                onReplaceMedia = { onEvent(ReplyEvent.ReplaceMedia) },
                onAttach = { onAttach(null) },
                onCamera = { onAttach(AttachOption.Camera) },
                recording = recording,
                onVoiceEvent = voiceEvents(onEvent, onSent = { onSent(SendOptions()) }),
                recordMode = recordMode,
                onVideoNoteEvent = onEvent,
                onSendAs = { onEvent(SendAsEvent.Open) },
                panel = emojiPanel,
                onPanelEvent = onEmojiPanelEvent,
                onSendSticker = { sticker ->
                    onEvent(ChatEvent.SendSticker(sticker))
                    onSent(SendOptions())
                },
                onSendAnimation = { animation, captionAbove ->
                    onEvent(ChatEvent.SendAnimation(animation, captionAbove))
                    onSent(SendOptions())
                },
                onJoin = { onEvent(ChatEvent.JoinChat) },
                onOpenChat = { onEvent(ChatEvent.OpenChat(it)) },
                bots = bots,
                inline = inline,
            )
        }
    }
}

/**
 * What the sheet shows for [state]'s content: progress, an empty or error state, or the messages; below the newest of
 * a read channel's, once the list reaches it, the pull toward the [nextChannel] ([NextChannelIndicator]). The floating
 * date pill sits [floatingTop] pixels lower, below the stack of top bars.
 */
@Suppress("LongParameterList") // The state, its list and what the bubbles share, the sheet's padding, the next channel.
@Composable
internal fun BoxScope.ChatBody(
    state: ChatUiState,
    onEvent: (ChatEvent) -> Unit,
    listState: LazyListState,
    bubbleResources: BubbleResources,
    contentPadding: PaddingValues,
    nextChannel: NextChannel?,
    floatingTop: IntState,
) {
    val bodyModifier = Modifier.fillMaxSize().padding(contentPadding)
    when (val content = state.content) {
        ChatContent.Loading -> {
            Box(bodyModifier, contentAlignment = Alignment.Center) { DelayedLoadingIndicator() }
        }

        ChatContent.Empty -> {
            val header = state.header
            val botIntro = state.botIntro
            if (header?.secret != null) {
                Box(bodyModifier.padding(MaterialTheme.spacing.medium), contentAlignment = Alignment.Center) {
                    SecretChatIntro(header.title)
                }
            } else if (botIntro != null) {
                BotIntroArea(botIntro, bodyModifier)
            } else {
                ChatEmpty(bodyModifier)
            }
        }

        is ChatContent.Error -> {
            ChatError(content, onRetry = { onEvent(ChatEvent.Retry) }, modifier = bodyModifier)
        }

        ChatContent.NotFound -> {
            ChatNotFound(bodyModifier)
        }

        is ChatContent.Content -> {
            val pull = rememberNextChannelPull(nextChannel.takeIf { content.reachedEnd }, onEvent)
            CompositionLocalProvider(LocalChatGifs provides rememberChatGifs(listState, state.transfers)) {
                MessageList(
                    state.messageListParts(),
                    content,
                    listState,
                    bubbleResources,
                    contentPadding,
                    onEvent,
                    if (pull != null) Modifier.pullAway(pull) else Modifier,
                )
            }
            // At alpha 0 until pulled: composed only while it shows, not under every read channel's end.
            if (pull != null && pull.isPulled) {
                NextChannelIndicator(
                    pull = pull,
                    modifier =
                        Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = contentPadding.calculateBottomPadding() + MaterialTheme.spacing.small),
                )
            }
            FloatingDatePill(
                items = content.items,
                listState = listState,
                modifier =
                    Modifier
                        .align(Alignment.TopCenter)
                        .offset { IntOffset(0, floatingTop.intValue) }
                        .padding(top = MaterialTheme.spacing.small),
            )
        }
    }
}

/**
 * The entries of [content], newest first in a reverse layout, then the state of older pages above the oldest one.
 * Each entry animates to its new place and fades in and out on the motion scheme's springs.
 */
@Suppress("LongParameterList") // What the list shows, its state and the sheet's padding, all from ChatScreen.
@Composable
private fun MessageList(
    parts: MessageListParts,
    content: ChatContent.Content,
    listState: LazyListState,
    bubbleResources: BubbleResources,
    contentPadding: PaddingValues,
    onEvent: (ChatEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val transfers = parts.transfers.collect()
    val playback = parts.playback
    val checks = rememberRowChecks(parts.selectedIds)
    val jumpState = bubbleResources.jump
    val motionScheme = MaterialTheme.motionScheme
    val spacing = MaterialTheme.spacing
    val showsNewerState = content.isLoadingNewer || content.newerError != null
    // Read in layout, not here: the floating pinned bar's height is part of the top (FloatingTopPadding).
    val listPadding =
        remember(contentPadding, spacing) { contentPadding.inset(horizontal = spacing.medium, bottom = spacing.small) }
    LazyColumn(
        modifier =
            modifier
                .fillMaxSize()
                .anchorPlacement(jumpState, listState, listPadding, margin = spacing.extraExtraLarge)
                .hideUntilAnchored(content.anchor, content.items, jumpState)
                .testTag(MESSAGE_LIST_TEST_TAG),
        state = listState,
        contentPadding = listPadding,
        reverseLayout = true,
    ) {
        if (showsNewerState) {
            pagesState(NEWER_KEY, content.isLoadingNewer, content.newerError, R.string.chat_newer_error, onEvent)
        }
        items(content.items, key = { it.key }, contentType = { it.contentType }) { item ->
            val itemModifier = Modifier.entry(this, motionScheme, item.topSpacing(spacing.small, spacing.extraSmall))
            ChatItemRow(item, transfers, playback, bubbleResources, onEvent, itemModifier, checks)
        }
        val secretTitle = parts.secretTitle
        if (secretTitle != null && content.reachedStart) {
            item(key = SECRET_INTRO_KEY, contentType = SECRET_INTRO) {
                SecretChatIntro(
                    name = secretTitle,
                    modifier = Modifier.entry(this, motionScheme, spacing.small),
                )
            }
        }
        if (content.isLoadingOlder || content.olderError != null) {
            pagesState(OLDER_KEY, content.isLoadingOlder, content.olderError, R.string.chat_older_error, onEvent)
        }
    }
    FollowListAnchor(content, listState, jumpState, leadingEntries = if (showsNewerState) 1 else 0)
    FollowNewestMessage(
        newestKey = content.items.firstOrNull()?.key,
        newestMessageKey = content.items.newestMessageKey(),
        reachedEnd = content.reachedEnd,
        listState = listState,
    )
    ReportVisibleMessages(content.items, listState, onEvent)
    ReportListDrags(listState, onEvent)
    ReportSponsoredViews(content.items, listState, onEvent)
    ReportNearEnds(listState, onEvent)
}

/**
 * The entry [key] with the state of older or newer pages ([PagesState]): loading, or [errorText] with a retry after
 * [error].
 */
private fun LazyListScope.pagesState(
    key: String,
    isLoading: Boolean,
    error: DomainError?,
    @StringRes errorText: Int,
    onEvent: (ChatEvent) -> Unit,
) = item(key = key, contentType = PAGES_STATE) {
    PagesState(
        isLoading = isLoading,
        error = error,
        errorText = errorText,
        onRetry = { onEvent(ChatEvent.Retry) },
        modifier = Modifier.entry(this, MaterialTheme.motionScheme, MaterialTheme.spacing.small),
    )
}

/**
 * One entry of the list: a message with the state of its file and the uploads of its messages being sent, each read
 * from [transfers] by the bubble alone, and its playback (only the message in the player has one), a service message,
 * a date, the unread divider or a sponsored message. In selection mode ([RowChecks.selectedIds] not null) a bubble
 * shows whether it is selected: an album's when any of its items is.
 */
@Suppress("LongParameterList") // The entry, the states that change apart from it, and what the bubbles share.
@Composable
private fun ChatItemRow(
    item: ChatItem,
    transfers: TransferStates,
    playback: MessagePlayback?,
    bubbleResources: BubbleResources,
    onEvent: (ChatEvent) -> Unit,
    modifier: Modifier = Modifier,
    checks: RowChecks? = null,
) {
    val selectedIds = checks?.selectedIds
    when (item) {
        // A message with a muted word shows as a line until tapped (REQUIREMENTS.md FR-X21).
        is ChatItem.Bubble if item.isMuted -> {
            MutedMessageRow(item, onShow = { onEvent(MutedMessageEvent.Show(item.id)) }, modifier)
        }

        is ChatItem.Bubble -> {
            val fileState = transfers.fileState(item.content.downloadableFileId)
            val bubblePlayback = playback?.takeIf { it.messageId == item.id }?.playback ?: Playback.Stopped
            MessageBubbleRow(
                bubble = item,
                fileState = fileState,
                playback = bubblePlayback,
                resources = bubbleResources,
                onEvent = onEvent,
                modifier = modifier,
                uploads = transfers.uploadsOf(item),
                selection = selectedIds?.let { ids -> item.selectionIn(ids) },
                check = checks?.checkedIds?.let { ids -> item.selectionIn(ids) },
                reveal = checks?.reveal,
            )
        }

        is ChatItem.Service if item.birthday != null -> {
            BirthdaySuggestionRow(item.id, item.birthday, modifier)
        }

        is ChatItem.Service -> {
            // "Wave", where the user can write and nothing is being selected (§13.6).
            val canWave =
                item.canWave && selectedIds == null && bubbleResources.shortcuts.canReply
            ServiceMessageRow(
                item,
                modifier,
                canCallBack = selectedIds == null,
                onWave = if (canWave) ({ onEvent(ChatEvent.Wave(item.id)) }) else null,
            )
        }

        is ChatItem.DateSeparator -> {
            DateSeparatorRow(item, modifier)
        }

        is ChatItem.UnreadDivider -> {
            UnreadDividerRow(modifier, item)
        }

        is ChatItem.Sponsored -> {
            SponsoredMessageCard(item.card, onEvent, modifier)
        }
    }
}

/** An entry of the list: [top] above it, animating as the list changes on the [motionScheme]'s springs. */
internal fun Modifier.entry(
    scope: LazyItemScope,
    motionScheme: MotionScheme,
    top: Dp,
): Modifier =
    with(scope) {
        this@entry
            .padding(top = top)
            .animateItem(
                fadeInSpec = motionScheme.defaultEffectsSpec(),
                placementSpec = motionScheme.defaultSpatialSpec(),
                fadeOutSpec = motionScheme.fastEffectsSpec(),
            )
    }

/** The space above an entry: less between the bubbles of a group, which then read as one stack. */
internal fun ChatItem.topSpacing(
    between: Dp,
    withinGroup: Dp,
): Dp = if (this is ChatItem.Bubble && position.joinsPrevious) withinGroup else between

/** The content type of an entry, so the list reuses its compositions among entries of one kind. */
internal val ChatItem.contentType: Any
    get() =
        when (this) {
            is ChatItem.Bubble -> if (isMuted) MUTED else BubbleContentType.of(this)
            is ChatItem.Service -> if (birthday != null) BIRTHDAY else SERVICE
            is ChatItem.DateSeparator -> DATE
            is ChatItem.UnreadDivider -> UNREAD
            is ChatItem.Sponsored -> SPONSORED
        }

/** The content types of bubbles: their side and their frame, whose layouts differ the most. */
private enum class BubbleContentType {
    IncomingPadded,
    OutgoingPadded,
    IncomingMedia,
    OutgoingMedia,
    IncomingBare,
    OutgoingBare,
    IncomingEmoji,
    OutgoingEmoji,
    ;

    companion object {
        fun of(bubble: ChatItem.Bubble): BubbleContentType {
            val content = bubble.content
            val outgoing = bubble.isOutgoing
            return when {
                bubble.isEmojiOnly -> if (outgoing) OutgoingEmoji else IncomingEmoji
                bubble.album == null && content.isBare -> if (outgoing) OutgoingBare else IncomingBare
                bubble.album != null || content.isEdgeToEdge -> if (outgoing) OutgoingMedia else IncomingMedia
                else -> if (outgoing) OutgoingPadded else IncomingPadded
            }
        }
    }
}

private const val SERVICE = "service"
private const val MUTED = "muted"
private const val BIRTHDAY = "birthday"
private const val DATE = "date"
private const val UNREAD = "unread"
private const val SPONSORED = "sponsored"
private const val OLDER_KEY = "older"
private const val NEWER_KEY = "newer"
private const val PAGES_STATE = "pages"
private const val SECRET_INTRO_KEY = "secretIntro"
private const val SECRET_INTRO = "secretIntro"

// The conversation scroll benchmark and the Baseline Profile generator (`:benchmark`, `Journeys.kt`) find the list by
// this tag, which `MainActivity` shows as a resource id.
internal const val MESSAGE_LIST_TEST_TAG = "message_list"

@PingogramPreviews
@PingogramVariantPreviews
@Composable
private fun ChatScreenPreview(
    @PreviewParameter(ChatPreviewStates::class) state: ChatUiState,
) {
    PingogramPreview { PreviewImages { ChatScreen(state = state, onEvent = {}, onBack = {}) } }
}
