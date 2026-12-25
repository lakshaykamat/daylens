package com.example.daylens.tracking

import android.content.Context
import androidx.work.*
import com.example.daylens.data.UsageRepository
import com.example.daylens.cloud.CloudSync
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

/** Refreshes the local usage history when Android allows background work. */
class UsageSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = refreshUsage(applicationContext)

    companion object {
        fun schedule(context: Context) {
            val work = WorkManager.getInstance(context)
            // Retire work scheduled by versions that supported limits.
            work.cancelUniqueWork("daylens-limits")
            work.cancelUniqueWork("daylens-next-limit-check")
            val request = PeriodicWorkRequestBuilder<UsageSyncWorker>(15, TimeUnit.MINUTES).build()
            work.enqueueUniquePeriodicWork("daylens-usage-sync", ExistingPeriodicWorkPolicy.KEEP, request)
        }
    }
}

// Previously scheduled WorkManager requests can still reference this class.
class LimitWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = refreshUsage(applicationContext)
}

private suspend fun refreshUsage(context: Context): ListenableWorker.Result = try {
    val repo = UsageRepository(context)
    if (repo.hasAccess()) repo.sync()
    if (repo.preferences.values.first().cloudEnabled) CloudSync.request(context, replace = true)
    ListenableWorker.Result.success()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    ListenableWorker.Result.retry()
}
