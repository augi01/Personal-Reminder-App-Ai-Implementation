package com.augi.kyutreminder.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.augi.kyutreminder.MainActivity
import com.augi.kyutreminder.data.Reminder
import com.augi.kyutreminder.data.ReminderFormat

// Schedules exact alarms with AlarmManager.
// setAlarmClock is the strongest kind, the same one clock apps use.
// It fires through Doze and shows the alarm icon in the status bar.
//
// Every reminder gets its own request codes from its id,
// so alarms do not overwrite each other:
// id * 10 + 0 = due alarm, +1 = 1 day before, +2 = 1 hour before.
object AlarmScheduler {

    const val EXTRA_TITLE = "extra_title"
    const val EXTRA_DETAIL = "extra_detail"
    const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"
    const val EXTRA_REMINDER_ID = "extra_reminder_id"
    const val EXTRA_KIND = "extra_kind"
    const val EXTRA_DEADLINE_LABEL = "extra_deadline_label"
    const val EXTRA_OPEN_SCREEN = "extra_open_screen"
    const val EXTRA_CATEGORY = "extra_category"

    // What kind of alarm fired. Full takes over the screen.
    // Heads up is the old name for the quiet warning kind:
    // status bar only now, no banner, no sound.
    const val KIND_FULL = "full"
    const val KIND_HEADS_UP = "heads_up"

    // Alarm styles saved in the database.
    const val STYLE_FULL = "full"
    const val STYLE_NORMAL = "normal"

    const val OPEN_TASKS = "tasks"

    private const val TEST_REQUEST_CODE = 3001
    private const val DAY_MILLIS = 24 * 60 * 60 * 1000L
    private const val HOUR_MILLIS = 60 * 60 * 1000L

