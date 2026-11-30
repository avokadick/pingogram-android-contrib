package dev.kyralabs.pingogram.core.notifications

import android.content.Context
import androidx.core.content.edit
import dev.kyralabs.pingogram.core.domain.model.ChatNotification
import dev.kyralabs.pingogram.core.domain.model.NotificationContent
import dev.kyralabs.pingogram.core.domain.model.NotificationGroup
import dev.kyralabs.pingogram.core.domain.model.NotificationGroupType
import kotlinx.collections.immutable.toImmutableList
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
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
        val otherAccounts = group(id = 7, notificationIds = listOf(1, 2))

        assertNull(dismissed.remaining(slot = 0, group(id = 7, notificationIds = listOf(1, 2))))
        assertSame(otherAccounts, dismissed.remaining(slot = 1, otherAccounts))
    }

    @Test
    fun `a swiped group keeps only its newer notifications, counted alone`() {
        dismissed.record(slot = 0, groupId = 7, maxNotificationId = 2)

        val remaining = dismissed.remaining(slot = 0, group(id = 7, notificationIds = listOf(1, 2, 3, 4)))

        assertEquals(listOf(3, 4), remaining!!.notifications.map { it.id })
        assertEquals(2, remaining.totalCount)
    }

    @Test
    fun `a group that holds nothing swiped away any more is left as it is, and its swipe forgotten`() {
        dismissed.record(slot = 0, groupId = 7, maxNotificationId = 2)
        val newer = group(id = 7, notificationIds = listOf(3, 4))

        assertSame(newer, dismissed.remaining(slot = 0, newer))
        assertFalse(dismissed.has(slot = 0, groupId = 7))
    }

    @Test
    fun `an earlier swipe never lowers a later one`() {
        dismissed.record(slot = 0, groupId = 7, maxNotificationId = 5)
        dismissed.record(slot = 0, groupId = 7, maxNotificationId = 3)

        assertNull(dismissed.remaining(slot = 0, group(id = 7, notificationIds = listOf(5))))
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

        val group = group(id = 7, notificationIds = listOf(1))
        assertSame(group, dismissed.remaining(slot = 0, group))

        dismissed.record(slot = 0, groupId = 7, maxNotificationId = 2)
        assertNull(dismissed.remaining(slot = 0, group))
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
