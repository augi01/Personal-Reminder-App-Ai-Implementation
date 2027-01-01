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
import com.augi.kyutreminder.ui.theme.KyutReminderTheme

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

        // Start the sound and vibration right away.
        AlarmSoundPlayer.start(this)

        setContent {
            KyutReminderTheme {
                AlarmScreen(
                    title = title,
                    detail = detail,
                    snoozeLabel = if (snoozeMinutes < 60) {
                        "Snooze $snoozeMinutes min"
                    } else {
                        "Snooze 1 hour"
                    },
                    onReview = { reviewClicked() },
                    onSnooze = { snoozeClicked(title, detail, snoozeMinutes) },
                    onBack = { doneClicked() }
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
        AlarmSoundPlayer.stop()
        NotificationHelper.cancelAlarmNotification(this)
        AlarmPrefs.clearNextAlarm(this)
        NotificationHelper.cancelArmedNotification(this)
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

    private fun snoozeClicked(title: String, detail: String, snoozeMinutes: Int) {
        AlarmSoundPlayer.stop()
        NotificationHelper.cancelAlarmNotification(this)
        AlarmScheduler.schedule(
            context = this,
            triggerAtMillis = System.currentTimeMillis() + snoozeMinutes * 60_000L,
            title = title,
            detail = detail,
            snoozeMinutes = snoozeMinutes
        )
        // Small delay so the snoozed toast is seen first.
        handler.postDelayed({ finish() }, 900L)
    }

    // Back to app button acts as Done. Sound stops, alarm ends.
    private fun doneClicked() {
        AlarmSoundPlayer.stop()
        NotificationHelper.cancelAlarmNotification(this)
        AlarmPrefs.clearNextAlarm(this)
        NotificationHelper.cancelArmedNotification(this)
        finish()
    }

    private fun openMainApp() {
        startActivity(
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
        )
        finish()
    }
}
