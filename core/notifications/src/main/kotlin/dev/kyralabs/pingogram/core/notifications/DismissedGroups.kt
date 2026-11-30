package dev.kyralabs.pingogram.core.notifications

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.kyralabs.pingogram.core.domain.model.NotificationGroup
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The notification groups the user swiped away, up to which notification, until TDLib has removed them: a swipe reaches
 * TDLib only once [NotificationActionWorker] has waited for it, and meanwhile TDLib still counts the group as active. A
 * cold start for the swipe restores it with every other group, and it must not come back ([NotificationRenderer]).
 *
 * [NotificationActionReceiver] records the swipe before anything waits; the renderer holds the group back until it has
 * a newer notification, and forgets it once TDLib no longer has it. Kept on this device, in a file of its own.
 */
@Singleton
internal class DismissedGroups
    @Inject
    constructor(
        @ApplicationContext context: Context,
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

        /** Whether the user swiped [group] of the account in [slot] away with all it shows now. */
        fun covers(
            slot: Int,
            group: NotificationGroup,
        ): Boolean {
            val dismissed = read(key(slot, group.id)) ?: return false
            return group.notifications.maxOf { it.id } <= dismissed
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
