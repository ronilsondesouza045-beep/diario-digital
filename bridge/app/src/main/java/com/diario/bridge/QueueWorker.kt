package com.diario.bridge

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/** Reenvia mensagens que falharam por falta de rede, em lotes de 15 min. */
class QueueWorker(appContext: Context, params: WorkerParameters) : Worker(appContext, params) {

    override fun doWork(): Result {
        val ctx = applicationContext
        if (!Vault.enabled(ctx)) return Result.success()

        val items = Vault.drainPending(ctx)
        if (items.isEmpty()) return Result.success()

        for (body in items) {
            if (!Telegram.send(ctx, body)) Vault.pushPending(ctx, body)
        }
        return Result.success()
    }

    companion object {
        private const val NAME = "bridge-queue"

        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<QueueWorker>(15, TimeUnit.MINUTES)
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            WorkManager.getInstance(ctx)
                .enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.UPDATE, req)
        }
    }
}
