package dev.kyralabs.pingogram.pushtest

import android.app.Service
import android.content.Intent
import android.os.Binder
import android.os.IBinder

/** The protocol's raise service: while a distributor is bound to it, Android counts Pingogram as in the foreground. */
class RaiseToForegroundService : Service() {
    override fun onBind(intent: Intent?): IBinder = Binder()
}
