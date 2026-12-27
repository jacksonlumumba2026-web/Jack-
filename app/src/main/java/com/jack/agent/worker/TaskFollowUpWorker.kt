package com.jack.agent.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.jack.agent.JackApplication
import com.jack.agent.network.JackBackendClient

/**
 * WorkManager worker for safe, periodic backend health checks and resumable follow-ups
 * without abusing foreground services or battery-draining wake locks.
 */
class TaskFollowUpWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? JackApplication ?: return Result.failure()
        val client = JackBackendClient { app.securePrefs.getBackendUrl() }
        val health = client.checkHealth()
        return if (health.isSuccess) Result.success() else Result.retry()
    }
}
