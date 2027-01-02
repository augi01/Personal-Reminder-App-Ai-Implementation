package com.augi.kyutreminder.sync

import android.accounts.Account
import android.app.Activity
import android.app.Application
import android.content.ContentResolver
import android.content.Context
import android.os.Bundle
import android.provider.CalendarContract
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

// Background sync every 15 minutes. That is the fastest
// periodic interval Android allows. WorkManager is the standard
// Android way to run small jobs while the app is closed.
// It survives reboot and waits for a good moment, so it
// does not drain the battery.
class CalendarSyncWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            // No permission yet is not an error, just nothing
            // to sync until I allow it in Settings.
            requestGoogleSync(applicationContext)
            CalendarSync.sync(applicationContext)
            Result.success()
        } catch (e: Exception) {
            // Calendar provider hiccup. Try again later.
            Result.retry()
        }
    }

    companion object {
        private const val WORK_NAME = "kyut_calendar_sync"

        // Safe to call on every app launch. UPDATE means an
        // older slower schedule gets replaced by this one.
        fun schedule(context: Context) {
            CalendarChangeWorker.watch(context, ExistingWorkPolicy.KEEP)
            refreshOnResume(context)
            val request = PeriodicWorkRequestBuilder<CalendarSyncWorker>(
                15, TimeUnit.MINUTES
            ).build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    request
                )
        }

        private var watchingResume = false

        // Ask for a Google download each time a screen
        // comes to the front, like after using Muse.
        private fun refreshOnResume(context: Context) {
            if (watchingResume) return
            val app = context.applicationContext as? Application ?: return
            watchingResume = true
            app.registerActivityLifecycleCallbacks(
                object : Application.ActivityLifecycleCallbacks {
                    override fun onActivityResumed(activity: Activity) {
                        thread { requestGoogleSync(app) }
                    }
                    override fun onActivityCreated(a: Activity, b: Bundle?) {}
                    override fun onActivityStarted(a: Activity) {}
                    override fun onActivityPaused(a: Activity) {}
                    override fun onActivityStopped(a: Activity) {}
                    override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
                    override fun onActivityDestroyed(a: Activity) {}
                }
            )
        }
    }
}

// Asks Android to download the Kyut Reminders account from
// Google now. It is a request, Android can still delay it.
private fun requestGoogleSync(context: Context) {
    try {
        val calendar = CalendarSync.matchedCalendar(context) ?: return
        val extras = Bundle().apply {
            putBoolean(ContentResolver.SYNC_EXTRAS_MANUAL, true)
            putBoolean(ContentResolver.SYNC_EXTRAS_EXPEDITED, true)
        }
        ContentResolver.requestSync(
            Account(calendar.accountName, calendar.accountType),
            CalendarContract.AUTHORITY,
            extras
        )
    } catch (e: Exception) {
        // Never let a refresh request crash the app.
    }
}

// Runs when the phone calendar changes, even if the app
// process is closed, then waits for the next change.
class CalendarChangeWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        try {
            CalendarSync.sync(applicationContext)
        } catch (e: Exception) {
            // The 15 minute job covers a failed run.
        }
        // Append, so this does not cancel the running job.
        watch(applicationContext, ExistingWorkPolicy.APPEND_OR_REPLACE)
        return Result.success()
    }

    companion object {
        fun watch(context: Context, policy: ExistingWorkPolicy) {
            val constraints = Constraints.Builder()
                .addContentUriTrigger(CalendarContract.CONTENT_URI, true)
                .setTriggerContentUpdateDelay(2, TimeUnit.SECONDS)
                .setTriggerContentMaxDelay(10, TimeUnit.SECONDS)
                .build()
            val request = OneTimeWorkRequestBuilder<CalendarChangeWorker>()
                .setConstraints(constraints)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork("kyut_calendar_change", policy, request)
        }
    }
}
