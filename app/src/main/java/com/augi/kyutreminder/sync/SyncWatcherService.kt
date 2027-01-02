package com.augi.kyutreminder.sync

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.augi.kyutreminder.MainActivity
import com.augi.kyutreminder.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

// Quiet foreground service that keeps background sync
// alive. It polls Google every 2 minutes so a task kyut
// writes imports and arms its alarm without the app
// being opened. The notification is silent and low
// importance. It only says kyut is watching.
//
// Service type is specialUse. The dataSync type looks
// like the match, but Android 15 caps dataSync at 6
// hours per day, which breaks always on sync by design.
// specialUse exists for cases the standard types do not
// cover, and the manifest declares the subtype. This is
// a personal app, not a Play Store listing, so there is
// no store declaration review. If this ever goes to the
// Play Store, the subtype text is the declaration.
class SyncWatcherService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollJob: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        startForegroundWithNotification()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!SyncWatcher.isEnabled(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        startForegroundWithNotification()
        startPolling()
        // If the system kills the service, ask it to bring
        // the service back. The wake chain also restarts
        // it, so this is only one of two safety nets.
        return START_STICKY
    }

    // Swiping the app away from recents should not stop
    // watching. Arm a wake up one minute out. The wake
    // receiver syncs and restarts this service.
    override fun onTaskRemoved(rootIntent: Intent?) {
        if (SyncWatcher.isEnabled(this)) {
            SyncWatcher.scheduleChain(this, 60 * 1000L)
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        pollJob?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    // Android 15 can time out some foreground service
    // types. If that ever happens here, stop cleanly and
    // let the wake chain keep syncing every 3 minutes.
    override fun onTimeout(startId: Int) {
        if (SyncWatcher.isEnabled(this)) {
            SyncWatcher.scheduleChain(this, 60 * 1000L)
        }
        stopSelf(startId)
    }

    private fun startPolling() {
        if (pollJob?.isActive == true) return
        pollJob = scope.launch {
            var backoffMillis = SyncWatcher.POLL_INTERVAL_MILLIS
            while (isActive && SyncWatcher.isEnabled(this@SyncWatcherService)) {
                val ok = syncOnce()
                backoffMillis = if (ok) {
                    SyncWatcher.POLL_INTERVAL_MILLIS
                } else {
                    // Failure backoff, capped at 15 minutes.
                    // Offline, expired sign in, or a Google
                    // hiccup should not spin the radio.
                    minOf(backoffMillis * 2, 15 * 60 * 1000L)
                }
                delay(backoffMillis)
            }
        }
    }

    // One background sync. Returns false on failure so the
    // caller backs off. Offline is not a failure, the
    // next poll after Wi-Fi returns will catch up.
    private suspend fun syncOnce(): Boolean {
        if (!SyncWatcher.isOnline(this)) {
            SyncWatcher.saveBackgroundResult(this, "offline, waiting")
            return true
        }
        return try {
            val result = CalendarSync.sync(this)
            val text = when {
                result.needsSignIn -> "Google sign in expired"
                !result.calendarFound -> "calendar not found"
                result.imported + result.updated + result.removed == 0 ->
                    "no new tasks"
                else -> result.imported.toString() + " new, " +
                    result.updated + " updated, " +
                    result.removed + " removed"
            }
            SyncWatcher.saveBackgroundResult(this, text)
            !result.needsSignIn
        } catch (e: Exception) {
            SyncWatcher.saveBackgroundResult(this, "sync failed, retrying")
            false
        }
    }

    private fun startForegroundWithNotification() {
        val notification = buildNotification()
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                startForeground(
                    NOTIF_ID_WATCHER,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIF_ID_WATCHER, notification)
            }
        } catch (e: Exception) {
            // Foreground start refused. Stop instead of
            // crashing. The wake chain still syncs.
            stopSelf()
        }
    }

    private fun buildNotification(): Notification {
        val manager = getSystemService(NotificationManager::class.java)
        if (manager != null) {
            val channel = NotificationChannel(
                CHANNEL_WATCHER,
                "Background sync",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Quiet note while background sync is active"
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
        val openApp = PendingIntent.getActivity(
            this,
            7102,
            Intent(this, MainActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP
                )
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_WATCHER)
            .setSmallIcon(R.drawable.ic_notification_kyut)
            .setContentTitle("Kyut Reminder is active")
            .setContentText("New reminders sync automatically.")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .setShowWhen(false)
            .setContentIntent(openApp)
            .build()
    }

    companion object {
        // Distinct from alarm ids 1001, 1002, and the
        // heads up base 4000 in NotificationHelper.
        const val NOTIF_ID_WATCHER = 1003
        const val CHANNEL_WATCHER = "sync_watcher"
    }
}
