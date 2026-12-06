package com.trophytracker.app.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.trophytracker.app.container
import com.trophytracker.app.data.SyncStatus
import com.trophytracker.app.widget.TrophyWidgetProvider
import java.util.concurrent.TimeUnit

/** Refreshes trophy data in the background so the widget and the app open on fresh numbers. */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val container = applicationContext.container
        val repo = container.repository
        repo.loadCache()
        if (repo.snapshot.value?.isDemo == true) return Result.success()
        repo.sync(includeHistory = true)
        TrophyWidgetProvider.updateAll(applicationContext, repo.snapshot.value)
        return when (val status = repo.status.value) {
            is SyncStatus.Failed -> if (status.sessionExpired) Result.failure() else Result.retry()
            else -> Result.success()
        }
    }

    companion object {
        private const val NAME = "trophy-sync"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<SyncWorker>(3, TimeUnit.HOURS)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(NAME, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun cancel(context: Context) {
            WorkManager.getInstance(context).cancelUniqueWork(NAME)
        }
    }
}