    // Android 12 and up: exact alarms need permission.
    fun canScheduleExact(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < 31) return true
        val manager = context.getSystemService(AlarmManager::class.java) ?: return false
        return manager.canScheduleExactAlarms()
    }

    // Test alarm fires in 10 seconds. Snooze is 1 minute for
    // the test so I do not wait an hour while checking.
    fun scheduleTestAlarm(context: Context) {
        scheduleOne(
            context = context,
            requestCode = TEST_REQUEST_CODE,
            triggerAtMillis = System.currentTimeMillis() + 10_000L,
            reminderId = 0L,
            kind = KIND_FULL,
            title = "Test alarm, sir",
            detail = "This is the Kyut Reminder test. Sound, vibration, and full screen should all be working.",
            deadlineLabel = "Test\n10 seconds",
            snoozeMinutes = 1,
            category = "Personal"
        )
        NotificationHelper.showArmedNotification(context, "Test alarm in 10 seconds, sir.")
    }

    // Arms everything for one reminder: the due alarm, plus
    // quiet warnings 1 day and 1 hour before, if those
    // times are still in the future. A snoozed reminder
    // arms its main alarm at the snooze ring time instead
    // of the due time, so reboot and sync re-arms keep the
    // snooze instead of losing it.
    fun scheduleReminder(context: Context, reminder: Reminder) {
        val now = System.currentTimeMillis()
        if (reminder.done) return
        val snoozedUntil = reminder.snoozedUntilMillis
        val snoozeArmed = snoozedUntil != null && snoozedUntil > now
        if (!snoozeArmed && reminder.dueAtMillis <= now) return

        val base = requestBase(reminder.id)
        val deadlineLabel = ReminderFormat.deadlineCardLabel(reminder.dueAtMillis)

        if (snoozeArmed) {
            // Snooze ring. Same request code as the due
            // alarm, full screen like the alarm I snoozed.
            // snoozedUntil is not null here, checked above.
            scheduleOne(
                context = context,
                requestCode = base,
                triggerAtMillis = snoozedUntil ?: now,
                reminderId = reminder.id,
                kind = KIND_FULL,
                title = reminder.title,
                detail = reminder.detail,
                deadlineLabel = deadlineLabel,
                snoozeMinutes = 60,
                category = reminder.category
            )
        } else {
            // Main alarm at the due time. Full screen style
            // takes over the phone, normal style only puts
            // a quiet note in the status bar.
            scheduleOne(
                context = context,
                requestCode = base,
                triggerAtMillis = reminder.dueAtMillis,
                reminderId = reminder.id,
                kind = if (reminder.alarmStyle == STYLE_FULL) KIND_FULL else KIND_HEADS_UP,
                title = reminder.title,
                detail = reminder.detail,
                deadlineLabel = deadlineLabel,
                snoozeMinutes = 60,
                category = reminder.category
            )
        }

        // Early warnings, so I start days ahead, not last minute.
        val dayBefore = reminder.dueAtMillis - DAY_MILLIS
        if (dayBefore > now) {
            scheduleOne(
                context = context,
                requestCode = base + 1,
                triggerAtMillis = dayBefore,
                reminderId = reminder.id,
                kind = KIND_HEADS_UP,
                title = "Tomorrow: " + reminder.title,
                detail = reminder.detail + " Due " + ReminderFormat.fullLabel(reminder.dueAtMillis) + ".",
                deadlineLabel = deadlineLabel,
                snoozeMinutes = 60,
                category = reminder.category
            )
        }
        val hourBefore = reminder.dueAtMillis - HOUR_MILLIS
        if (hourBefore > now) {
            scheduleOne(
                context = context,
                requestCode = base + 2,
                triggerAtMillis = hourBefore,
                reminderId = reminder.id,
                kind = KIND_HEADS_UP,
                title = "In 1 hour: " + reminder.title,
                detail = reminder.detail + " Due " + ReminderFormat.timeLabel(reminder.dueAtMillis) + ".",
                deadlineLabel = deadlineLabel,
                snoozeMinutes = 60,
                category = reminder.category
            )
        }

        NotificationHelper.showArmedNotification(
            context,
            if (snoozeArmed && snoozedUntil != null) {
                ReminderFormat.snoozedLabel(snoozedUntil) + ". " + reminder.title
            } else {
                "Next alarm " + ReminderFormat.fullLabel(reminder.dueAtMillis) +
                    ". " + reminder.title
            }
        )
    }

    // Snooze puts the same alarm back a little later.
    // It reuses the due request code so it replaces, not
    // stacks. Returns the ring time so the caller can
    // save the exact same time on the task.
    fun scheduleSnooze(
        context: Context,
        reminderId: Long,
        title: String,
        detail: String,
        deadlineLabel: String,
        snoozeMinutes: Int,
        category: String = "Personal"
    ): Long {
        val code = if (reminderId == 0L) TEST_REQUEST_CODE else requestBase(reminderId)
        val triggerAtMillis = System.currentTimeMillis() + snoozeMinutes * 60_000L
        scheduleOne(
            context = context,
            requestCode = code,
            triggerAtMillis = triggerAtMillis,
            reminderId = reminderId,
            kind = KIND_FULL,
            title = title,
            detail = detail,
            deadlineLabel = deadlineLabel,
            snoozeMinutes = snoozeMinutes,
            category = category
        )
        return triggerAtMillis
    }

    // Cancels the due alarm and both early warnings.
    fun cancelReminder(context: Context, reminderId: Long) {
        if (reminderId == 0L) return
        val manager = context.getSystemService(AlarmManager::class.java) ?: return
        val base = requestBase(reminderId)
        for (offset in 0..2) {
            manager.cancel(firePendingIntent(context, base + offset, emptyFireIntent(context)))
        }
    }

    private fun requestBase(reminderId: Long): Int {
        // Ids are small in a personal app, this stays in Int range.
        return 10000 + (reminderId.toInt() * 10)
    }

    private fun emptyFireIntent(context: Context): Intent {
        return Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_FIRE
        }
    }

    private fun firePendingIntent(context: Context, requestCode: Int, intent: Intent): PendingIntent {
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun scheduleOne(
        context: Context,
        requestCode: Int,
        triggerAtMillis: Long,
        reminderId: Long,
        kind: String,
        title: String,
        detail: String,
        deadlineLabel: String,
        snoozeMinutes: Int,
        category: String = "Personal"
    ) {
        val manager = context.getSystemService(AlarmManager::class.java) ?: return

        val fireIntent = Intent(context, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_FIRE
            putExtra(EXTRA_REMINDER_ID, reminderId)
            putExtra(EXTRA_KIND, kind)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_DETAIL, detail)
            putExtra(EXTRA_DEADLINE_LABEL, deadlineLabel)
            putExtra(EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            putExtra(EXTRA_CATEGORY, category)
        }
        val firePending = firePendingIntent(context, requestCode, fireIntent)

        // Tapping the status bar alarm icon opens the app.
        val showIntent = PendingIntent.getActivity(
            context,
            requestCode + 5,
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
    }
}
