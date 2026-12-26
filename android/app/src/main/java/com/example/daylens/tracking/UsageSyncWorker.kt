package com.example.daylens.tracking

import android.content.Context
import androidx.work.*
import com.example.daylens.data.UsageRepository
import kotlinx.coroutines.CancellationException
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
            val request = PeriodicWorkRequestBuilder<UsageSyncWorker>(1, TimeUnit.HOURS)
                .setInitialDelay(1, TimeUnit.HOURS).build()
            work.enqueueUniquePeriodicWork("daylens-usage-sync", ExistingPeriodicWorkPolicy.UPDATE, request)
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
    ListenableWorker.Result.success()
} catch (cancelled: CancellationException) {
    throw cancelled
} catch (_: Exception) {
    ListenableWorker.Result.retry()
}
