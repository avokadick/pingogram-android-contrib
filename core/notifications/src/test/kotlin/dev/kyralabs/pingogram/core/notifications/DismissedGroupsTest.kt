package dev.kyralabs.pingogram.core.notifications

import android.content.Context
import androidx.core.content.edit
import dev.kyralabs.pingogram.core.domain.model.ChatNotification
import dev.kyralabs.pingogram.core.domain.model.NotificationContent
import dev.kyralabs.pingogram.core.domain.model.NotificationGroup
import dev.kyralabs.pingogram.core.domain.model.NotificationGroupType
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

/** The swipes kept on the device until TDLib removes their groups ([DismissedGroups]). */
@RunWith(RobolectricTestRunner::class)
class DismissedGroupsTest {
    private val context = RuntimeEnvironment.getApplication()
    private val dismissed = DismissedGroups(context)

    @Test
    fun `a swipe holds the group back up to its notification, per account`() {
        dismissed.record(slot = 0, groupId = 7, maxNotificationId = 2)

        assertTrue(dismissed.covers(slot = 0, group(id = 7, notificationIds = listOf(1, 2))))
        assertFalse(dismissed.covers(slot = 0, group(id = 7, notificationIds = listOf(2, 3))))
        assertFalse(dismissed.covers(slot = 1, group(id = 7, notificationIds = listOf(1, 2))))
    }

    @Test
    fun `an earlier swipe never lowers a later one`() {
        dismissed.record(slot = 0, groupId = 7, maxNotificationId = 5)
        dismissed.record(slot = 0, groupId = 7, maxNotificationId = 3)

        assertTrue(dismissed.covers(slot = 0, group(id = 7, notificationIds = listOf(5))))
    }

    @Test
    fun `forgetting keeps the groups TDLib still has and the other accounts' swipes`() {
        dismissed.record(slot = 0, groupId = 7, maxNotificationId = 1)
        dismissed.record(slot = 0, groupId = 8, maxNotificationId = 1)
        dismissed.record(slot = 1, groupId = 7, maxNotificationId = 1)

        dismissed.forgetAllBut(slot = 0, keep = setOf(8))

        assertFalse(dismissed.has(slot = 0, groupId = 7))
        assertTrue(dismissed.has(slot = 0, groupId = 8))
        assertTrue(dismissed.has(slot = 1, groupId = 7))
    }

    @Test
    fun `a value of another type from some other build reads as no swipe, and is replaced by the next`() {
        context.getSharedPreferences("notification_dismissals", Context.MODE_PRIVATE).edit { putString("0:7", "2") }

        assertFalse(dismissed.covers(slot = 0, group(id = 7, notificationIds = listOf(1))))

        dismissed.record(slot = 0, groupId = 7, maxNotificationId = 2)
        assertTrue(dismissed.covers(slot = 0, group(id = 7, notificationIds = listOf(1))))
    }

    private fun group(
        id: Int,
        notificationIds: List<Int>,
    ) = NotificationGroup(
        id = id,
        type = NotificationGroupType.Messages,
        chatId = 100,
        totalCount = notificationIds.size,
        notifications =
            notificationIds
                .map {
                    ChatNotification(
                        id = it,
                        date = it.toLong(),
                        alerts = false,
                        content = NotificationContent.NewSecretChat,
                    )
                }.toImmutableList(),
    )
}
