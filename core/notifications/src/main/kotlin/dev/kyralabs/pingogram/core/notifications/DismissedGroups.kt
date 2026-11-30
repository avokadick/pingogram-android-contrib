package dev.kyralabs.pingogram.core.notifications

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dev.kyralabs.pingogram.core.domain.model.NotificationGroup
import kotlinx.collections.immutable.toImmutableList

/**
 * The notification groups the user swiped away, up to which notification, until TDLib has removed them: a swipe reaches
 * TDLib only once [NotificationActionWorker] has waited for it, and meanwhile TDLib still counts the group as active. A
 * cold start for the swipe restores it with every other group, and it must not come back ([NotificationRenderer]).
 *
 * [NotificationActionReceiver] records the swipe before anything waits; the renderer shows only the group's newer
 * notifications, none until it has one, and forgets the swipe once TDLib no longer holds what was swiped away. Kept
 * on this device, in a file of its own, which every instance shares.
 */
internal class DismissedGroups(
    context: Context,
) {
    private val preferences: SharedPreferences = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** Group [groupId] of the account in [slot] was swiped away showing notifications up to [maxNotificationId]. */
    fun record(
        slot: Int,
        groupId: Int,
        maxNotificationId: Int,
    ) {
        val known = read(key(slot, groupId)) ?: Int.MIN_VALUE
        preferences.edit { putInt(key(slot, groupId), maxOf(known, maxNotificationId)) }
    }

    /**
     * [group] of the account in [slot] without the notifications the user swiped away: null when it has none newer,
     * the same group when it holds none of them, nothing swiped or TDLib removed them, which forgets the swipe.
     */
    fun remaining(
        slot: Int,
        group: NotificationGroup,
    ): NotificationGroup? {
        val dismissed = read(key(slot, group.id)) ?: return group
        val newer = group.notifications.filter { it.id > dismissed }
        return when (newer.size) {
            0 -> null

            group.notifications.size -> group.also { forget(slot, group.id) }

            // Every swiped notification is older than these: they are all the group has left to show.
            else -> group.copy(totalCount = newer.size, notifications = newer.toImmutableList())
        }
    }

    /** Whether anything of group [groupId] of the account in [slot] is held back. */
    fun has(
        slot: Int,
        groupId: Int,
    ): Boolean = preferences.contains(key(slot, groupId))

    /** Forgets the swipe of group [groupId] in [slot]: TDLib removed the group, or it has a newer notification. */
    fun forget(
        slot: Int,
        groupId: Int,
    ) {
        if (has(slot, groupId)) preferences.edit { remove(key(slot, groupId)) }
    }

    /** Forgets every swipe in [slot] but those of [keep]: the groups TDLib has after restoring them, or none. */
    fun forgetAllBut(
        slot: Int,
        keep: Set<Int> = emptySet(),
    ) {
        val prefix = "$slot$SEPARATOR"
        val gone =
            preferences.all.keys.filter { key ->
                key.startsWith(prefix) && key.removePrefix(prefix).toIntOrNull() !in keep
            }
        if (gone.isNotEmpty()) preferences.edit { gone.forEach(::remove) }
    }

    // A value of another type, written by some other build, counts as none rather than failing the read.
    private fun read(key: String): Int? =
        try {
            if (preferences.contains(key)) preferences.getInt(key, 0) else null
        } catch (_: ClassCastException) {
            null
        }

    private fun key(
        slot: Int,
        groupId: Int,
    ) = "$slot$SEPARATOR$groupId"

    private companion object {
        const val FILE = "notification_dismissals"
        const val SEPARATOR = ":"
    }
}
