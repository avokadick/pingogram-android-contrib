package dev.kyralabs.pingogram.push

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder

/**
 * The protocol's raise service (`docs/adr/0043-unifiedpush-for-foss.md`): while a distributor is bound to it, as it is
 * when it sends a message, Android counts Pingogram as in the foreground for a few seconds. Declared in the manifest
 * by its own change.
 */
class RaiseToForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder = Binder()
}
