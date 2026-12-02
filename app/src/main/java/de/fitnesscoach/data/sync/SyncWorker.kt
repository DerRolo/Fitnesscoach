package de.fitnesscoach.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import de.fitnesscoach.FitnessApp

class SyncWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val c = (applicationContext as FitnessApp).container
        return when (val r = c.sync.sync()) {
            is SyncManager.Result.Error -> if (r.retry && runAttemptCount < 5) Result.retry() else Result.failure()
            else -> Result.success()
        }
    }
}
