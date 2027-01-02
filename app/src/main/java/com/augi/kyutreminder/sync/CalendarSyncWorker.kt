package com.augi.kyutreminder.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.augi.kyutreminder.alarm.NotificationHelper
import java.util.concurrent.TimeUnit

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
            val result = CalendarSync.sync(applicationContext)
            // Background path: quiet note only if brand new
            // reminders arrived. Nothing new, no note.
            NotificationHelper.showNewRemindersNotification(
                applicationContext,
                result.newReminders.map { it.title to it.category }
            )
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
    }
}
