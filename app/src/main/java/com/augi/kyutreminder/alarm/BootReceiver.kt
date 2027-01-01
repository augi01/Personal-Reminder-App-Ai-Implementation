package com.augi.kyutreminder.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.augi.kyutreminder.data.ReminderRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// Alarms are cleared when the phone restarts.
// This puts back every future reminder alarm after boot.
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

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
