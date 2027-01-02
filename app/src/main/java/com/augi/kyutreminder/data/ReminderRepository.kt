package com.augi.kyutreminder.data

import android.content.Context
import com.augi.kyutreminder.alarm.AlarmScheduler
import com.augi.kyutreminder.sync.CalendarSync
import com.augi.kyutreminder.sync.GoogleAuth
import com.augi.kyutreminder.sync.GoogleCalendarSync
import kotlinx.coroutines.flow.Flow
import java.util.Calendar

// Middle layer between the screens and the database.
// It also arms and cancels alarms, so saving a reminder
// and scheduling its alarm always happen together.
class ReminderRepository(context: Context) {

    private val appContext = context.applicationContext
    private val dao = KyutDatabase.get(appContext).reminderDao()

    val reminders: Flow<List<Reminder>> = dao.observeAll()

    // First run only: add my real starter reminders so the
    // app is not empty. They are normal rows after that,
    // I can mark them done or remove them like any other.
    suspend fun ensureSeeded() {
        if (dao.count() > 0) return
        val seeds = listOf(
            Reminder(
                title = "Monthsary with Ms. Ganda",
                detail = "Personal. Every 1st of the month.",
                dueAtMillis = dateMillis(2027, 2, 1, 9, 0),
                category = "Personal",
                alarmStyle = AlarmScheduler.STYLE_FULL,
                seeded = true
            ),
            Reminder(
                title = "Capstone printing check",
                detail = "IT17. Check the latest defense info first.",
                dueAtMillis = dateMillis(2027, 2, 8, 9, 0),
                category = "School",
                alarmStyle = AlarmScheduler.STYLE_FULL,
                seeded = true
            ),
            Reminder(
                title = "CSC review begins",
                detail = "Exam on Mar 14. Bring your review topics.",
                dueAtMillis = dateMillis(2027, 2, 14, 9, 0),
                category = "Government",
                alarmStyle = AlarmScheduler.STYLE_FULL,
                seeded = true
            )
        )
        seeds.forEach { seed ->
            val id = dao.insert(seed)
            AlarmScheduler.scheduleReminder(appContext, seed.copy(id = id))
        }
    }

    // Save a new reminder and arm its alarms.
    // Returns the saved reminder with its real id.
    suspend fun add(reminder: Reminder): Reminder {
        val id = dao.insert(reminder)
        val saved = reminder.copy(id = id)
        if (!saved.done) AlarmScheduler.scheduleReminder(appContext, saved)
        return saved
    }

    // Done stops the alarms and clears any snooze, so a
    // finished task never rings again. Reopening arms
    // them again if the due time is still in the future.
    suspend fun setDone(reminder: Reminder, done: Boolean) {
        val updated = reminder.copy(
            done = done,
            snoozedUntilMillis = if (done) null else reminder.snoozedUntilMillis
        )
        dao.update(updated)
        if (done) {
            AlarmScheduler.cancelReminder(appContext, reminder.id)
        } else {
            AlarmScheduler.scheduleReminder(appContext, updated)
        }
    }

    // Remove deletes the row and cancels its alarms.
    // For a synced task it also deletes the calendar
    // event, so it is gone from Google Calendar too, and
    // leaves a tombstone so sync cannot bring it back
    // while the deletion is still syncing.
    suspend fun remove(reminder: Reminder) {
        AlarmScheduler.cancelReminder(appContext, reminder.id)
        val sourceId = reminder.sourceEventId
        if (sourceId != null) {
            CalendarSync.addTombstoneFor(appContext, reminder)
            // Signed in means delete straight from Google.
            // Otherwise delete through the phone calendar
            // provider, which syncs the deletion up.
            if (GoogleAuth.isSignedIn(appContext)) {
                GoogleCalendarSync.deleteEvent(appContext, sourceId)
            } else {
                CalendarSync.deleteCalendarEvent(appContext, sourceId)
            }
        }
        dao.delete(reminder)
    }

    // Undo after remove. Same id goes back in, alarms
    // re-armed. A synced task comes back as a manual
    // reminder, because its calendar event was deleted.
    // The tombstone is cleared either way.
    suspend fun restore(reminder: Reminder) {
        if (reminder.sourceEventId != null) {
            CalendarSync.clearTombstoneFor(appContext, reminder)
        }
        val restored = reminder.copy(sourceEventId = null)
        dao.insert(restored)
        if (!restored.done) AlarmScheduler.scheduleReminder(appContext, restored)
    }

    // Used by the alarm screen Done button and after reboot.
    suspend fun markDoneById(id: Long) {
        val reminder = dao.byId(id) ?: return
        setDone(reminder, true)
    }

    // Snooze tapped on the alarm screen or in the
    // notification. Saves the next ring time on the task
    // so Tasks and Home can show it. The alarm itself is
    // armed by AlarmScheduler.scheduleSnooze, which
    // returns the same time saved here.
    suspend fun snoozeById(id: Long, untilMillis: Long) {
        val reminder = dao.byId(id) ?: return
        if (reminder.done) return
        dao.setSnoozedUntil(id, untilMillis)
    }

    // The snoozed alarm just fired, so the snooze is
    // spent. Only clears a snooze whose ring time has
    // arrived, never a fresh one. See ReminderDao.
    suspend fun clearSnoozeIfFired(id: Long) {
        // One minute of slack for clock and delivery delay.
        dao.clearSnoozeIfFired(id, System.currentTimeMillis() + 60_000L)
    }

    suspend fun rescheduleAllFuture() {
        dao.futureUndone(System.currentTimeMillis()).forEach { reminder ->
            AlarmScheduler.scheduleReminder(appContext, reminder)
        }
    }

    private fun dateMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long {
        val calendar = Calendar.getInstance()
        calendar.set(year, month - 1, day, hour, minute, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        return calendar.timeInMillis
    }
}
