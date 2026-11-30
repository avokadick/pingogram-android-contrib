package dev.kyralabs.pingogram.core.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.graphics.Typeface
import android.text.Spanned
import android.text.style.StyleSpan
import androidx.core.app.NotificationCompat
import androidx.core.content.pm.ShortcutManagerCompat
import dev.kyralabs.pingogram.core.common.FirstFrameGate
import dev.kyralabs.pingogram.core.domain.model.ChatNote
import dev.kyralabs.pingogram.core.domain.model.MutedWordSettings
import dev.kyralabs.pingogram.core.tdlib.AuthState
import dev.kyralabs.pingogram.core.testing.NotificationFixtures.messageNotification
import dev.kyralabs.pingogram.core.testing.NotificationFixtures.notificationGroup
import dev.kyralabs.pingogram.core.testing.NotificationFixtures.updateActiveNotifications
import dev.kyralabs.pingogram.core.testing.NotificationFixtures.updateNotificationGroup
import dev.kyralabs.pingogram.core.testing.TdApiFixtures
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.basicGroup
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.chat
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.formattedText
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.message
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.messagePhoto
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.messageText
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.supergroup
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.updateBasicGroup
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.updateNewChat
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.updateSupergroup
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.updateUser
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.user
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.drinkless.tdlib.TdApi
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/** From TDLib's notification updates to the notifications Android shows ([NotificationRenderer]). */
@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalCoroutinesApi::class)
class NotificationRendererTest {
    /** A logged-in account with Ada (user 42) and her private chat 100, and a channel, chat 300. */
    private suspend fun TestScope.started(
        harness: NotificationsHarness = NotificationsHarness(this),
    ): NotificationsHarness {
        harness.client.authState.value = AuthState.Ready
        harness.renderer.start()
        runCurrent()
        harness.client.emit(updateUser(user(id = 42, firstName = "Ada", lastName = "Lovelace")))
        harness.client.emit(updateNewChat(chat(id = 100, title = "Ada Lovelace")))
        harness.client.emit(updateSupergroup(supergroup(id = 6, isChannel = true)))
        harness.client.emit(
            updateNewChat(
                chat(id = 300, type = TdApi.ChatTypeSupergroup(6, true), title = "News", positions = emptyArray()),
            ),
        )
        runCurrent()
        return harness
    }

    private fun Notification.messages() =
        checkNotNull(NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(this)).messages

    @Test
    fun `a chat Focus holds back shows its new message silently`() =
        runTest {
            val harness = started()
            harness.focus.heldBack = setOf(100)

            harness.client.emit(
                updateNotificationGroup(added = listOf(messageNotification(message = message(id = 10)))),
            )
            runCurrent()

            val notification = checkNotNull(harness.posted(7))
            assertEquals(Notification.GROUP_ALERT_SUMMARY, notification.groupAlertBehavior)
            assertEquals(
                "Hello",
                notification
                    .messages()
                    .single()
                    .text
                    .toString(),
            )
        }

    @Test
    fun `a new message shows as a conversation that alerts, with reply and mark as read`() =
        runTest {
            val harness = started()

            harness.client.emit(
                updateNotificationGroup(added = listOf(messageNotification(message = message(id = 10)))),
            )
            runCurrent()

            val notification = checkNotNull(harness.posted(7))
            assertEquals(PingogramChannel.PrivateChats.id, notification.channelId)
            assertEquals(Notification.GROUP_ALERT_ALL, notification.groupAlertBehavior)
            val message = notification.messages().single()
            assertEquals("Hello", message.text.toString())
            assertEquals("Ada Lovelace", message.person?.name)
            assertEquals(
                listOf(
                    NotificationCompat.Action.SEMANTIC_ACTION_REPLY,
                    NotificationCompat.Action.SEMANTIC_ACTION_MARK_AS_READ,
                ),
                (0 until NotificationCompat.getActionCount(notification)).map {
                    NotificationCompat.getAction(notification, it)!!.semanticAction
                },
            )
            assertEquals(NotificationIntents.shortcutId(100), notification.shortcutId)
            assertNotNull(notification.contentIntent)
            assertNotNull(harness.summary())
        }

