package com.jack.agent

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import com.jack.agent.data.local.JackDatabase
import com.jack.agent.data.local.SecurePreferences

class JackApplication : Application() {

    lateinit var database: JackDatabase
        private set

    lateinit var securePrefs: SecurePreferences
        private set

    override fun onCreate() {
        super.onCreate()
        database = JackDatabase.getInstance(this)
        securePrefs = SecurePreferences(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        val manager = getSystemService(NotificationManager::class.java) ?: return

        val taskChannel = NotificationChannel(
            CHANNEL_TASKS,
            getString(R.string.notification_channel_tasks),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Live progress and pause/cancel controls for active JACK tasks."
        }

        val approvalChannel = NotificationChannel(
            CHANNEL_APPROVALS,
            getString(R.string.notification_channel_approvals),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Alerts when JACK needs your approval before a sensitive action."
        }

        manager.createNotificationChannel(taskChannel)
        manager.createNotificationChannel(approvalChannel)
    }

    companion object {
        const val CHANNEL_TASKS = "jack_tasks"
        const val CHANNEL_APPROVALS = "jack_approvals"
    }
}
