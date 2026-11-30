package dev.kyralabs.pingogram.feature.chat.navigation

import dev.kyralabs.pingogram.core.navigation.MiniAppRoute
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import dev.kyralabs.pingogram.core.domain.model.MessageTopic
import dev.kyralabs.pingogram.core.ui.theme.SharedAxisDistance
import dev.kyralabs.pingogram.core.ui.theme.sharedAxisXEnter
import dev.kyralabs.pingogram.core.ui.theme.sharedAxisXExit
import dev.kyralabs.pingogram.core.ui.transition.ProvideNavAnimatedVisibilityScope
import dev.kyralabs.pingogram.core.ui.transition.rememberSeekableSteps
import dev.kyralabs.pingogram.feature.chat.ui.ChatRoute
import dev.kyralabs.pingogram.core.navigation.ChatRoute as ChatDestination

/**
 * Adds the conversation of a chat, [ChatDestination], to the graph, opened at its message if the route names one, of
 * its forum topic or message thread if it names one (a forum without opens its topic list); [onBack] leaves it, and
 * [onOpenMedia] opens a tapped photo, video or GIF of the chat in the media viewer, which it grows into (the
 * destination provides its animated visibility scope for that container transform). [onOpenChat] opens the chat
 * messages were forwarded to, from the snackbar after forwarding, and a group or channel a mention names;
 * [onOpenProfile] a user's profile, from the title of a private chat, a sender's avatar or name, or a mention;
 * [onOpenChatInfo] the info page of a group or channel, from its title; [onOpenThread] pushes a forum topic or a
 * message thread opened from it, a [ChatDestination] too; [onOpenScheduledMessages] the list of the chat's scheduled
 * messages, from their bar (`scheduledMessagesScreen`). [onOpenNextChat] opens the next unread channel, which a read
 * channel offers, in the conversation's place ([onOpenChat] without it), and [onOpenNextTopic] the next unread forum
 * topic, which a read topic offers, in its place ([onOpenThread] without it). [onOpenMessage] opens a chat at a
 * message: the original of a post forwarded from a channel ([onOpenChat] without it). [onOpenMiniApp] opens a bot's
 * Mini App from its buttons.
 */
fun NavGraphBuilder.chatScreen(
    onBack: () -> Unit,
    onOpenMedia: (chatId: Long, messageId: Long) -> Unit,
    onOpenChat: (chatId: Long) -> Unit = {},
    onOpenThread: (ChatDestination) -> Unit = {},
    onOpenProfile: ((userId: Long) -> Unit)? = null,
    onOpenChatInfo: ((chatId: Long) -> Unit)? = null,
    onOpenScheduledMessages: ((chatId: Long) -> Unit)? = null,
    onOpenNextChat: ((chatId: Long) -> Unit)? = null,
    onOpenNextTopic: ((ChatDestination) -> Unit)? = null,
    onOpenMessage: ((chatId: Long, messageId: Long) -> Unit)? = null,
    onOpenMiniApp: ((MiniAppRoute) -> Unit)? = null,
) {
    composable<ChatDestination> { entry ->
        val route = entry.toRoute<ChatDestination>()
        ProvideNavAnimatedVisibilityScope(this) {
            ChatRoute(
                chatId = route.chatId,
                messageId = route.messageId,
                topic = route.topic,
                onBack = onBack,
                onOpenMedia = onOpenMedia,
                onOpenChat = onOpenChat,
                focusComposer = route.focusComposer,
                onOpenThread = { chatId, topic -> onOpenThread(destinationOf(chatId, topic)) },
                onOpenProfile = onOpenProfile,
                onOpenChatInfo = onOpenChatInfo,
                onOpenScheduledMessages = onOpenScheduledMessages,
                onOpenNextChat = onOpenNextChat,
                onOpenNextTopic =
                    onOpenNextTopic?.let { open ->
                        { chatId, topicId -> open(ChatDestination(chatId, topicId = topicId)) }
                    },
                onOpenMessage = onOpenMessage,
                onOpenMiniApp = onOpenMiniApp,
            )
        }
    }
}

