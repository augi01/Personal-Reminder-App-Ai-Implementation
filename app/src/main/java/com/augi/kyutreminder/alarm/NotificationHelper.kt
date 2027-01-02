package com.augi.kyutreminder.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.augi.kyutreminder.MainActivity
import com.augi.kyutreminder.R

// Builds the notifications for alarms.
//
// Pop-up only rule: the ringing alarm is the full screen
// pop-up, never a pop-up plus a heads-up banner. So the
// loud channel below is only the launcher. It carries the
// full screen intent that opens AlarmActivity, including
// over the lock screen. The moment AlarmActivity is
// showing, the notification is replaced under the same id
// with a quiet ongoing version on the ringing channel:
// status bar and shade only, no banner, Snooze and Done
// actions kept. If the activity fails to open, the loud
// version stays, so the alarm is never silent or hidden.
//
// Early warnings are status bar only too, on their own
// low importance channel. No banner, no sound.
//
// Ids: alarm 1001, armed note 1002, sync watcher 1003
// in SyncWatcherService, warnings 4000 plus reminder id.
object NotificationHelper {

    const val CHANNEL_ALARMS = "alarms"
    const val CHANNEL_ALARM_RINGING = "alarm_ringing"
    const val CHANNEL_WARNINGS = "warnings"
    const val CHANNEL_ARMED = "armed"
    const val CHANNEL_NEW_REMINDERS = "new_reminders"
    const val NOTIF_ID_ALARM = 1001
    const val NOTIF_ID_ARMED = 1002
    const val NOTIF_ID_WARNING_BASE = 4000
    const val NOTIF_ID_NEW_REMINDERS = 1004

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
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(alarms)

        val armed = NotificationChannel(
            CHANNEL_ARMED,
            "Alarm status",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Shows your next reminder in the status bar"
        }
        manager.createNotificationChannel(armed)

        // Quiet version of the ringing alarm, posted once
        // the alarm screen is up. Low importance means no
        // heads-up banner and no sound from the
        // notification itself. The service plays the sound.
        val ringing = NotificationChannel(
            CHANNEL_ALARM_RINGING,
            "Ringing alarm",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Quiet note while the alarm screen is showing"
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(ringing)

        // Early warnings, 1 day and 1 hour before. Status
        // bar only, so they never interrupt what I am doing.
        val warnings = NotificationChannel(
            CHANNEL_WARNINGS,
            "Upcoming reminders",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Quiet status bar notes before a deadline"
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(warnings)

        // Brand new reminders found by background sync.
        // This is the one sync note worth showing. Quiet
        // status bar only, no banner, no sound. Sync runs
        // with nothing new post nothing at all.
        val newReminders = NotificationChannel(
            CHANNEL_NEW_REMINDERS,
            "New reminders",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Quiet note when a new reminder arrives"
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
        }
        manager.createNotificationChannel(newReminders)
    }

    // The loud one. Full screen intent opens the alarm screen
    // over the lock screen and over other apps, like a clock app.
    // For this to pop up by itself, the phone must allow full
    // screen notifications for this app. Settings screen checks
    // that and sends me to the right page if it is off.
    fun showAlarmNotification(
        context: Context,
        reminderId: Long,
        title: String,
        detail: String,
        deadlineLabel: String,
        snoozeMinutes: Int,
        category: String = "Personal"
    ) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.notify(
            NOTIF_ID_ALARM,
            buildAlarmNotification(context, reminderId, title, detail, deadlineLabel, snoozeMinutes, category)
        )
    }

