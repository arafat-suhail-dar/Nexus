package com.example.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.data.local.UserPreferencesRepository
import kotlinx.coroutines.flow.first

class TaskReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = UserPreferencesRepository(applicationContext).settingsFlow.first()
        if (!prefs.taskNotificationsEnabled) return Result.success()

        val taskId = inputData.getLong(KEY_TASK_ID, 0L)
        val title = inputData.getString(KEY_TASK_TITLE) ?: "Task reminder"
        val description = inputData.getString(KEY_TASK_DESC).orEmpty()
            .ifBlank { "This task is due now in NEXUS." }

        NotificationHelper.showNotification(
            context = applicationContext,
            channelId = NotificationHelper.CHANNEL_TASKS,
            notificationId = (taskId.toInt() and 0x7FFFF) + 10000,
            title = title,
            body = description
        )
        return Result.success()
    }

    companion object {
        const val KEY_TASK_ID = "task_id"
        const val KEY_TASK_TITLE = "task_title"
        const val KEY_TASK_DESC = "task_desc"
    }
}
