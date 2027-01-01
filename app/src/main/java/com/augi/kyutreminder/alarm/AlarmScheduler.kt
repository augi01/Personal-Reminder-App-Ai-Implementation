package com.augi.kyutreminder.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.augi.kyutreminder.MainActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Schedules exact alarms with AlarmManager.
// setAlarmClock is the strongest kind, the same one clock apps use.
// It fires through Doze and shows the alarm icon in the status bar.
object AlarmScheduler {

    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_DETAIL = "extra_detail"
    const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"

    private const val REQUEST_CODE = 3001

    // Android 12 and up: exact alarms need permission.
    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val manager = context.getSystemService(AlarmManager::class.java) ?: return false
        return manager.canScheduleExactAlarms()
    }

    // Test alarm fires in 10 seconds. Snooze is 1 minute for
    // the test so I do not wait an hour while checking.
    fun scheduleTestAlarm(context: Context) {
        schedule(
            context = context,
            triggerAtMillis = System.currentTimeMillis() + 10_000L,
            title = "Test alarm, sir",
            detail = "This is the Kyut Reminder test. Sound, vibration, and full screen should all be working.",
            snoozeMinutes = 1
        )
    }

    fun schedule(
        context: Context,
        triggerAtMillis: Long,
        title: String,
        detail: String,
        snoozeMinutes: Int = 60
    ) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return

        val fireIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_FIRE
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_DETAIL, detail)
            putExtra(EXTRA_SNOOZE_MINUTES, snoozeMinutes)
        }
        val firePending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            fireIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Tapping the status bar alarm icon opens the app.
        val showIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE + 1,
            Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        try {
            manager.setAlarmClock(
                AlarmManager.AlarmClockInfo(triggerAtMillis, showIntent),
                firePending
            )
        } catch (e: SecurityException) {
            // Fallback if exact alarm permission was taken away.
            manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                firePending
            )
        }

        // Save it so BootReceiver can restore it after a restart.
        AlarmPrefs.saveNextAlarm(context, triggerAtMillis, title)

        val timeText = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(triggerAtMillis))
        NotificationHelper.showArmedNotification(context, "Next alarm $timeText. $title")
    }

    fun cancel(context: Context) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val fireIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_FIRE
        }
        val firePending = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            fireIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        manager.cancel(firePending)
        AlarmPrefs.clearNextAlarm(context)
        NotificationHelper.cancelArmedNotification(context)
    }
}
