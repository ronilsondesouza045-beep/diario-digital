package com.diario.bridge

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.service.notification.NotificationListenerService
import android.util.Log

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(ctx: Context, intent: Intent?) {
        if (Build.VERSION.SDK_INT >= 24) {
            runCatching {
                NotificationListenerService.requestRebind(
                    ComponentName(ctx, NotifyListener::class.java)
                )
            }.onFailure { Log.w("bridge:boot", it.message ?: "rebind") }
        }
        QueueWorker.schedule(ctx)
    }
}
