package com.augi.kyutreminder.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

// Alarms are cleared when the phone restarts.
// This puts the next alarm back after boot, if it is still
// in the future.
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return

        val trigger = AlarmPrefs.nextTrigger(context)
        if (trigger > System.currentTimeMillis()) {
            AlarmScheduler.schedule(
                context = context,
                triggerAtMillis = trigger,
                title = AlarmPrefs.nextTitle(context),
                detail = "Sir, action needed."
            )
        }
    }
}