    @Test
    fun `media shows as its kind, as in the chat list, and a hidden preview as new message`() =
        runTest {
            val harness = started()

            harness.client.emit(
                updateNotificationGroup(
                    added =
                        listOf(
                            messageNotification(id = 1, message = message(id = 10, content = messagePhoto())),
                            messageNotification(
                                id = 2,
                                message = message(id = 11, content = messageText("Secret")),
                                showPreview = false,
                            ),
                        ),
                ),
            )
            runCurrent()

            assertEquals(listOf("Photo", "New message"), harness.posted(7)!!.messages().map { it.text.toString() })
        }

    @Test
    fun `a group shows each message on its own line with its sender, under the group's title`() =
        runTest {
            val harness = started()
            harness.client.emit(updateUser(user(id = 43, firstName = "Grace", lastName = "Hopper")))
            harness.client.emit(updateBasicGroup(basicGroup(id = 5)))
            harness.client.emit(updateNewChat(chat(id = 200, type = TdApi.ChatTypeBasicGroup(5), title = "Team")))
            runCurrent()

            harness.client.emit(
                updateNotificationGroup(
                    groupId = 9,
                    chatId = 200,
                    added =
                        listOf(
                            messageNotification(
                                id = 1,
                                message = message(id = 10, chatId = 200, content = messageText("Hi")),
                            ),
                            messageNotification(
                                id = 2,
                                message =
                                    message(
                                        id = 11,
                                        chatId = 200,
                                        sender = TdApi.MessageSenderUser(43),
                                        content = messageText("Line one\nLine two"),
                                    ),
                            ),
                            messageNotification(
                                id = 3,
                                message = message(id = 12, chatId = 200, content = messageText("Bye")),
                            ),
                        ),
                ),
            )
            runCurrent()

            val notification = checkNotNull(harness.posted(9))
            val style =
                checkNotNull(NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification))
            assertTrue(style.isGroupConversation)
            assertEquals("Team", style.conversationTitle.toString())
            assertEquals(
                listOf("Ada" to "Hi", "Grace" to "Line one\nLine two", "Ada" to "Bye"),
                style.messages.map {
                    it.person
                        ?.name
                        .toString()
                        .substringBefore(' ') to it.text.toString()
                },
            )
        }

    @Test
    fun `a group's notification takes the name given on this phone, and its title with the setting off`() =
        runTest {
            val harness = started()
            harness.client.emit(updateBasicGroup(basicGroup(id = 5)))
            harness.client.emit(updateNewChat(chat(id = 200, type = TdApi.ChatTypeBasicGroup(5), title = "Team")))
            harness.chatNotes.set(ChatNote(200, name = "Launch crew"))
            runCurrent()

            harness.client.emit(groupWith(id = 9, chatId = 200, notificationId = 1))
            runCurrent()
            assertEquals("Launch crew", conversationTitleOf(checkNotNull(harness.posted(9))))

            harness.notesAndNames.enabled.value = false
            harness.client.emit(groupWith(id = 10, chatId = 200, notificationId = 2))
            runCurrent()
            assertEquals("Team", conversationTitleOf(checkNotNull(harness.posted(10))))
        }

    @Test
    fun `turning names on this phone off posts the notification again under the title, its shortcut too`() =
        runTest {
            val harness = started()
            harness.client.emit(updateBasicGroup(basicGroup(id = 5)))
            harness.client.emit(updateNewChat(chat(id = 200, type = TdApi.ChatTypeBasicGroup(5), title = "Team")))
            harness.chatNotes.set(ChatNote(200, name = "Launch crew"))
            harness.client.emit(groupWith(id = 9, chatId = 200, notificationId = 1))
            runCurrent()
            assertEquals("Launch crew", shortcutLabel(harness, 200))

            harness.notesAndNames.enabled.value = false
            runCurrent()

            assertEquals("Team", conversationTitleOf(checkNotNull(harness.posted(9))))
            assertEquals("Team", shortcutLabel(harness, 200))
        }

    private fun shortcutLabel(
        harness: NotificationsHarness,
        chatId: Long,
    ): String? {
        val flags = ShortcutManagerCompat.FLAG_MATCH_DYNAMIC or ShortcutManagerCompat.FLAG_MATCH_CACHED
        return ShortcutManagerCompat
            .getShortcuts(harness.context, flags)
            .firstOrNull { it.id == NotificationIntents.shortcutId(chatId) }
            ?.shortLabel
            ?.toString()
    }

    @Test
    fun `a group's message with a muted word says so, and a channel's post shows its text`() =
        runTest {
            val harness = started()
            harness.mutedWords.settings.value = MutedWordSettings(enabled = true, words = persistentListOf("spoiler"))
            harness.client.emit(updateBasicGroup(basicGroup(id = 5)))
            harness.client.emit(updateNewChat(chat(id = 200, type = TdApi.ChatTypeBasicGroup(5), title = "Team")))
            runCurrent()

            harness.client.emit(
                updateNotificationGroup(
                    groupId = 9,
                    chatId = 200,
                    added =
                        listOf(
                            messageNotification(
                                id = 1,
                                message = message(id = 11, chatId = 200, content = messageText("Big spoiler ahead")),
                            ),
                        ),
                ),
            )
            runCurrent()

            assertEquals(
                listOf("Message with a muted word"),
                checkNotNull(harness.posted(9)).messages().map { it.text.toString() },
            )
        }

    @Test
    fun `a push-only message with a muted word says so too, unless it mentions the user`() =
        runTest {
            val harness = started()
            harness.mutedWords.settings.value = MutedWordSettings(enabled = true, words = persistentListOf("spoiler"))
            harness.client.emit(updateBasicGroup(basicGroup(id = 5)))
            harness.client.emit(updateNewChat(chat(id = 200, type = TdApi.ChatTypeBasicGroup(5), title = "Team")))
            runCurrent()

            fun push(id: Int) =
                TdApi.Notification(
                    id,
                    0,
                    false,
                    TdApi.NotificationTypeNewPushMessage(
                        10L + id,
                        TdApi.MessageSenderUser(42),
                        "Ada",
                        false,
                        TdApi.PushMessageContentText("Big spoiler ahead", false),
                    ),
                )
            harness.client.emit(updateNotificationGroup(groupId = 9, chatId = 200, added = listOf(push(1))))
            harness.client.emit(
                updateNotificationGroup(
                    groupId = 10,
                    chatId = 200,
                    type = TdApi.NotificationGroupTypeMentions(),
                    added = listOf(push(2)),
                ),
            )
            runCurrent()

            assertEquals(
                listOf("Message with a muted word"),
                checkNotNull(harness.posted(9)).messages().map { it.text.toString() },
            )
            assertEquals(
                listOf("Big spoiler ahead"),
                checkNotNull(harness.posted(10)).messages().map { it.text.toString() },
            )
        }

    private fun groupWith(
        id: Int,
        chatId: Long,
        notificationId: Int,
    ) = updateNotificationGroup(
        groupId = id,
        chatId = chatId,
        added =
            listOf(
                messageNotification(
                    id = notificationId,
                    message = message(id = 10L + notificationId, chatId = chatId, content = messageText("Hi")),
                ),
            ),
    )

    private fun conversationTitleOf(notification: Notification): String =
        checkNotNull(NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification))
            .conversationTitle
            .toString()

    @Test
    fun `a private chat's messages each keep their lines, not one paragraph`() =
        runTest {
            val harness = started()
            val release = "Pingogram 2.2.0\nArchitecture: x86_64\n\nBuild: GMS\nSize: 58 MB"

            harness.client.emit(
                updateNotificationGroup(
                    added =
                        listOf(
                            messageNotification(id = 1, message = message(id = 10, content = messageText("First"))),
                            messageNotification(
                                id = 2,
                                message = message(id = 11, content = messagePhoto(caption = formattedText(release))),
                            ),
                        ),
                ),
            )
            runCurrent()

            val texts = harness.posted(7)!!.messages().map { it.text.toString() }
            assertEquals(listOf("First", "Photo · \u2068$release\u2069"), texts)
        }

    @Test
    fun `formatting shows in the notification and spoilers stay hidden`() =
        runTest {
            val harness = started()
            val text =
                TdApi.FormattedText(
                    "Bold and secret",
                    arrayOf(
                        TdApi.TextEntity(0, 4, TdApi.TextEntityTypeBold()),
                        TdApi.TextEntity(9, 6, TdApi.TextEntityTypeSpoiler()),
                    ),
                )

            harness.client.emit(
                updateNotificationGroup(
                    added =
                        listOf(
                            messageNotification(
                                message = message(id = 10, content = TdApi.MessageText(text, null, null)),
                            ),
                        ),
                ),
            )
            runCurrent()

            val shown =
                harness
                    .posted(7)!!
                    .messages()
                    .single()
                    .text
            assertEquals("Bold and Spoiler", shown.toString())
            assertFalse("secret" in shown.toString())
            val bold = (shown as Spanned).getSpans(0, shown.length, StyleSpan::class.java).single()
            assertEquals(Typeface.BOLD, bold.style)
            assertEquals(0 to 4, shown.getSpanStart(bold) to shown.getSpanEnd(bold))
        }

    @Test
    fun `a very long text is cut with an ellipsis`() =
        runTest {
            val harness = started()

            harness.client.emit(
                updateNotificationGroup(
                    added =
                        listOf(
                            messageNotification(message = message(id = 10, content = messageText("a".repeat(5_000)))),
                        ),
                ),
            )
            runCurrent()

            val shown =
                harness
                    .posted(7)!!
                    .messages()
                    .single()
                    .text
                    .toString()
            assertEquals(NOTIFICATION_TEXT_MAX_LENGTH + 1, shown.length)
            assertTrue(shown.endsWith("…"))
        }

    @Test
    fun `an update without new messages does not alert again, nor does a silent message`() =
        runTest {
            val harness = started()
            harness.client.emit(
                updateNotificationGroup(added = listOf(messageNotification(id = 1), messageNotification(id = 2))),
            )
            runCurrent()

            harness.client.emit(updateNotificationGroup(removed = listOf(1)))
            runCurrent()
            assertEquals(Notification.GROUP_ALERT_SUMMARY, harness.posted(7)!!.groupAlertBehavior)

            harness.client.emit(updateNotificationGroup(added = listOf(messageNotification(id = 3, isSilent = true))))
            runCurrent()
            assertEquals(Notification.GROUP_ALERT_SUMMARY, harness.posted(7)!!.groupAlertBehavior)
            assertEquals(Notification.GROUP_ALERT_CHILDREN, harness.summary()!!.groupAlertBehavior)
        }

    @Test
    fun `the summary is posted again only when what it says changes`() =
        runTest {
            val harness = started()
            harness.client.emit(updateNotificationGroup(added = listOf(messageNotification(id = 1))))
            runCurrent()
            val summary = harness.summary()

            // The chat's notification changes, and the count under the summary stays 1.
            harness.client.emit(
                updateNotificationGroup(
                    added = listOf(messageNotification(id = 2)),
                    removed = listOf(1),
                    totalCount = 1,
                ),
            )
            runCurrent()
            assertSame(summary, harness.summary())

            harness.client.emit(updateNotificationGroup(added = listOf(messageNotification(id = 3)), totalCount = 2))
            runCurrent()
            assertNotSame(summary, harness.summary())
        }

    @Test
    fun `a group TDLib removes is cancelled, and the summary with the last one`() =
        runTest {
            val harness = started()
            harness.client.emit(updateNotificationGroup(added = listOf(messageNotification(id = 1))))
            runCurrent()

            harness.client.emit(updateNotificationGroup(removed = listOf(1)))
            runCurrent()

            assertNull(harness.posted(7))
            assertNull(harness.summary())
        }

    @Test
    fun `channel posts go to the channels channel, without reply where the user cannot post`() =
        runTest {
            val harness = started()

            harness.client.emit(
                updateNotificationGroup(
                    groupId = 8,
                    chatId = 300,
                    added =
                        listOf(
                            messageNotification(
                                message =
                                    message(
                                        chatId = 300,
                                        sender = TdApi.MessageSenderChat(300),
                                        isChannelPost = true,
                                    ),
                            ),
                        ),
                ),
            )
            runCurrent()

            val notification = checkNotNull(harness.posted(8))
            assertEquals(PingogramChannel.Channels.id, notification.channelId)
            assertEquals(
                "News",
                notification
                    .messages()
                    .single()
                    .person
                    ?.name,
            )
            assertEquals(
                listOf(NotificationCompat.Action.SEMANTIC_ACTION_MARK_AS_READ),
                (0 until NotificationCompat.getActionCount(notification)).map {
                    NotificationCompat.getAction(notification, it)!!.semanticAction
                },
            )
        }

    @Test
    fun `restored notifications show silently, and stale ones of an earlier run go`() =
        runTest {
            val harness = started()
            harness.postStale(groupId = 99)

            harness.client.emit(updateActiveNotifications(notificationGroup(groupId = 7, chatId = 100)))
            runCurrent()

            assertEquals(Notification.GROUP_ALERT_SUMMARY, harness.posted(7)!!.groupAlertBehavior)
            assertNull(harness.posted(99))
        }

    @Test
    fun `a restored group Android still shows as it is is not posted again`() =
        runTest {
            val earlier = started()
            earlier.client.emit(updateActiveNotifications(notificationGroup(groupId = 7, chatId = 100)))
            runCurrent()
            val shown = earlier.posted(7)!!

            // The next process: a new renderer, with Android still showing the earlier process's notification.
            val next = started(NotificationsHarness(this))
            next.client.emit(updateActiveNotifications(notificationGroup(groupId = 7, chatId = 100)))
            runCurrent()

            assertSame(shown, next.posted(7))
        }

    @Test
    fun `a restored group that changed while no process ran is posted again`() =
        runTest {
            val earlier = started()
            earlier.client.emit(updateActiveNotifications(notificationGroup(groupId = 7, chatId = 100)))
            runCurrent()
            val shown = earlier.posted(7)!!

            val next = started(NotificationsHarness(this))
            val changed = notificationGroup(groupId = 7, chatId = 100).apply { totalCount = 3 }
            next.client.emit(updateActiveNotifications(changed))
            runCurrent()

            assertNotSame(shown, next.posted(7))
            assertEquals(Notification.GROUP_ALERT_SUMMARY, next.posted(7)!!.groupAlertBehavior)
        }

    @Test
    fun `a restored group that changed is posted again only after the first frame`() =
        runTest {
            val earlier = started()
            earlier.client.emit(updateActiveNotifications(notificationGroup(groupId = 7, chatId = 100)))
            runCurrent()
            val shown = earlier.posted(7)!!

            val firstFrame = FirstFrameGate()
            val next = started(NotificationsHarness(this, firstFrame = firstFrame))
            val changed = notificationGroup(groupId = 7, chatId = 100).apply { totalCount = 3 }
            next.client.emit(updateActiveNotifications(changed))
            runCurrent()
            assertSame(shown, next.posted(7))

            firstFrame.open()
            runCurrent()
            assertNotSame(shown, next.posted(7))
        }

    @Test
    fun `groups swiped away stay away at a cold start, though TDLib restores them before it hears of the swipe`() =
        runTest {
            // The user swiped the summary away while no process ran: Android started one for the swipes, whose
            // receiver kept them before their work began to wait for TDLib.
            val harness = NotificationsHarness(this)
            harness.dismissed.record(slot = 0, groupId = 7, maxNotificationId = 1)
            harness.dismissed.record(slot = 0, groupId = 8, maxNotificationId = 2)
            started(harness)

            // TDLib, started for the work, restores every group it still counts as active.
            harness.client.emit(
                updateActiveNotifications(
                    notificationGroup(groupId = 7, chatId = 100, notifications = listOf(messageNotification(id = 1))),
                    notificationGroup(groupId = 8, chatId = 300, notifications = listOf(messageNotification(id = 2))),
                ),
            )
            runCurrent()

            assertNull(harness.posted(7))
            assertNull(harness.posted(8))
            assertNull(harness.summary())

            // The swipes reach TDLib, which removes the groups: nothing showed, and nothing is held back any more.
            harness.client.emit(updateNotificationGroup(groupId = 7, chatId = 100, removed = listOf(1)))
            harness.client.emit(updateNotificationGroup(groupId = 8, chatId = 300, removed = listOf(2)))
            runCurrent()

            assertEquals(0, harness.count())
            assertFalse(harness.dismissed.has(slot = 0, groupId = 7))
            assertFalse(harness.dismissed.has(slot = 0, groupId = 8))
        }

    @Test
    fun `a swiped group shows again with a newer notification`() =
        runTest {
            val harness = NotificationsHarness(this)
            harness.dismissed.record(slot = 0, groupId = 7, maxNotificationId = 1)
            started(harness)
            harness.client.emit(
                updateActiveNotifications(
                    notificationGroup(groupId = 7, chatId = 100, notifications = listOf(messageNotification(id = 1))),
                ),
            )
            runCurrent()
            assertNull(harness.posted(7))

            harness.client.emit(
                updateNotificationGroup(groupId = 7, chatId = 100, added = listOf(messageNotification(id = 3))),
            )
            runCurrent()

            assertNotNull(harness.posted(7))
            assertFalse(harness.dismissed.has(slot = 0, groupId = 7))
        }

    @Test
    fun `restored groups Android no longer shows are posted apart, not all at once`() =
        runTest {
            val harness = started()
            harness.client.emit(
                updateActiveNotifications(
                    notificationGroup(groupId = 7, chatId = 100, notifications = listOf(messageNotification(id = 1))),
                    notificationGroup(groupId = 8, chatId = 300, notifications = listOf(messageNotification(id = 2))),
                ),
            )
            runCurrent()
            assertEquals(1, listOfNotNull(harness.posted(7), harness.posted(8)).size)

            advanceTimeBy(AccountNotificationRenderer.RESTORED_POST_SPACING)
            runCurrent()
            assertNotNull(harness.posted(7))
            assertNotNull(harness.posted(8))
        }

    @Test
    fun `channels nothing posts to any more go only after the first frame`() =
        runTest {
            val firstFrame = FirstFrameGate()
            val harness = NotificationsHarness(this, firstFrame = firstFrame)
            val manager = harness.context.getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(
                NotificationChannel("calls", "Calls", NotificationManager.IMPORTANCE_HIGH),
            )
            started(harness)
            assertFalse(shadowOf(manager).isChannelDeleted("calls"))

            firstFrame.open()
            runCurrent()

            assertTrue(shadowOf(manager).isChannelDeleted("calls"))
        }

    @Test
    fun `the open chat's notifications stay away until it closes, then show silently`() =
        runTest {
            val harness = started()
            harness.openChats.open(100)
            runCurrent()

            harness.client.emit(updateNotificationGroup(added = listOf(messageNotification(id = 1))))
            runCurrent()
            assertNull(harness.posted(7))

            harness.openChats.close(100)
            runCurrent()
            assertEquals(Notification.GROUP_ALERT_SUMMARY, harness.posted(7)!!.groupAlertBehavior)
        }

    @Test
    fun `logging out cancels everything`() =
        runTest {
            val harness = started()
            harness.client.emit(updateNotificationGroup(added = listOf(messageNotification(id = 1))))
            runCurrent()

            harness.client.emitAuthorizationState(TdApiFixtures.loggingOut())
            runCurrent()

            assertEquals(0, harness.count())
        }

    @Test
    fun `the channels exist once rendering starts, never named after Telegram`() =
        runTest {
            val harness = started()

            val channels =
                androidx.core.app.NotificationManagerCompat
                    .from(harness.context)
                    .notificationChannelsCompat
            assertEquals(PingogramChannel.entries.map { it.id }.toSet(), channels.map { it.id }.toSet())
            assertFalse(channels.any { it.name.toString().contains("Telegram", ignoreCase = true) })
            assertTrue(channels.first { it.id == PingogramChannel.PrivateChats.id }.importance >= 4)
        }
}
