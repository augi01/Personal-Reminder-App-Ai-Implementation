package com.augi.kyutreminder.alarm

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import androidx.core.content.ContextCompat

// Foreground service that rings a full screen alarm.
//
// Why a service: when the phone is unlocked and in use,
// Android demotes a full screen intent notification to a
// heads up banner, and a broadcast receiver is not allowed
// to open an activity from the background. A foreground
// service is allowed to open the alarm screen, so the alarm
// takes the whole screen whether the phone is locked or
// unlocked and in use. MIUI still blocks that launch, so if
// the display over other apps permission is granted, a tiny
// invisible overlay is shown for a moment first. Having a
// visible window lets the alarm screen open on Xiaomi and
// Redmi phones. The overlay is removed right after.
//
// The service owns the sound and vibration while ringing.
// AlarmActivity only shows the screen and the buttons.
class AlarmService : Service() {

    companion object {
        // AlarmActivity sends this once it is showing, so
        // the loud launcher notification is swapped for
        // the quiet ongoing one and no banner sits over
        // the pop-up. See NotificationHelper.
        const val ACTION_QUIET_NOTIFICATION =
            "com.augi.kyutreminder.ALARM_QUIET_NOTIFICATION"

        // True while the ringing service is alive, so
        // AlarmActivity knows whether to ask the service
        // for the quiet swap or post it directly.
        @Volatile
        var isRunning: Boolean = false
            private set

        // Starts the ringing service. Returns false if the
        // phone refused, so the receiver can fall back to
        // the notification only path.
        fun start(
            context: Context,
            reminderId: Long,
            title: String,
            detail: String,
            deadlineLabel: String,
            snoozeMinutes: Int,
            category: String = "Personal"
        ): Boolean {
            val intent = Intent(context, AlarmService::class.java).apply {
                putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminderId)
                putExtra(AlarmScheduler.EXTRA_TITLE, title)
                putExtra(AlarmScheduler.EXTRA_DETAIL, detail)
                putExtra(AlarmScheduler.EXTRA_DEADLINE_LABEL, deadlineLabel)
                putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
                putExtra(AlarmScheduler.EXTRA_CATEGORY, category)
            }
            return try {
                // minSdk is 26, so startForegroundService always exists.
                ContextCompat.startForegroundService(context, intent)
                true
            } catch (e: Exception) {
                // Foreground service start not allowed right now.
                // Caller falls back to notification plus direct try.
                // Save the reason so Settings can show it.
                AlarmPrefs.setLastLaunch(
                    context,
                    "service start refused, error: " +
                        e.javaClass.simpleName + ": " + e.message
                )
                false
            }
        }

