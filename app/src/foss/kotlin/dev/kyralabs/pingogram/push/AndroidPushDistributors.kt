package dev.kyralabs.pingogram.push

import android.content.Context
import android.content.pm.PackageManager
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.kyralabs.pingogram.core.domain.repository.PushDistributor
import dev.kyralabs.pingogram.core.domain.repository.PushDistributors
import javax.inject.Inject

/** [PushDistributors] as Android lists them ([DistributorChannel]), each named as the launcher names it. */
class AndroidPushDistributors
    @Inject
    internal constructor(
        @param:ApplicationContext private val context: Context,
        private val channel: DistributorChannel,
    ) : PushDistributors {
        override fun installed(): List<PushDistributor> =
            channel.installed().map { packageName -> PushDistributor(packageName, labelOf(packageName)) }

        private fun labelOf(packageName: String): String =
            try {
                context.packageManager
                    .getApplicationLabel(context.packageManager.getApplicationInfo(packageName, 0))
                    .toString()
            } catch (_: PackageManager.NameNotFoundException) {
                packageName
            }
    }
