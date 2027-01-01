package com.augi.kyutreminder.data

import androidx.compose.ui.graphics.Color
import com.augi.kyutreminder.ui.theme.CoralPink
import com.augi.kyutreminder.ui.theme.Lavender
import com.augi.kyutreminder.ui.theme.Peach

// Sample data only for checkpoint 1. Real data will come from
// the local database and Google Calendar sync later.
data class ReminderItem(
    val id: Int,
    val title: String,
    val detail: String,
    val whenLabel: String,
    val statusLabel: String,
    val color: Color,
    val tag: String? = null
)

data class TaskItem(
    val id: Int,
    val title: String,
    val detail: String,
    val priority: String,
    val done: Boolean = false
)

// Hardcoded items so I can check the design first before wiring data.
object SampleData {
    val upcoming = listOf(
        ReminderItem(1, "Monthsary", "Personal. Every 1st of the month.", "All day", "Armed", CoralPink, "TODAY"),
        ReminderItem(2, "Capstone check", "IT17. School.", "Feb 8", "9:00 AM", Lavender),
        ReminderItem(3, "Important mail", "Company, scholarship, and government.", "Hourly", "Watching", Peach)
    )

    val calendarItems = listOf(
        ReminderItem(1, "Monthsary with Ms. Ganda", "All day. Personal.", "1 JAN", "Armed", CoralPink),
        ReminderItem(2, "Capstone printing check", "9:00 AM. IT17.", "8 FEB", "School", Lavender),
        ReminderItem(3, "CSC review begins", "Exam on Mar 14. Government.", "14 FEB", "Government", Peach)
    )

    val tasks = listOf(
        TaskItem(1, "Monthsary with Ms. Ganda", "Today. Personal.", "High"),
        TaskItem(2, "School task autopilot", "Hourly. Routine tasks auto-start.", "School", done = true),
        TaskItem(3, "Important mail watch", "Hourly. Promos are ignored.", "Mail"),
        TaskItem(4, "CSC review plan", "Feb 14. Bring your topics.", "Gov")
    )
}
