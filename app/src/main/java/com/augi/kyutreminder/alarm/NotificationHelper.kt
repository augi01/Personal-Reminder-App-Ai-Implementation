package com.augi.kyutreminder.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.augi.kyutreminder.MainActivity

// Builds the notifications for alarms.
// One loud channel for ringing alarms, one quiet channel
// for the status bar "alarm armed" note.
object NotificationHelper {

    const val CHANNEL_ALARMS = "alarms"
    const val CHANNEL_ARMED = "armed"
    const val NOTIF_ID_ALARM = 1001
    const val NOTIF_ID_ARMED = 1002

    // Channels must exist before posting. Safe to call many times.
    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val alarms = NotificationChannel(
            CHANNEL_ALARMS,
            "Alarms",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Full screen deadline alarms"
            // Let the alarm ring even in Do Not Disturb,
            // if the user allows it in system settings.
            setBypassDnd(true)
            enableVibration(true)
        }
        manager.createNotificationChannel(alarms)

        val armed = NotificationChannel(
            CHANNEL_ARMED,
            "Alarm status",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows the next armed alarm in the status bar"
        }
        manager.createNotificationChannel(armed)
    }

    // The loud one. Full screen intent opens the alarm screen
    // over the lock screen and over other apps, like a clock app.
    fun showAlarmNotification(context: Context, title: String, detail: String, snoozeMinutes: Int) {
        ensureChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val fullScreenIntent = Intent(context, AlarmActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AlarmScheduler.EXTRA_TITLE, title)
            putExtra(AlarmScheduler.EXTRA_DETAIL, detail)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
        }
        val fullScreenPending = PendingIntent.getActivity(
            context,
            2001,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ALARMS)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            .setFullScreenIntent(fullScreenPending, true)
            .setContentIntent(fullScreenPending)
            .addAction(
                android.R.drawable.ic_lock_idle_alarm,
                if (snoozeMinutes < 60) "Snooze $snoozeMinutes min" else "Snooze 1 hour",
                actionPendingIntent(context, AlarmReceiver.ACTION_SNOOZE, title, detail, snoozeMinutes, 2002)
            )
            .addAction(
                android.R.drawable.checkbox_on_background,
                "Done",
                actionPendingIntent(context, AlarmReceiver.ACTION_DONE, title, detail, snoozeMinutes, 2003)
            )
            .build()

        manager.notify(NOTIF_ID_ALARM, notification)
    }

    // Quiet status bar note so I know an alarm is armed.
    fun showArmedNotification(context: Context, text: String) {
        ensureChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val openApp = PendingIntent.getActivity(
            context,
            2004,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ARMED)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Kyut Reminder")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setContentIntent(openApp)
            .build()

        manager.notify(NOTIF_ID_ARMED, notification)
    }

    fun cancelAlarmNotification(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.cancel(NOTIF_ID_ALARM)
    }

    fun cancelArmedNotification(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.cancel(NOTIF_ID_ARMED)
    }

    // Android 14 and up: full screen intent needs its own permission.
    // Alarm apps usually get it, but the user can turn it off.
    fun canUseFullScreenIntent(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 34) return true
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return manager.canUseFullScreenIntent()
    }

    private fun actionPendingIntent(
        context: Context,
        action: String,
        title: String,
        detail: String,
        snoozeMinutes: Int,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            this.action = action
            putExtra(AlarmScheduler.EXTRA_TITLE, title)
            putExtra(AlarmScheduler.EXTRA_DETAIL, detail)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
