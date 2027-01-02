package com.augi.kyutreminder.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.augi.kyutreminder.data.ReminderRepository
import com.augi.kyutreminder.sync.CalendarSyncWorker
import com.augi.kyutreminder.sync.SyncWatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// Alarms are cleared when the phone restarts.
// This puts back every future reminder alarm after boot.
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        // Restart background sync after reboot. The wake
        // chain arms first inside start, so sync resumes
        // even if the service start is refused at boot.
        SyncWatcher.start(context)
        CalendarSyncWorker.schedule(context)
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                ReminderRepository(context).rescheduleAllFuture()
            } finally {
                pending.finish()
            }
        }
    }
}
