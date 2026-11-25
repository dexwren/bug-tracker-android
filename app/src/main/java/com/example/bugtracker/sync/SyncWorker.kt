package com.example.bugtracker.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.bugtracker.ServiceLocator
import com.example.bugtracker.data.repository.SyncOutcome

/**
 * Runs one push/pull pass. Returning Result.retry() hands the timing to WorkManager,
 * which waits (exponential backoff) and re-runs the job, even after process death or reboot.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val repository = ServiceLocator.repository(applicationContext)
        return when (repository.sync()) {
            SyncOutcome.SUCCESS -> Result.success()
            SyncOutcome.FAILED -> Result.failure()      // 4xx: rows keep lastSyncError for the UI
            SyncOutcome.RETRY ->
                if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val MAX_ATTEMPTS = 8
    }
}
