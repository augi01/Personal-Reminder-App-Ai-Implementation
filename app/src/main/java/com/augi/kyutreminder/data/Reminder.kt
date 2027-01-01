package com.augi.kyutreminder.data

import androidx.room.Entity
import androidx.room.PrimaryKey

// One reminder saved on the phone.
// alarmStyle is "full" for the full screen alarm,
// or "normal" for a heads up notification only.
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
    val seeded: Boolean = false
)
