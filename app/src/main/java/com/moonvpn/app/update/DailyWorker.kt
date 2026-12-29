package com.moonvpn.app.update

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.moonvpn.app.core.ConfigUpdateManager
import com.moonvpn.app.core.Prefs
import com.moonvpn.app.util.Notifier
import java.util.concurrent.TimeUnit

class DailyWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        if (Prefs.autoUpdate(ctx)) {
            runCatching { ConfigUpdateManager.refresh(ctx) }
        }
        val info = runCatching { AppUpdateChecker.check(ctx) }.getOrNull()
        if (info != null && info.version != Prefs.skippedUpdateVersion(ctx)) {
            Notifier.notifyAppUpdate(ctx, info.version)
        }
        return Result.success()
    }

    companion object {
        const val UNIQUE = "moon_daily_update"

        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<DailyWorker>(24, TimeUnit.HOURS, 15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 10, TimeUnit.MINUTES)
                .build()
            try {
                WorkManager.getInstance(ctx).enqueueUniquePeriodicWork(UNIQUE, ExistingPeriodicWorkPolicy.UPDATE, req)
            } catch (_: Exception) {
            }
        }

        fun runNow(ctx: Context) {
            val req = OneTimeWorkRequestBuilder<DailyWorker>()
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            try {
                WorkManager.getInstance(ctx).enqueue(req)
            } catch (_: Exception) {
            }
        }
    }
}
