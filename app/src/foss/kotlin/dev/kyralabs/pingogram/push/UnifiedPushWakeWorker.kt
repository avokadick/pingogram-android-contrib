package dev.kyralabs.pingogram.push

import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.ForegroundInfo
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.kyralabs.pingogram.R
import dev.kyralabs.pingogram.core.domain.repository.AccountGraphs
import dev.kyralabs.pingogram.core.notifications.PingogramChannel
import javax.inject.Inject

/**
 * Lets an account woken by a push catch up after the receiver's own time ran out ([UnifiedPushWake]): expedited work,
 * which runs at once (as a foreground service before Android 12, with a silent notification). One per account at a
 * time; a push while it runs leaves it running.
 */
@HiltWorker
class UnifiedPushWakeWorker
    @AssistedInject
    internal constructor(
        @Assisted context: Context,
        @Assisted parameters: WorkerParameters,
        private val graphs: AccountGraphs,
    ) : CoroutineWorker(context, parameters) {
        override suspend fun doWork(): Result {
            val slot = inputData.getInt(KEY_SLOT, -1)
            val account = graphs.repositories(slot)?.pushRepository() ?: return Result.failure()
            return if (account.catchUp(UnifiedPushWake.WORK_TIME)) Result.success() else Result.failure()
        }

        override suspend fun getForegroundInfo(): ForegroundInfo {
            val slot = inputData.getInt(KEY_SLOT, 0)
            val notification =
                NotificationCompat
                    .Builder(applicationContext, PingogramChannel.Other.idFor(slot))
                    .setSmallIcon(dev.kyralabs.pingogram.core.notifications.R.drawable.ic_notification)
                    .setContentTitle(applicationContext.getString(R.string.unified_push_checking))
                    .setSilent(true)
                    .build()
            return ForegroundInfo(FOREGROUND_ID, notification)
        }

        internal companion object {
            const val KEY_SLOT = "slot"

            /** The id of [getForegroundInfo]'s notification, apart from the conversations' tagged ones. */
            const val FOREGROUND_ID = 2
        }
    }

/** Enqueues [UnifiedPushWakeWorker] for an account. */
class UnifiedPushWakeWork
    @Inject
    internal constructor(
        @param:ApplicationContext private val context: Context,
    ) {
        fun enqueue(slot: Int) {
            val request =
                OneTimeWorkRequestBuilder<UnifiedPushWakeWorker>()
                    .setInputData(workDataOf(UnifiedPushWakeWorker.KEY_SLOT to slot))
                    .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
                    .build()
            WorkManager
                .getInstance(
                    context,
                ).enqueueUniqueWork("unified_push_wake_$slot", ExistingWorkPolicy.KEEP, request)
        }
    }
