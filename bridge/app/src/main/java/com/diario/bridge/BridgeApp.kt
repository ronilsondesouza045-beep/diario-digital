package com.diario.bridge

import android.app.Application

class BridgeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        QueueWorker.schedule(this)
    }
}
