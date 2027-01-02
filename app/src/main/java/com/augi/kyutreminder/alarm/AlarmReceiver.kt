package com.augi.kyutreminder.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.augi.kyutreminder.data.ReminderRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// Receives the alarm when it fires, and the Snooze and Done
// taps from the notification.
class AlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_FIRE = "com.augi.kyutreminder.ALARM_FIRE"
        const val ACTION_SNOOZE = "com.augi.kyutreminder.ALARM_SNOOZE"
        const val ACTION_DONE = "com.augi.kyutreminder.ALARM_DONE"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, 0L)
        val kind = intent.getStringExtra(AlarmScheduler.EXTRA_KIND)
            ?: AlarmScheduler.KIND_FULL
        val title = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: "Reminder"
        val detail = intent.getStringExtra(AlarmScheduler.EXTRA_DETAIL)
            ?: "Sir, action needed."
        val deadlineLabel = intent.getStringExtra(AlarmScheduler.EXTRA_DEADLINE_LABEL)
            ?: "Due now"
        val snoozeMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 60)
        val category = intent.getStringExtra(AlarmScheduler.EXTRA_CATEGORY) ?: "Personal"

        when (intent.action) {
            ACTION_FIRE -> {
                if (kind == AlarmScheduler.KIND_HEADS_UP) {
                    // Early warning only. Status bar note,
                    // no banner, no ringing, no takeover.
                    NotificationHelper.showWarningNotification(
                        context, reminderId, title, detail, category
                    )
                } else {
                    if (reminderId != 0L) {
                        // This ring spends any snooze that
                        // led to it, so the task stops
                        // showing "Snoozed until" while it
                        // rings. Only an arrived snooze is
                        // cleared, never a fresh one.
                        val pending = goAsync()
                        CoroutineScope(Dispatchers.IO).launch {
                            try {
                                ReminderRepository(context)
                                    .clearSnoozeIfFired(reminderId)
                            } finally {
                                pending.finish()
                            }
                        }
                    }
                    // Full alarm goes through AlarmService. The
                    // service rings and opens AlarmActivity itself,
                    // which works even when the phone is unlocked
                    // and in use. A plain full screen intent gets
                    // demoted to a banner in that case.
                    val serviceStarted = AlarmService.start(
                        context, reminderId, title, detail, deadlineLabel, snoozeMinutes, category
                    )
                    if (!serviceStarted) {
                        // Fallback if the phone refused the service:
                        // loud notification with full screen intent,
                        // plus a direct try to open the alarm screen.
                        NotificationHelper.showAlarmNotification(
                            context, reminderId, title, detail, deadlineLabel, snoozeMinutes, category
                        )
                        try {
                            context.startActivity(
                                Intent(context, AlarmActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or
                                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                                        Intent.FLAG_ACTIVITY_SINGLE_TOP)
                                    putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminderId)
                                    putExtra(AlarmScheduler.EXTRA_TITLE, title)
                                    putExtra(AlarmScheduler.EXTRA_DETAIL, detail)
                                    putExtra(AlarmScheduler.EXTRA_DEADLINE_LABEL, deadlineLabel)
                                    putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
                                    putExtra(AlarmScheduler.EXTRA_CATEGORY, category)
                                }
                            )
                        } catch (e: Exception) {
                            // Blocked by the phone. The loud notification
                            // above is still there to tap.
                        }
                    }
                }
            }
            ACTION_SNOOZE -> {
                AlarmService.stop(context)
                AlarmSoundPlayer.stop()
                NotificationHelper.cancelAlarmNotification(context)
                val untilMillis = AlarmScheduler.scheduleSnooze(
                    context = context,
                    reminderId = reminderId,
                    title = title,
                    detail = detail,
                    deadlineLabel = deadlineLabel,
                    snoozeMinutes = snoozeMinutes,
                    category = category
                )
                if (reminderId != 0L) {
                    // Save the ring time on the task so it
                    // shows "Snoozed until" in Tasks and
                    // Home, and survives a reboot.
                    val pending = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            ReminderRepository(context)
                                .snoozeById(reminderId, untilMillis)
                        } finally {
                            pending.finish()
                        }
                    }
                }
            }
            ACTION_DONE -> {
                AlarmService.stop(context)
                AlarmSoundPlayer.stop()
                NotificationHelper.cancelAlarmNotification(context)
                if (reminderId != 0L) {
                    // Mark done in the database. goAsync keeps the
                    // receiver alive while the database writes.
                    val pending = goAsync()
                    CoroutineScope(Dispatchers.IO).launch {
                        try {
                            ReminderRepository(context).markDoneById(reminderId)
                        } finally {
                            pending.finish()
                        }
                    }
                }
            }
        }
    }
}
