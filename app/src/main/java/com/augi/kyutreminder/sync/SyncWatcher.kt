package com.augi.kyutreminder.sync

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.core.content.ContextCompat

// Always on background sync control. Three layers work
// together because no single one survives every phone:
// 1. SyncWatcherService, a quiet foreground service that
//    polls every 2 minutes while it is allowed to live.
// 2. An exact alarm chain every 3 minutes. Each wake up
//    syncs, restarts the service if it died, and arms the
//    next wake up. Exact alarms are hard for the phone
//    to defer, even on Xiaomi and Redmi.
// 3. The existing 15 minute WorkManager job as backstop.
// Turning the Settings toggle off stops layers 1 and 2.
// WorkManager stays, it is cheap and rarely runs.
object SyncWatcher {

    private const val PREFS = "kyut_sync_watcher"
    private const val KEY_ENABLED = "enabled"
    private const val KEY_LAST_BG_SYNC = "last_background_sync"
    private const val KEY_LAST_BG_RESULT = "last_background_result"

    // Distinct from every alarm request code. Reminder
    // codes come from the reminder id, test is 3001.
    const val WAKE_REQUEST_CODE = 7101
    const val ACTION_WAKE = "com.augi.kyutreminder.action.SYNC_WAKE"

    const val CHAIN_INTERVAL_MILLIS = 3 * 60 * 1000L
    const val POLL_INTERVAL_MILLIS = 2 * 60 * 1000L

    // Default on. Augi chose always on sync so new tasks
    // import without opening the app.
    fun isEnabled(context: Context): Boolean {
        return prefs(context).getBoolean(KEY_ENABLED, true)
    }

    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
        if (enabled) {
            start(context)
        } else {
            stop(context)
        }
    }

    // Starts the service and the wake chain. Safe to call
    // on every launch, boot, and wake up.
    fun start(context: Context) {
        val appContext = context.applicationContext
        if (!isEnabled(appContext)) return
        scheduleChain(appContext, CHAIN_INTERVAL_MILLIS)
        try {
            ContextCompat.startForegroundService(
                appContext,
                Intent(appContext, SyncWatcherService::class.java)
            )
        } catch (e: Exception) {
            // Android 12 and up block foreground service
            // starts from some background moments. The wake
            // chain still syncs, and the next allowed
            // moment starts the service again.
        }
    }

    fun stop(context: Context) {
        val appContext = context.applicationContext
        cancelChain(appContext)
        try {
            appContext.stopService(
                Intent(appContext, SyncWatcherService::class.java)
            )
        } catch (e: Exception) {
            // Service was not running. Nothing to stop.
        }
    }

    // Arms the next chain wake up. Exact when allowed,
    // plain allow while idle when exact is not granted.
    fun scheduleChain(context: Context, delayMillis: Long) {
        val appContext = context.applicationContext
        if (!isEnabled(appContext)) return
        val manager = appContext.getSystemService(AlarmManager::class.java)
            ?: return
        val triggerAt = System.currentTimeMillis() + delayMillis
        val pending = wakePendingIntent(appContext)
        try {
            val exactAllowed = Build.VERSION.SDK_INT < 31 ||
                manager.canScheduleExactAlarms()
            if (exactAllowed) {
                manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAt, pending
                )
            } else {
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAt, pending
                )
            }
        } catch (e: Exception) {
            // Exact alarm permission was revoked between the
            // check and the call. Fall back to inexact.
            try {
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP, triggerAt, pending
                )
            } catch (ignored: Exception) {
                // WorkManager still covers background sync.
            }
        }
    }

    fun cancelChain(context: Context) {
        val appContext = context.applicationContext
        val manager = appContext.getSystemService(AlarmManager::class.java)
            ?: return
        try {
            manager.cancel(wakePendingIntent(appContext))
        } catch (e: Exception) {
            // Nothing armed. Nothing to cancel.
        }
    }

    private fun wakePendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, SyncWakeReceiver::class.java).apply {
            action = ACTION_WAKE
        }
        return PendingIntent.getBroadcast(
            context,
            WAKE_REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    // True when the phone has a usable internet network.
    // Sync skips quietly while offline and tries again on
    // the next poll, so no load or Wi-Fi is fine.
    fun isOnline(context: Context): Boolean {
        val manager = context.getSystemService(ConnectivityManager::class.java)
            ?: return false
        val network = manager.activeNetwork ?: return false
        val caps = manager.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    // Settings shows this so Augi can see background sync
    // is really happening without opening the app first.
    fun saveBackgroundResult(context: Context, text: String) {
        prefs(context).edit()
            .putLong(KEY_LAST_BG_SYNC, System.currentTimeMillis())
            .putString(KEY_LAST_BG_RESULT, text)
            .apply()
    }

    fun lastBackgroundSyncMillis(context: Context): Long {
        return prefs(context).getLong(KEY_LAST_BG_SYNC, 0L)
    }

    fun lastBackgroundResult(context: Context): String? {
        return prefs(context).getString(KEY_LAST_BG_RESULT, null)
    }

    private fun prefs(context: Context) =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
