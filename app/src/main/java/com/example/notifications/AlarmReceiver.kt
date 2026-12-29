package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getIntExtra(EXTRA_ALARM_ID, 2001)
        val label = intent.getStringExtra(EXTRA_ALARM_LABEL) ?: "Alarm"
        val isTimer = intent.getBooleanExtra(EXTRA_IS_TIMER, false)

        NotificationHelper.showNotification(
            context = context,
            channelId = NotificationHelper.CHANNEL_ALARMS,
            notificationId = alarmId,
            title = if (isTimer) "Timer Finished" else label,
            body = if (isTimer) "Your countdown timer in NEXUS has ended." else "Scheduled alarm in NEXUS."
        )
    }

    companion object {
        const val EXTRA_ALARM_ID = "extra_alarm_id"
        const val EXTRA_ALARM_LABEL = "extra_alarm_label"
        const val EXTRA_IS_TIMER = "extra_is_timer"
    }
}
