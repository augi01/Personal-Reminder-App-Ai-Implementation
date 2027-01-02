package com.augi.kyutreminder.sync

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.augi.kyutreminder.alarm.NotificationHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// Wake chain tick. Fires every 3 minutes from an exact
// alarm, even with the app closed and the phone asleep.
// Each tick arms the next tick first, so one failure
// never breaks the chain. Then it restarts the watcher
// service if needed and syncs once itself, in case the
// service start is refused in the background.
class SyncWakeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != SyncWatcher.ACTION_WAKE) return
        val appContext = context.applicationContext
        if (!SyncWatcher.isEnabled(appContext)) return

        // Next tick first. The chain survives even if the
        // sync below fails or the process dies.
        SyncWatcher.scheduleChain(
            appContext, SyncWatcher.CHAIN_INTERVAL_MILLIS
        )
        // Restart the foreground service if it died. If
        // Android refuses the start here, the sync below
        // still runs, so imports still happen.
        SyncWatcher.start(appContext)

        val pending = goAsync()
        // Short partial wake lock so the phone does not
        // sleep in the middle of the network call. It is
        // released in finally and times out on its own.
        val wakeLock = try {
            val power = appContext.getSystemService(PowerManager::class.java)
            power?.newWakeLock(
                PowerManager.PARTIAL_WAKE_LOCK,
                "kyut:sync_wake"
            )?.apply { acquire(60 * 1000L) }
        } catch (e: Exception) {
            null
        }
        CoroutineScope(Dispatchers.IO).launch {
            try {
                if (SyncWatcher.isOnline(appContext)) {
                    val result = CalendarSync.sync(appContext)
                    val text = when {
                        result.needsSignIn -> "Google sign in expired"
                        !result.calendarFound -> "calendar not found"
                        result.imported + result.updated +
                            result.removed == 0 -> "no new tasks"
                        else -> result.imported.toString() + " new, " +
                            result.updated + " updated, " +
                            result.removed + " removed"
                    }
                    SyncWatcher.saveBackgroundResult(appContext, text)
                    NotificationHelper.showNewRemindersNotification(
                        appContext,
                        result.newReminders.map { it.title to it.category }
                    )
                } else {
                    SyncWatcher.saveBackgroundResult(
                        appContext, "offline, waiting"
                    )
                }
            } catch (e: Exception) {
                SyncWatcher.saveBackgroundResult(
                    appContext, "sync failed, retrying"
                )
            } finally {
                try {
                    if (wakeLock?.isHeld == true) wakeLock.release()
                } catch (e: Exception) {
                    // Already released or timed out.
                }
                pending.finish()
            }
        }
    }
}
