package dev.kyralabs.pingogram.push

import android.app.BroadcastOptions
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.ACTION_REGISTER
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.DUMMY_APP
import dev.kyralabs.pingogram.push.UnifiedPushProtocol.EXTRA_PI
import javax.inject.Inject

/**
 * [DistributorChannel] through Android: distributors are the apps with an exported receiver for the protocol's
 * `REGISTER` (Android 11+ lists them through the manifest's `<queries>`), and every broadcast names its package. A
 * registration identifies Pingogram from Android 14 by sharing its identity with the broadcast, before by an immutable
 * `PendingIntent` whose creator the distributor reads.
 */
class AndroidDistributorChannel
    @Inject
    internal constructor(
        @param:ApplicationContext private val context: Context,
    ) : DistributorChannel {
        override fun installed(): List<String> {
            val intent = Intent(ACTION_REGISTER)
            val receivers =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    context.packageManager.queryBroadcastReceivers(intent, PackageManager.ResolveInfoFlags.of(0))
                } else {
                    // The only form below Android 13, deprecated from it.
                    @Suppress("DEPRECATION")
                    context.packageManager.queryBroadcastReceivers(intent, 0)
                }
            return receivers
                .map { it.activityInfo }
                .filter { it.exported && it.packageName != context.packageName }
                .map { it.packageName }
                .distinct()
        }

        override fun send(
            distributor: String,
            action: String,
            extras: Map<String, String>,
            identify: Boolean,
        ) {
            val intent = Intent(action).setPackage(distributor)
            extras.forEach { (name, value) -> intent.putExtra(name, value) }
            when {
                !identify -> {
                    context.sendBroadcast(intent)
                }

                Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                    val options = BroadcastOptions.makeBasic().setShareIdentityEnabled(true)
                    context.sendBroadcast(intent, null, options.toBundle())
                }

                else -> {
                    val identity =
                        PendingIntent.getBroadcast(context, 0, Intent(DUMMY_APP), PendingIntent.FLAG_IMMUTABLE)
                    context.sendBroadcast(intent.putExtra(EXTRA_PI, identity))
                }
            }
        }
    }
