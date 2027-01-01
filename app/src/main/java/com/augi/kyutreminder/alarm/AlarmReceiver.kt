package com.augi.kyutreminder.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

// Receives the alarm when it fires, and the Snooze and Done
// taps from the notification.
class AlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_FIRE = "com.augi.kyutreminder.ALARM_FIRE"
        const val ACTION_SNOOZE = "com.augi.kyutreminder.ALARM_SNOOZE"
        const val ACTION_DONE = "com.augi.kyutreminder.ALARM_DONE"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val title = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: "Reminder"
        val detail = intent.getStringExtra(AlarmScheduler.EXTRA_DETAIL)
            ?: "Sir, action needed."
        val snoozeMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 60)

        when (intent.action) {
            ACTION_FIRE -> {
                // Post the loud notification. Its full screen intent
                // opens AlarmActivity over lock screen and other apps.
                NotificationHelper.showAlarmNotification(context, title, detail, snoozeMinutes)
            }
            ACTION_SNOOZE -> {
                AlarmSoundPlayer.stop()
                NotificationHelper.cancelAlarmNotification(context)
                AlarmScheduler.schedule(
                    context = context,
                    triggerAtMillis = System.currentTimeMillis() + snoozeMinutes * 60_000L,
                    title = title,
                    detail = detail,
                    snoozeMinutes = snoozeMinutes
                )
            }
            ACTION_DONE -> {
                AlarmSoundPlayer.stop()
                NotificationHelper.cancelAlarmNotification(context)
                AlarmPrefs.clearNextAlarm(context)
                NotificationHelper.cancelArmedNotification(context)
            }
        }
    }
}
