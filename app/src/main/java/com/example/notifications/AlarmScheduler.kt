package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.example.data.local.AlarmEntity
import com.example.data.local.TaskEntity
import java.util.Calendar
import java.util.concurrent.TimeUnit

private const val TAG = "AlarmScheduler"

class AlarmScheduler(private val context: Context) {

    fun scheduleTaskReminder(task: TaskEntity) {
        val workManager = WorkManager.getInstance(context)
        val workName = taskWorkName(task.id)
        val deadline = task.deadlineMillis
        if (task.isCompleted || !task.reminderEnabled || deadline == null) {
            workManager.cancelUniqueWork(workName)
            return
        }

        val delayMillis = deadline - System.currentTimeMillis()
        if (delayMillis <= 0L) {
            workManager.cancelUniqueWork(workName)
            return
        }

        val input = Data.Builder()
            .putLong(TaskReminderWorker.KEY_TASK_ID, task.id)
            .putString(TaskReminderWorker.KEY_TASK_TITLE, task.title)
            .putString(TaskReminderWorker.KEY_TASK_DESC, task.description)
            .build()

        val request = OneTimeWorkRequestBuilder<TaskReminderWorker>()
            .setInitialDelay(delayMillis, TimeUnit.MILLISECONDS)
            .setInputData(input)
            .build()

        workManager.enqueueUniqueWork(workName, ExistingWorkPolicy.REPLACE, request)
    }

    fun cancelTaskReminder(taskId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork(taskWorkName(taskId))
    }

    fun cancelAllTaskReminders(taskIds: List<Long>) {
        val wm = WorkManager.getInstance(context)
        taskIds.forEach { wm.cancelUniqueWork(taskWorkName(it)) }
    }

    fun scheduleRevisionReminder(topic: String, message: String, delayMinutes: Long) {
        val safeMinutes = delayMinutes.coerceAtLeast(1L)
        val input = Data.Builder()
            .putLong(TaskReminderWorker.KEY_TASK_ID, 90_000L + (topic.hashCode() and 0x7FFF))
            .putString(TaskReminderWorker.KEY_TASK_TITLE, "Study Revision: $topic")
            .putString(TaskReminderWorker.KEY_TASK_DESC, message)
            .build()

        val request = OneTimeWorkRequestBuilder<TaskReminderWorker>()
            .setInitialDelay(safeMinutes, TimeUnit.MINUTES)
            .setInputData(input)
            .build()

        val key = "nexus_revision_${topic.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_")}"
        WorkManager.getInstance(context).enqueueUniqueWork(key, ExistingWorkPolicy.REPLACE, request)
    }

    fun scheduleAlarm(alarm: AlarmEntity) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = alarmPendingIntent(alarm.id, alarm.label)
        if (!alarm.isEnabled) {
            alarmManager.cancel(pendingIntent)
            return
        }

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, alarm.hour)
            set(Calendar.MINUTE, alarm.minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (alarmManager.canScheduleExactAlarms()) {
                    alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        calendar.timeInMillis,
                        pendingIntent
                    )
                } else {
                    alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        calendar.timeInMillis,
                        pendingIntent
                    )
                }
            } else {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    calendar.timeInMillis,
                    pendingIntent
                )
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Exact alarm permission not granted, falling back to inexact alarm", e)
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                calendar.timeInMillis,
                pendingIntent
            )
        }
    }

    fun cancelAlarm(alarmId: Long) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(alarmPendingIntent(alarmId, ""))
    }

    private fun alarmPendingIntent(alarmId: Long, label: String): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            putExtra(AlarmReceiver.EXTRA_ALARM_ID, alarmId.toInt())
            putExtra(AlarmReceiver.EXTRA_ALARM_LABEL, label)
            putExtra(AlarmReceiver.EXTRA_IS_TIMER, false)
        }
        return PendingIntent.getBroadcast(
            context,
            alarmId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun taskWorkName(taskId: Long) = "nexus_task_reminder_$taskId"
}
