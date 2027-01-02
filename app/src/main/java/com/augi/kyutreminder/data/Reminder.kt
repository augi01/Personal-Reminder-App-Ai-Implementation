package com.augi.kyutreminder.data

import androidx.room.Entity
import androidx.room.PrimaryKey

// One reminder saved on the phone.
// alarmStyle is "full" for the full screen alarm,
// or "normal" for a quiet status bar notification only.
@Entity(tableName = "reminders")
data class Reminder(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val title: String,
    val detail: String,
    val dueAtMillis: Long,
    val category: String,
    val alarmStyle: String,
    val done: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis(),
    // True for the starter reminders added on first run.
    val seeded: Boolean = false,
    // Calendar event this came from, when synced from the
    // Kyut Reminders Google calendar. Null for manual ones.
    // Format is eventId_beginMillis so repeating events
    // each get their own reminder.
    val sourceEventId: String? = null,
    // When I snoozed the alarm, it rings again at this
    // time. Null when not snoozed. The original due time
    // above never changes, so the task still shows when
    // it was really due.
    val snoozedUntilMillis: Long? = null
)
