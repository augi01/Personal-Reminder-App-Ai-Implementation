package com.augi.kyutreminder.alarm

import android.app.KeyguardManager
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.augi.kyutreminder.MainActivity
import com.augi.kyutreminder.ui.alarm.AlarmScreen
import com.augi.kyutreminder.data.ReminderRepository
import com.augi.kyutreminder.ui.theme.KyutReminderTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// The ringing alarm screen. Shows over the lock screen and
// turns the screen on, like a real alarm clock.
// Snooze and Done work without unlocking. Review asks for
// the password first because it opens the app.
class AlarmActivity : ComponentActivity() {

    private val handler = Handler(Looper.getMainLooper())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        showOverLockScreen()

        val title = intent.getStringExtra(AlarmScheduler.EXTRA_TITLE) ?: "Reminder"
        val detail = intent.getStringExtra(AlarmScheduler.EXTRA_DETAIL)
            ?: "Sir, action needed."
        val snoozeMinutes = intent.getIntExtra(AlarmScheduler.EXTRA_SNOOZE_MINUTES, 60)
        val reminderId = intent.getLongExtra(AlarmScheduler.EXTRA_REMINDER_ID, 0L)
        val deadlineLabel = intent.getStringExtra(AlarmScheduler.EXTRA_DEADLINE_LABEL)
            ?: "Due now"
        val category = intent.getStringExtra(AlarmScheduler.EXTRA_CATEGORY) ?: "Personal"

        // AlarmService normally started the sound already.
        // This call is a no-op then, and covers the fallback
        // path where the screen opened from the notification.
        AlarmSoundPlayer.start(this)

        // Pop-up only, no banner. This screen is showing
        // now, so swap the loud launcher notification for
        // the quiet ongoing one. The service does the swap
        // when it owns the notification, otherwise post the
        // quiet version directly under the same id.
        val swapped = AlarmService.quietNotification(
            this, reminderId, title, detail,
            deadlineLabel, snoozeMinutes, category
        )
        if (!swapped) {
            NotificationHelper.downgradeAlarmNotification(
                this, reminderId, title, detail,
                deadlineLabel, snoozeMinutes, category
            )
        }

        setContent {
            KyutReminderTheme {
                AlarmScreen(
                    title = title,
                    detail = detail,
                    deadlineLabel = deadlineLabel,
                    category = category,
                    estimateLabel = "Review\nthen submit",
                    backLabel = "Done",
                    snoozeLabel = if (snoozeMinutes < 60) {
                        "Snooze $snoozeMinutes min"
                    } else {
                        "Snooze 1 hour"
                    },
                    onReview = { reviewClicked() },
                    onSnooze = { snoozeClicked(reminderId, title, detail, deadlineLabel, snoozeMinutes, category) },
                    onBack = { doneClicked(reminderId) }
                )
            }
        }
    }

    // If the alarm fires again while this screen is open,
    // keep the new title and keep ringing.
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        AlarmSoundPlayer.start(this)
        recreate()
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun showOverLockScreen() {
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    // Review stops the sound and opens the app.
    // Small delay so the top toast is seen first.
    private fun reviewClicked() {
        AlarmService.stop(this)
        AlarmSoundPlayer.stop()
        NotificationHelper.cancelAlarmNotification(this)
        handler.postDelayed({
            val keyguard = getSystemService(KeyguardManager::class.java)
            if (keyguard != null && keyguard.isKeyguardLocked && Build.VERSION.SDK_INT >= 26) {
                // Ask for password or fingerprint, then open the app.
                keyguard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                    override fun onDismissSucceeded() {
                        openMainApp()
                    }
                })
            } else {
                openMainApp()
            }
        }, 900L)
    }

    private fun snoozeClicked(
        reminderId: Long,
        title: String,
        detail: String,
        deadlineLabel: String,
        snoozeMinutes: Int,
        category: String
    ) {
        AlarmService.stop(this)
        AlarmSoundPlayer.stop()
        NotificationHelper.cancelAlarmNotification(this)
        val untilMillis = AlarmScheduler.scheduleSnooze(
            context = this,
            reminderId = reminderId,
            title = title,
            detail = detail,
            deadlineLabel = deadlineLabel,
            snoozeMinutes = snoozeMinutes,
            category = category
        )
        if (reminderId != 0L) {
            // Save the ring time on the task so Tasks and
            // Home show "Snoozed until" and a reboot keeps
            // the snooze armed.
            CoroutineScope(Dispatchers.IO).launch {
                ReminderRepository(this@AlarmActivity)
                    .snoozeById(reminderId, untilMillis)
            }
        }
        // Small delay so the snoozed toast is seen first.
        handler.postDelayed({ finish() }, 900L)
    }

    // Done button. Sound stops, reminder is marked done
    // in the database so its alarms stay off.
    private fun doneClicked(reminderId: Long) {
        AlarmService.stop(this)
        AlarmSoundPlayer.stop()
        NotificationHelper.cancelAlarmNotification(this)
        if (reminderId != 0L) {
            CoroutineScope(Dispatchers.IO).launch {
                ReminderRepository(this@AlarmActivity).markDoneById(reminderId)
            }
        }
        finish()
    }

    private fun openMainApp() {
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                // Review lands on Tasks, where I check it done.
                putExtra(AlarmScheduler.EXTRA_OPEN_SCREEN, AlarmScheduler.OPEN_TASKS)
            }
        )
        finish()
    }
}