    // Replaces the loud alarm notification with the quiet
    // ongoing version, same id, once AlarmActivity is
    // showing. This is what removes the banner: the pop-up
    // stays, the heads-up goes. Snooze and Done actions
    // stay in the shade. Used directly when the service is
    // not running; AlarmService does the same swap through
    // startForeground when it owns the notification.
    fun downgradeAlarmNotification(
        context: Context,
        reminderId: Long,
        title: String,
        detail: String,
        deadlineLabel: String,
        snoozeMinutes: Int,
        category: String = "Personal"
    ) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.notify(
            NOTIF_ID_ALARM,
            buildAlarmNotification(
                context, reminderId, title, detail,
                deadlineLabel, snoozeMinutes, category, quiet = true
            )
        )
    }

    // Builds the alarm notification without posting it.
    // Loud version: AlarmService uses it as its foreground
    // notification, showAlarmNotification posts it directly
    // as fallback. Its full screen intent opens the alarm
    // screen, locked or not.
    // Quiet version: same notification on the low
    // importance ringing channel, no full screen intent,
    // no banner. Posted once the alarm screen is showing.
    fun buildAlarmNotification(
        context: Context,
        reminderId: Long,
        title: String,
        detail: String,
        deadlineLabel: String,
        snoozeMinutes: Int,
        category: String = "Personal",
        quiet: Boolean = false
    ): Notification {
        ensureChannels(context)

        val fullScreenIntent = Intent(context, AlarmActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminderId)
            putExtra(AlarmScheduler.EXTRA_TITLE, title)
            putExtra(AlarmScheduler.EXTRA_DETAIL, detail)
            putExtra(AlarmScheduler.EXTRA_DEADLINE_LABEL, deadlineLabel)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            putExtra(AlarmScheduler.EXTRA_CATEGORY, category)
        }
        val fullScreenPending = PendingIntent.getActivity(
            context,
            2001,
            fullScreenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(
            context,
            if (quiet) CHANNEL_ALARM_RINGING else CHANNEL_ALARMS
        )
            .setSmallIcon(R.drawable.ic_notification_kyut)
            .setLargeIcon(kyutLargeIcon(context))
            .setContentTitle(title)
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setPriority(
                if (quiet) NotificationCompat.PRIORITY_LOW
                else NotificationCompat.PRIORITY_MAX
            )
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setColor(categoryColorInt(category))
            .setSubText(category)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setAutoCancel(false)
            // Updating this notification must not alert again.
            .setOnlyAlertOnce(true)
            .setContentIntent(fullScreenPending)
        if (quiet) {
            // Screen already showing. No banner, no sound
            // from the notification. Service owns the sound.
            builder.setSilent(true)
        } else {
            // Launcher version. Full screen intent is what
            // opens AlarmActivity over the lock screen.
            builder.setFullScreenIntent(fullScreenPending, true)
        }
        return builder
            .addAction(
                R.drawable.ic_notification_kyut,
                if (snoozeMinutes < 60) "Snooze $snoozeMinutes min" else "Snooze 1 hour",
                actionPendingIntent(context, AlarmReceiver.ACTION_SNOOZE, reminderId, title, detail, deadlineLabel, snoozeMinutes, category, 2002)
            )
            .addAction(
                R.drawable.ic_notification_kyut,
                "Done",
                actionPendingIntent(context, AlarmReceiver.ACTION_DONE, reminderId, title, detail, deadlineLabel, snoozeMinutes, category, 2003)
            )
            .build()
    }

    // Early warning notification, 1 day and 1 hour before.
    // Status bar only: low importance channel, no banner,
    // no sound. Tapping it opens Tasks.
    fun showWarningNotification(context: Context, reminderId: Long, title: String, detail: String, category: String = "Personal") {
        ensureChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val openTasks = PendingIntent.getActivity(
            context,
            2100 + reminderId.toInt(),
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(AlarmScheduler.EXTRA_OPEN_SCREEN, AlarmScheduler.OPEN_TASKS)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_WARNINGS)
            .setSmallIcon(R.drawable.ic_notification_kyut)
            .setLargeIcon(kyutLargeIcon(context))
            .setContentTitle(title)
            .setContentText(detail)
            .setStyle(NotificationCompat.BigTextStyle().bigText(detail))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setColor(categoryColorInt(category))
            .setSubText(category)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSilent(true)
            .setAutoCancel(true)
            .setContentIntent(openTasks)
            .build()

        manager.notify(NOTIF_ID_WARNING_BASE + reminderId.toInt(), notification)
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
            .setSmallIcon(R.drawable.ic_notification_kyut)
            .setLargeIcon(kyutLargeIcon(context))
            .setContentTitle("Kyut Reminder")
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setColor(0xFFFF4D7E.toInt())
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setContentIntent(openApp)
            .build()

        manager.notify(NOTIF_ID_ARMED, notification)
    }

    // One quiet note when background sync imported brand
    // new reminders. Called only from background paths
    // (watcher service, wake chain, WorkManager), never
    // from app open or manual Sync now, and never when
    // nothing new arrived. Tap opens Tasks.
    fun showNewRemindersNotification(
        context: Context,
        newReminders: List<Pair<String, String>>
    ) {
        if (newReminders.isEmpty()) return
        ensureChannels(context)
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val openTasks = PendingIntent.getActivity(
            context,
            2200,
            Intent(context, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                putExtra(AlarmScheduler.EXTRA_OPEN_SCREEN, AlarmScheduler.OPEN_TASKS)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val first = newReminders.first()
        val title = if (newReminders.size == 1) {
            "New reminder, sir: " + first.first
        } else {
            newReminders.size.toString() + " new reminders, sir"
        }
        val text = if (newReminders.size == 1) {
            first.second + " reminder is set on this phone."
        } else {
            newReminders.joinToString(", ") { it.first }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_NEW_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification_kyut)
            .setLargeIcon(kyutLargeIcon(context))
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setColor(categoryColorInt(first.second))
            .setSubText(first.second)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setSilent(true)
            .setOnlyAlertOnce(true)
            .setAutoCancel(true)
            .setContentIntent(openTasks)
            .build()

        manager.notify(NOTIF_ID_NEW_REMINDERS, notification)
    }

    // Kyut mascot as a bitmap for the notification large
    // icon. MIUI notification cards show the large icon,
    // and they fell back to the default Android robot
    // when only the app icon was there. Rendering the
    // launcher drawable here puts kyut in the card even
    // if the launcher icon lookup fails. Returns null on
    // any failure, the notification still posts without it.
    fun kyutLargeIcon(context: Context): Bitmap? {
        return try {
            val drawable = ContextCompat.getDrawable(
                context, R.drawable.ic_launcher
            ) ?: return null
            val size = 192
            val bitmap = Bitmap.createBitmap(
                size, size, Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
            bitmap
        } catch (e: Exception) {
            null
        }
    }

    fun cancelAlarmNotification(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.cancel(NOTIF_ID_ALARM)
    }

    fun cancelArmedNotification(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.cancel(NOTIF_ID_ARMED)
    }

    // True if notifications are allowed for this app.
    fun notificationsEnabled(context: Context): Boolean {
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    // Android 14 and up: full screen intent needs its own permission.
    // Alarm apps usually get it, but the user can turn it off.
    // If this is false, the alarm only shows in the status bar
    // and does not pop up by itself. That was the bug I hit.
    fun canUseFullScreenIntent(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 34) return true
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        return manager.canUseFullScreenIntent()
    }

    private fun actionPendingIntent(
        context: Context,
        action: String,
        reminderId: Long,
        title: String,
        detail: String,
        deadlineLabel: String,
        snoozeMinutes: Int,
        category: String,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            this.action = action
            putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminderId)
            putExtra(AlarmScheduler.EXTRA_TITLE, title)
            putExtra(AlarmScheduler.EXTRA_DETAIL, detail)
            putExtra(AlarmScheduler.EXTRA_DEADLINE_LABEL, deadlineLabel)
            putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            putExtra(AlarmScheduler.EXTRA_CATEGORY, category)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    // Notification accent color per category, matching the
    // full screen alarm design for that category.
    private fun categoryColorInt(category: String): Int {
        return when (category) {
            "School" -> 0xFFE11D48.toInt()
            "Government" -> 0xFFD97706.toInt()
            "Company" -> 0xFF7C6CF0.toInt()
            else -> 0xFFFF4D7E.toInt()
        }
    }
}