/**
 * The conversation of chat [chatId] in the detail pane of the Chats tab's list-detail layout (`docs/ARCHITECTURE.md`,
 * Navigation): the same screen as [ChatDestination], with the top bar's back button only where [onBack] is given,
 * i.e. when the pane shows alone, opened at [messageId] if not null (a message found by search), or in forum topic
 * [topicId] if not null (a topic the chat list's row names), whose back button then closes the pane. [onOpenMedia]
 * opens a tapped photo, video or GIF in the media viewer, full screen above the whole layout; [onOpenChat] the chat
 * messages were forwarded to; [onOpenProfile] a user's profile and [onOpenChatInfo] a group's or channel's info page,
 * which the layout pushes above itself or shows beside the conversation; [onOpenScheduledMessages] the chat's scheduled
 * messages, which it pushes above itself; [onOpenMessage] a chat at a message, the original of a post forwarded from a
 * channel.
 *
 * Each chat, and each message it is opened at, gets a fresh composition and view model: its own saved UI state (the
 * scroll position), and a [ViewModelStoreOwner][androidx.lifecycle.ViewModelStoreOwner] of its own
 * ([rememberViewModelStoreOwner]), which keeps the view model across rotations and clears it as soon as the pane shows
 * another chat or leaves, closing the chat first. In the store of the Chats tab every chat ever shown would keep its
 * view model, and its messages, until logout (`docs/PERFORMANCE.md` §3). The cost: the view model's `SavedStateHandle`
 * (where the unread divider was) survives rotations but not process death, since the tab's saved state holds only the
 * handles of its own store.
 *
 * A forum topic or message thread opened in the pane (`REQUIREMENTS.md` FR-C9: a topic of the forum's topic list, a
 * post's comments) shows in the pane, in place of what opened it, on Material's shared axis X ([PaneThreads]); back,
 * and its top bar's back button, return to it. They are saved with the pane, so they survive rotation and process
 * death.
 *
 * With [focusComposer] (the chat was opened from the list with a hardware keyboard, `docs/DESIGN_SYSTEM.md` §9), the
 * composer's text field takes the focus once it shows, so typing can start at once; a chat without a composer
 * leaves the focus where it was.
 */
@Suppress("LongParameterList") // The chat and where in it, what it opens elsewhere, and the composer's focus.
@Composable
fun ChatPane(
    chatId: Long,
    onBack: (() -> Unit)?,
    onOpenMedia: (chatId: Long, messageId: Long) -> Unit,
    modifier: Modifier = Modifier,
    onOpenChat: (chatId: Long) -> Unit = {},
    messageId: Long? = null,
    onOpenProfile: ((userId: Long) -> Unit)? = null,
    onOpenChatInfo: ((chatId: Long) -> Unit)? = null,
    focusComposer: Boolean = false,
    onOpenScheduledMessages: ((chatId: Long) -> Unit)? = null,
    onOpenMessage: ((chatId: Long, messageId: Long) -> Unit)? = null,
    topicId: Int? = null,
    onOpenMiniApp: ((MiniAppRoute) -> Unit)? = null,
) {
    key(chatId, messageId, topicId) {
        var threads by rememberSaveable(stateSaver = PaneThreads.Saver) { mutableStateOf(PaneThreads()) }
        // Back from a topic or thread follows the predictive back gesture, the one below sliding in with its progress
        // (docs/DESIGN_SYSTEM.md §5.1, Q-08).
        val steps =
            rememberSeekableSteps(
                current = threads,
                backTo = threads.popped().takeIf { threads.entries.isNotEmpty() },
                key = { it.entries },
                onBack = { threads = threads.popped() },
            )
        val motionScheme = MaterialTheme.motionScheme
        val distance = with(LocalDensity.current) { SharedAxisDistance.roundToPx() }
        steps.transition.AnimatedContent(
            transitionSpec = {
                val forward = targetState.size >= initialState.size
                sharedAxisXEnter(motionScheme, distance, forward) togetherWith
                    sharedAxisXExit(motionScheme, distance, forward)
            },
            contentKey = { it.lastOrNull() },
        ) { shown ->
            val top = shown.lastOrNull()
            CompositionLocalProvider(LocalViewModelStoreOwner provides rememberViewModelStoreOwner()) {
                ChatRoute(
                    chatId = top?.chatId ?: chatId,
                    messageId = messageId.takeIf { top == null },
                    topic = top?.topic ?: topicId?.let(MessageTopic::Forum),
                    onBack = if (top == null) onBack else ({ threads = threads.popped() }),
                    onOpenMedia = onOpenMedia,
                    modifier = modifier,
                    onOpenChat = onOpenChat,
                    onOpenThread = { opened, topic -> threads = threads.pushed(PaneThread(opened, topic)) },
                    // A read topic's next unread topic takes its place among the threads opened here.
                    onOpenNextTopic =
                        if (top != null) {
                            { opened, topicId ->
                                threads =
                                    threads.popped().pushed(PaneThread(opened, MessageTopic.Forum(topicId)))
                            }
                        } else {
                            null
                        },
                    onOpenProfile = onOpenProfile,
                    onOpenChatInfo = onOpenChatInfo,
                    focusComposer = focusComposer && top == null,
                    onOpenScheduledMessages = onOpenScheduledMessages,
                    onOpenMessage = onOpenMessage,
                    onOpenMiniApp = onOpenMiniApp,
                )
            }
        }
    }
}

