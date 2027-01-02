package com.augi.kyutreminder.data

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Turns a due time into short labels for the cards,
// like "Tomorrow", "Feb 8", or "9:00 AM".
object ReminderFormat {

    fun dayLabel(dueAtMillis: Long): String {
        val due = Calendar.getInstance().apply { timeInMillis = dueAtMillis }
        val today = Calendar.getInstance()
        val tomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
        return when {
            sameDay(due, today) -> "Today"
            sameDay(due, tomorrow) -> "Tomorrow"
            else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(Date(dueAtMillis))
        }
    }

    fun timeLabel(dueAtMillis: Long): String {
        return SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(dueAtMillis))
    }

    fun fullLabel(dueAtMillis: Long): String {
        return dayLabel(dueAtMillis) + ", " + timeLabel(dueAtMillis)
    }

    // Chip text for a snoozed task, like
    // "Snoozed until Today, 3:32 PM".
    fun snoozedLabel(snoozedUntilMillis: Long): String {
        return "Snoozed until " + fullLabel(snoozedUntilMillis)
    }

    // Two lines for the alarm fact card, like the design.
    fun deadlineCardLabel(dueAtMillis: Long): String {
        return dayLabel(dueAtMillis) + "\n" + timeLabel(dueAtMillis)
    }

    fun badgeDay(dueAtMillis: Long): String {
        return SimpleDateFormat("d", Locale.getDefault()).format(Date(dueAtMillis))
    }

    fun badgeMonth(dueAtMillis: Long): String {
        return SimpleDateFormat("MMM", Locale.getDefault())
            .format(Date(dueAtMillis)).uppercase(Locale.getDefault())
    }

    fun monthTitle(calendar: Calendar): String {
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(calendar.time)
    }

    fun monthName(calendar: Calendar): String {
        return SimpleDateFormat("MMMM", Locale.getDefault()).format(calendar.time)
    }

    private fun sameDay(first: Calendar, second: Calendar): Boolean {
        return first.get(Calendar.YEAR) == second.get(Calendar.YEAR) &&
            first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR)
    }
}