        // Asks the running service to swap its loud
        // foreground notification for the quiet version.
        // Returns false when the service is not running,
        // so the caller posts the quiet version directly.
        fun quietNotification(
            context: Context,
            reminderId: Long,
            title: String,
            detail: String,
            deadlineLabel: String,
            snoozeMinutes: Int,
            category: String = "Personal"
        ): Boolean {
            if (!isRunning) return false
            val intent = Intent(context, AlarmService::class.java).apply {
                action = ACTION_QUIET_NOTIFICATION
                putExtra(AlarmScheduler.EXTRA_REMINDER_ID, reminderId)
                putExtra(AlarmScheduler.EXTRA_TITLE, title)
                putExtra(AlarmScheduler.EXTRA_DETAIL, detail)
                putExtra(AlarmScheduler.EXTRA_DEADLINE_LABEL, deadlineLabel)
                putExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
                putExtra(AlarmScheduler.EXTRA_CATEGORY, category)
            }
            return try {
                // Service is already foreground, a plain
                // start just delivers the command to it.
                context.startService(intent)
                true
            } catch (e: Exception) {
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
        val category = intent.getStringExtra(AlarmScheduler.EXTRA_CATEGORY) ?: "Personal"
        isRunning = true

        if (intent.action == ACTION_QUIET_NOTIFICATION) {
            if (!AlarmSoundPlayer.isRinging()) {
                // Alarm already ended. Do not revive the
                // service just to post a quiet note.
                stopSelf()
                return START_NOT_STICKY
            }
            // Alarm screen is showing. Swap the loud
            // launcher notification for the quiet ongoing
            // one, same id, so no banner covers the
            // pop-up. Sound keeps playing, actions stay.
            val quiet = NotificationHelper.buildAlarmNotification(
                this, reminderId, title, detail,
                deadlineLabel, snoozeMinutes, category, quiet = true
            )
            try {
                startForegroundCompat(quiet)
            } catch (e: Exception) {
                // Swap refused. Post it directly instead.
                NotificationHelper.downgradeAlarmNotification(
                    this, reminderId, title, detail,
                    deadlineLabel, snoozeMinutes, category
                )
            }
            return START_NOT_STICKY
        }

        // Same loud notification as before, now as the
        // foreground service notification. Its full screen
        // intent still covers the locked phone case, and
        // Snooze and Done actions work from the shade.
        val notification = NotificationHelper.buildAlarmNotification(
            this, reminderId, title, detail, deadlineLabel, snoozeMinutes, category
        )
        try {
            startForegroundCompat(notification)
        } catch (e: Exception) {
            // Could not go foreground. Still post the loud
            // notification so the alarm is not lost, then stop.
            AlarmPrefs.setLastLaunch(
                this,
                "service started but could not go foreground, error: " +
                    e.javaClass.simpleName + ": " + e.message
            )
            NotificationHelper.showAlarmNotification(
                this, reminderId, title, detail, deadlineLabel, snoozeMinutes, category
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
        // service is allowed to do this on stock Android,
        // but MIUI blocks the launch and only shows a banner.
        // Workaround: if display over other apps is allowed,
        // show a tiny invisible overlay first. With a visible
        // window on screen, MIUI lets the alarm screen open.
        // The overlay is removed half a second later.
        // A short diagnostic is saved for Settings either way.
        val overlayAllowed = try {
            Settings.canDrawOverlays(this)
        } catch (e: Exception) {
            false
        }
        var overlayShown = false
        var launchError: String? = null
        var windowManager: WindowManager? = null
        var overlayView: View? = null
        try {
            if (overlayAllowed) {
                try {
                    val manager =
                        getSystemService(Context.WINDOW_SERVICE) as WindowManager
                    windowManager = manager
                    val view = View(this)
                    overlayView = view
                    // 1x1 and transparent, so nobody sees it.
                    // Not focusable and not touchable, so it
                    // never steals taps or keyboard focus.
                    // minSdk is 26, so TYPE_APPLICATION_OVERLAY
                    // always exists.
                    val params = WindowManager.LayoutParams(
                        1,
                        1,
                        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
                        PixelFormat.TRANSLUCENT
                    )
                    params.gravity = Gravity.TOP or Gravity.START
                    manager.addView(view, params)
                    overlayShown = true
                } catch (e: Exception) {
                    // Overlay failed. Still try the direct launch.
                    launchError = "overlay failed: " +
                        e.javaClass.simpleName + ": " + e.message
                    overlayView = null
                }
            }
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
                        putExtra(AlarmScheduler.EXTRA_CATEGORY, category)
                    }
                )
            } catch (e: Exception) {
                // Blocked by the phone. Sound, vibration, and the
                // full screen intent notification still work.
                launchError = e.javaClass.simpleName + ": " + e.message
            }
        } finally {
            // Always remove the overlay, a little after the
            // launch so the alarm screen has time to open.
            val manager = windowManager
            val view = overlayView
            if (manager != null && view != null) {
                try {
                    Handler(Looper.getMainLooper()).postDelayed({
                        try {
                            manager.removeView(view)
                        } catch (e: Exception) {
                            // Already removed. Fine.
                        }
                    }, 500)
                } catch (e: Exception) {
                    // Handler failed, remove it right now instead.
                    try {
                        manager.removeView(view)
                    } catch (ignored: Exception) {
                        // Already removed. Fine.
                    }
                }
            }
        }

        AlarmPrefs.setLastLaunch(
            this,
            "service started, overlay " +
                (if (overlayAllowed) "allowed" else "not allowed") +
                ", overlay " + (if (overlayShown) "shown" else "not shown") +
                ", launch attempted, " +
                (if (launchError == null) "no error" else "error: " + launchError)
        )

        return START_NOT_STICKY
    }

    // Goes foreground with the alarm notification id.
    // Android 10 and up wants the service type. Android
    // 14 and up also checks the matching
    // FOREGROUND_SERVICE_MEDIA_PLAYBACK permission and
    // the manifest foregroundServiceType.
    private fun startForegroundCompat(notification: android.app.Notification) {
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(
                NotificationHelper.NOTIF_ID_ALARM,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NotificationHelper.NOTIF_ID_ALARM, notification)
        }
    }

    override fun onDestroy() {
        // Done, Snooze, or Review stopped the service.
        // Sound off, notification gone.
        isRunning = false
        AlarmSoundPlayer.stop()
        stopForeground(STOP_FOREGROUND_REMOVE)
        NotificationHelper.cancelAlarmNotification(this)
        super.onDestroy()
    }
}