/** The forum topic or message thread of a [ChatDestination]; null for the whole chat. */
private val ChatDestination.topic: MessageTopic?
    get() =
        topicId?.let(MessageTopic::Forum)
            ?: threadId?.let(MessageTopic::Thread)
            ?: directMessagesTopicId?.let(MessageTopic::DirectMessages)

/** The destination of [topic] of chat [chatId]. */
private fun destinationOf(
    chatId: Long,
    topic: MessageTopic,
) = when (topic) {
    is MessageTopic.Forum -> ChatDestination(chatId, topicId = topic.topicId)

    is MessageTopic.Thread -> ChatDestination(chatId, threadId = topic.threadId)

    // Saved Messages shows its topics as tabs of its own conversation.
    is MessageTopic.SavedMessages -> ChatDestination(chatId)

    is MessageTopic.DirectMessages -> ChatDestination(chatId, directMessagesTopicId = topic.topicId)
}

/** A forum topic or message thread [topic] of chat [chatId], opened in the detail pane. */
private data class PaneThread(
    val chatId: Long,
    val topic: MessageTopic,
)

/** The forum topics and message threads opened in the detail pane, oldest first: the last one shows. */
private data class PaneThreads(
    val entries: List<PaneThread> = emptyList(),
) {
    fun pushed(entry: PaneThread) = PaneThreads(entries + entry)

    fun popped() = PaneThreads(entries.dropLast(1))

    companion object {
        /**
         * Saves them as a flat list of chat id, kind (0 topic, 1 thread, 2 Saved Messages topic, 3 direct messages
         * topic) and id.
         */
        val Saver: Saver<PaneThreads, LongArray> =
            Saver(
                save = { threads ->
                    threads.entries
                        .flatMap { (chatId, topic) ->
                            when (topic) {
                                is MessageTopic.Forum -> listOf(chatId, KIND_TOPIC, topic.topicId.toLong())
                                is MessageTopic.Thread -> listOf(chatId, KIND_THREAD, topic.threadId)
                                is MessageTopic.SavedMessages -> listOf(chatId, KIND_SAVED, topic.topicId)
                                is MessageTopic.DirectMessages -> listOf(chatId, KIND_DIRECT, topic.topicId)
                            }
                        }.toLongArray()
                },
                restore = { saved ->
                    PaneThreads(
                        saved.toList().chunked(SAVED_FIELDS).map { (chatId, kind, id) ->
                            val topic =
                                when (kind) {
                                    KIND_TOPIC -> MessageTopic.Forum(id.toInt())
                                    KIND_SAVED -> MessageTopic.SavedMessages(id)
                                    KIND_DIRECT -> MessageTopic.DirectMessages(id)
                                    else -> MessageTopic.Thread(id)
                                }
                            PaneThread(chatId, topic)
                        },
                    )
                },
            )

        private const val KIND_TOPIC = 0L
        private const val KIND_THREAD = 1L
        private const val KIND_SAVED = 2L
        private const val KIND_DIRECT = 3L
        private const val SAVED_FIELDS = 3
    }
}
