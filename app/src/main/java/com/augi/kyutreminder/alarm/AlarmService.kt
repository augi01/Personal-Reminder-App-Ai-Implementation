package com.augi.kyutreminder.alarm

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.content.ContextCompat

// Foreground service that rings a full screen alarm.
//
// Why a service: when the phone is unlocked and in use,
// Android demotes a full screen intent notification to a
// heads up banner, and a broadcast receiver is not allowed
// to open an activity from the background. A foreground
// service is allowed to open the alarm screen, so the alarm
// takes the whole screen whether the phone is locked or
// unlocked and in use. MIUI still needs its pop-up window
// permission, which is granted in phone settings.
//
// The service owns the sound and vibration while ringing.
// AlarmActivity only shows the screen and the buttons.
class AlarmService : Service() {

    companion object {
        // Starts the ringing service. Returns false if the
        // phone refused, so the receiver can fall back to
        // the notification only path.
        fun start(
            context: Context,
            reminderId: Long,
            title: String,
            detail: String,
            deadlineLabel: String,
            snoozeMinutes: Int
        ): Boolean {
            val intent = Intent(context, AlarmService::class.java).apply {
                putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminderId)
                putExtra(AlarmScheduler.EXTRA_TITLE, title)
                putExtra(AlarmScheduler.EXTRA_DETAIL, detail)
                putExtra(AlarmScheduler.EXTRA_DEADLINE_LABEL, deadlineLabel)
                putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            }
            return try {
                // minSdk is 26, so startForegroundService always exists.
                ContextCompat.startForegroundService(context, intent)
                true
            } catch (e: Exception) {
                // Foreground service start not allowed right now.
                // Caller falls back to notification plus direct try.
                false
            }
        }

        // Stops ringing. Safe to call when not running.
        fun stop(context: Context) {
            try {
                context.stopService(Intent(context, AlarmService::class.java))
            } catch (e: Exception) {
                // Nothing running. Fine.
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent == null) {
            // Restarted by the system with no alarm details.
            // Nothing to ring, shut down.
            stopSelf()
            return START_NOT_STICKY
        }

        val reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, 0L)
        val title = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: "Reminder"
        val detail = intent.getStringExtra(AlarmScheduler.EXTRA_DETAIL)
            ?: "Sir, action needed."
        val deadlineLabel = intent.getStringExtra(AlarmScheduler.EXTRA_DEADLINE_LABEL)
            ?: "Due now"
        val snoozeMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 60)

        // Same loud notification as before, now as the
        // foreground service notification. Its full screen
        // intent still covers the locked phone case, and
        // Snooze and Done actions work from the shade.
        val notification = NotificationHelper.buildAlarmNotification(
            this, reminderId, title, detail, deadlineLabel, snoozeMinutes
        )
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                // Android 10 and up wants the service type.
                // Android 14 and up also checks the matching
                // FOREGROUND_SERVICE_MEDIA_PLAYBACK permission
                // and the manifest foregroundServiceType.
                startForeground(
                    NotificationHelper.NOTIF_ID_ALARM,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NotificationHelper.NOTIF_ID_ALARM, notification)
            }
        } catch (e: Exception) {
            // Could not go foreground. Still post the loud
            // notification so the alarm is not lost, then stop.
            NotificationHelper.showAlarmNotification(
                this, reminderId, title, detail, deadlineLabel, snoozeMinutes
            )
            stopSelf()
            return START_NOT_STICKY
        }

        // Service owns the sound and vibration. AlarmActivity
        // calling start again is a no-op while already ringing,
        // so there is never double sound.
        AlarmSoundPlayer.start(this)

        // Take the whole screen now, even if the phone is
        // unlocked and another app is open. A foreground
        // service is allowed to do this on stock Android.
        // MIUI may still block it without the pop-up window
        // permission, then the loud notification remains.
        try {
            startActivity(
                Intent(this, AlarmActivity::class.java).apply {
                    addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                    )
                    putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminderId)
                    putExtra(AlarmScheduler.EXTRA_TITLE, title)
                    putExtra(AlarmScheduler.EXTRA_DETAIL, detail)
                    putExtra(AlarmScheduler.EXTRA_DEADLINE_LABEL, deadlineLabel)
                    putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
                }
            )
        } catch (e: Exception) {
            // Blocked by the phone. Sound, vibration, and the
            // full screen intent notification still work.
        }

        return START_NOT_STICKY
    }

    override fun onDestroy() {
        // Done, Snooze, or Review stopped the service.
        // Sound off, notification gone.
        AlarmSoundPlayer.stop()
        stopForeground(STOP_FOREGROUND_REMOVE)
        NotificationHelper.cancelAlarmNotification(this)
        super.onDestroy()
    }
}
