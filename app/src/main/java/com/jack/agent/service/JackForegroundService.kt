package com.jack.agent.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.jack.agent.JackApplication
import com.jack.agent.MainActivity
import com.jack.agent.agent.AutonomousExecutor
import com.jack.agent.network.JackBackendClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Android 15/16 compliant Foreground Service hosting user-authorized task execution
 * so JACK continues working when the user switches away from the JACK app.
 */
class JackForegroundService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var executor: AutonomousExecutor? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_CANCEL -> {
                executor?.requestCancel()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_PAUSE -> {
                executor?.requestPause(true)
                updateNotification("Paused — open JACK to resume or cancel.")
                return START_NOT_STICKY
            }
            ACTION_RESUME -> {
                executor?.requestPause(false)
                updateNotification("Resuming task…")
                return START_NOT_STICKY
            }
            ACTION_START -> {
                val goal = intent.getStringExtra(EXTRA_GOAL).orEmpty().trim()
                val lang = intent.getStringExtra(EXTRA_LANGUAGE) ?: "en"
                if (goal.isEmpty()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startForeground(NOTIFICATION_ID, buildNotification("Starting: $goal"))
                launchGoal(goal, lang)
            }
        }
        return START_NOT_STICKY
    }

    private fun launchGoal(goal: String, languageCode: String) {
        val app = application as JackApplication
        val client = JackBackendClient { app.securePrefs.getBackendUrl() }
        val localExecutor = AutonomousExecutor(this, app.database, client)
        executor = localExecutor

        serviceScope.launch {
            val result = localExecutor.runTask(
                goal = goal,
                languageCode = languageCode,
                onProgress = { _, status -> updateNotification(status) }
            )
            val finalMessage = result.getOrElse { it.message ?: "Task stopped." }
            postCompletionNotification(finalMessage, result.isSuccess)
            stopSelf()
        }
    }

    private fun buildNotification(text: String): Notification {
        val openIntent = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val cancelIntent = PendingIntent.getService(
            this, 1,
            Intent(this, JackForegroundService::class.java).apply { action = ACTION_CANCEL },
            PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, JackApplication.CHANNEL_TASKS)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setContentTitle("JACK Active")
            .setContentText(text)
            .setContentIntent(openIntent)
            .setOngoing(true)
            .addAction(android.R.drawable.ic_menu_close_clear_cancel, "Stop", cancelIntent)
            .build()
    }

    private fun updateNotification(text: String) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.notify(NOTIFICATION_ID, buildNotification(text))
    }

    private fun postCompletionNotification(message: String, succeeded: Boolean) {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val openIntent = PendingIntent.getActivity(
            this, 2, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(this, JackApplication.CHANNEL_APPROVALS)
            .setSmallIcon(if (succeeded) android.R.drawable.ic_dialog_info else android.R.drawable.ic_dialog_alert)
            .setContentTitle(if (succeeded) "JACK Task Completed" else "JACK Task Stopped")
            .setContentText(message)
            .setContentIntent(openIntent)
            .setAutoCancel(true)
            .build()
        nm.notify(NOTIFICATION_ID + 1, notification)
    }

    override fun onDestroy() {
        executor?.requestCancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_START = "com.jack.agent.action.START"
        const val ACTION_PAUSE = "com.jack.agent.action.PAUSE"
        const val ACTION_RESUME = "com.jack.agent.action.RESUME"
        const val ACTION_CANCEL = "com.jack.agent.action.CANCEL"
        const val EXTRA_GOAL = "extra_goal"
        const val EXTRA_LANGUAGE = "extra_language"
        private const val NOTIFICATION_ID = 4101

        fun start(context: Context, goal: String, languageCode: String) {
            val intent = Intent(context, JackForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_GOAL, goal)
                putExtra(EXTRA_LANGUAGE, languageCode)
            }
            context.startForegroundService(intent)
        }
    }
}
