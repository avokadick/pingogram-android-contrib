package dev.kyralabs.pingogram.core.notifications

import android.app.Notification
import android.app.NotificationManager
import androidx.core.app.NotificationCompat
import androidx.work.Configuration
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import dev.kyralabs.pingogram.core.tdlib.AuthState
import dev.kyralabs.pingogram.core.testing.NotificationFixtures.messageNotification
import dev.kyralabs.pingogram.core.testing.NotificationFixtures.notificationGroup
import dev.kyralabs.pingogram.core.testing.NotificationFixtures.updateActiveNotifications
import dev.kyralabs.pingogram.core.testing.NotificationFixtures.updateNotificationGroup
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.chat
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.message
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.messageText
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.updateNewChat
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.updateUser
import dev.kyralabs.pingogram.core.testing.TdApiFixtures.user
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

/**
 * Notifications the user swiped away ([DismissedGroups]): from Android's delete intent to the next process, which
 * Android starts for the broadcast and whose TDLib restores the groups it still counts as active before the Dismiss
 * reaches it, to the group's next message.
 */
@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalCoroutinesApi::class)
class SwipedNotificationsTest {
    @Before
    fun setUp() {
        // The receiver enqueues the Dismiss's work; no worker runs it here, so it never reaches TDLib.
        val configuration = Configuration.Builder().setExecutor(SynchronousExecutor()).build()
        WorkManagerTestInitHelper.initializeTestWorkManager(RuntimeEnvironment.getApplication(), configuration)
    }

    @Test
    fun `a group swiped away before TDLib restores it is not posted again`() =
        runTest {
            val earlier = started(NotificationsHarness(this))
            earlier.client.emit(updateActiveNotifications(group(7, chatId = 100, 1, 2), group(8, chatId = 300, 3)))
            settle()
            val swiped = checkNotNull(earlier.posted(7))
            // Android takes the notification away and sends its delete intent to the receiver.
            earlier.context.getSystemService(NotificationManager::class.java).cancel("group", 7)
            NotificationActionReceiver().onReceive(earlier.context, shadowOf(swiped.deleteIntent).savedIntent)

            // The process started for the broadcast: TDLib restores group 7 too.
            val next = started(NotificationsHarness(this))
            next.client.emit(updateActiveNotifications(group(7, chatId = 100, 1, 2), group(8, chatId = 300, 3)))
            settle()

            assertNull(next.posted(7))
            assertNotNull(next.posted(8))
        }

    @Test
    fun `a swiped group shows again with its newer notifications only`() =
        runTest {
            val harness = NotificationsHarness(this)
            harness.dismissed.record(slot = 0, groupId = 7, maxNotificationId = 1)
            started(harness)
            val swiped = messageNotification(id = 1, message = message(id = 1, content = messageText("Swiped")))
            harness.client.emit(
                updateActiveNotifications(notificationGroup(groupId = 7, chatId = 100, notifications = listOf(swiped))),
            )
            runCurrent()
            assertNull(harness.posted(7))

            // A new message before TDLib heard of the swipe: the group holds both.
            val newer = messageNotification(id = 3, message = message(id = 3, content = messageText("Newer")))
            harness.client.emit(updateNotificationGroup(groupId = 7, chatId = 100, added = listOf(newer)))
            runCurrent()

            assertEquals(listOf("Newer"), harness.posted(7)!!.messages().map { it.text.toString() })
            assertTrue(harness.dismissed.has(slot = 0, groupId = 7))

            // The swipe reaches TDLib, which removes the swiped one: nothing is held back any more.
            harness.client.emit(updateNotificationGroup(groupId = 7, chatId = 100, removed = listOf(1), totalCount = 1))
            runCurrent()

            assertEquals(listOf("Newer"), harness.posted(7)!!.messages().map { it.text.toString() })
            assertFalse(harness.dismissed.has(slot = 0, groupId = 7))
        }

    /** A logged-in account with Ada (user 42) and her chats 100 and 300. */
    private suspend fun TestScope.started(harness: NotificationsHarness): NotificationsHarness {
        harness.client.authState.value = AuthState.Ready
        harness.renderer.start()
        runCurrent()
        harness.client.emit(updateUser(user(id = 42, firstName = "Ada", lastName = "Lovelace")))
        listOf(100L, 300L).forEach { harness.client.emit(updateNewChat(chat(id = it, title = "Chat $it"))) }
        runCurrent()
        return harness
    }

    /** Runs what is due, and the restored groups posted one after another. */
    private fun TestScope.settle() {
        runCurrent()
        repeat(GROUPS) {
            advanceTimeBy(AccountNotificationRenderer.RESTORED_POST_SPACING)
            runCurrent()
        }
    }

    /** Group [groupId] of chat [chatId], with a message for each notification of [ids]. */
    private fun group(
        groupId: Int,
        chatId: Long,
        vararg ids: Int,
    ) = notificationGroup(
        groupId,
        chatId,
        notifications = ids.map { messageNotification(id = it, message = message(id = it.toLong(), chatId = chatId)) },
    )

    private fun Notification.messages() =
        checkNotNull(NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(this)).messages

    private companion object {
        /** The most groups a test restores. */
        const val GROUPS = 2
    }
}
