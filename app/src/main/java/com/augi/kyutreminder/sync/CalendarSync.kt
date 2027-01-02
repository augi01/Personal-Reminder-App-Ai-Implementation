package com.augi.kyutreminder.sync

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.augi.kyutreminder.alarm.AlarmScheduler
import com.augi.kyutreminder.data.KyutDatabase
import com.augi.kyutreminder.data.Reminder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.util.Calendar
import java.util.TimeZone

// Sync from the Kyut Reminders Google calendar.
//
// Primary path: Google sign in inside the app, reading the
// calendar straight from Google. See GoogleCalendarSync.
// Fallback path: read the phone calendar provider with
// READ_CALENDAR permission, for when I am not signed in.
// Both paths hand their events to importEvents below, so
// import rules live in one place only.
//
// Kyut writes tasks as events in a Google calendar named
// "Kyut Reminders" on my personal account. Removing a
// synced task in the app also deletes the calendar event,
// so it is gone from Google too.
//
// Event description can carry simple lines like:
// category: School
// style: full
// detail: Review the draft in the side chat.
object CalendarSync {

    const val CALENDAR_NAME = "Kyut Reminders"

    private const val PREFS = "kyut_sync"
    private const val KEY_LAST_SYNC = "last_sync_millis"
    private const val KEY_CALENDAR_NAME = "calendar_name"
    private const val KEY_CALENDAR_SYNC_ON = "calendar_sync_on"
    private const val KEY_CALENDAR_DIAGNOSTICS = "calendar_diagnostics"
    private const val KEY_TOMBSTONES = "removed_source_event_ids"
    private const val WINDOW_DAYS = 60L
    private const val DAY_MILLIS = 24 * 60 * 60 * 1000L

    // What one sync run did, for the Settings screen text.
    // Source is "google" for the API path, "phone" for the
    // provider fallback. NeedsSignIn tells Settings the
    // Google sign in expired and I should sign in again.
    // One reminder that was brand new in this sync run.
    // Background sync uses this to post one quiet note.
    // Updates and removals never notify, only new ones.
    data class NewReminder(
        val title: String,
        val category: String
    )

    data class SyncResult(
        val permissionGranted: Boolean,
        val calendarFound: Boolean,
        val calendarName: String?,
        val imported: Int,
        val updated: Int,
        val removed: Int,
        val source: String = "phone",
        val needsSignIn: Boolean = false,
        val newReminders: List<NewReminder> = emptyList()
    )

    fun hasPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
    }

    // Write permission is only for deleting the calendar
    // event when I remove a synced task in the app.
    fun hasWritePermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_CALENDAR
        ) == PackageManager.PERMISSION_GRANTED
    }

    // Removed synced tasks leave a tombstone behind. Without
    // it, the next sync would see the calendar event again
    // and bring the task back like I never removed it.
    fun tombstones(context: Context): Set<String> {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_TOMBSTONES, emptySet())
        // Copy it. The set from SharedPreferences must not
        // be changed directly.
        return HashSet(saved ?: emptySet())
    }

    fun addTombstone(context: Context, sourceEventId: String) {
        val updated = tombstones(context).toMutableSet()
        updated.add(sourceEventId)
        saveTombstones(context, updated)
    }

    // Tombstone key that works across both sync paths. The
    // provider event id and the Google event id are
    // different, but title and due time are the same.
    fun titleDueKey(title: String, dueAtMillis: Long): String {
        return "title:" + title.trim().lowercase() + "|" + dueAtMillis.toString()
    }

    fun addTombstoneFor(context: Context, reminder: Reminder) {
        val sourceId = reminder.sourceEventId
        if (sourceId != null) addTombstone(context, sourceId)
        addTombstone(context, titleDueKey(reminder.title, reminder.dueAtMillis))
    }

    fun clearTombstoneFor(context: Context, reminder: Reminder) {
        val sourceId = reminder.sourceEventId
        if (sourceId != null) clearTombstone(context, sourceId)
        clearTombstone(context, titleDueKey(reminder.title, reminder.dueAtMillis))
    }

    fun clearTombstone(context: Context, sourceEventId: String) {
        val updated = tombstones(context).toMutableSet()
        if (updated.remove(sourceEventId)) {
            saveTombstones(context, updated)
        }
    }

    private fun saveTombstones(context: Context, tombstones: Set<String>) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_TOMBSTONES, HashSet(tombstones))
            .apply()
    }

    // Deletes the real calendar event behind a synced task.
    // The source id format is eventId_beginMillis, so the
    // part before the underscore is the event to delete.
    // The deletion syncs up to Google Calendar too.
    // Returns true when an event was actually deleted.
    fun deleteCalendarEvent(context: Context, sourceEventId: String): Boolean {
        if (!hasWritePermission(context)) return false
        val eventId = sourceEventId.substringBeforeLast("_").toLongOrNull() ?: return false
        return try {
            val uri = ContentUris.withAppendedId(
                CalendarContract.Events.CONTENT_URI, eventId
            )
            context.contentResolver.delete(uri, null, null) > 0
        } catch (e: Exception) {
            // No permission or event already gone. The
            // tombstone still stops it from coming back.
            false
        }
    }

    fun lastSyncMillis(context: Context): Long {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong(KEY_LAST_SYNC, 0L)
    }

    fun lastCalendarName(context: Context): String? {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_CALENDAR_NAME, null)
    }

    // Was sync on for the matched calendar at last sync.
    fun lastCalendarSyncOn(context: Context): Boolean {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_CALENDAR_SYNC_ON, false)
    }

    // One calendar the phone calendar storage knows about.
    // Sync events off means Google is not delivering new
    // events for it to this phone. Visible off only means
    // it is hidden in calendar apps, events can still sync.
    data class CalendarInfo(
        val id: Long,
        val name: String,
        val accountName: String,
        val accountType: String,
        val syncEvents: Boolean,
        val visible: Boolean
    )

    // Plain list of every calendar on this phone, saved
    // during the last scan. Settings shows it when the
    // Kyut Reminders calendar is not found, so a screenshot
    // shows exactly what the phone sees.
    fun calendarDiagnostics(context: Context): String? {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_CALENDAR_DIAGNOSTICS, null)
    }

    // Reads every calendar on the phone, any account.
    // Also saves the diagnostics list for Settings.
    fun calendarsOnPhone(context: Context): List<CalendarInfo> {
        if (!hasPermission(context)) return emptyList()
        val projection = arrayOf(
            CalendarContract.Calendars._ID,
            CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
            CalendarContract.Calendars.ACCOUNT_NAME,
            CalendarContract.Calendars.ACCOUNT_TYPE,
            CalendarContract.Calendars.SYNC_EVENTS,
            CalendarContract.Calendars.VISIBLE
        )
        val result = ArrayList<CalendarInfo>()
        try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                null,
                null,
                CalendarContract.Calendars.CALENDAR_DISPLAY_NAME + " ASC"
            )?.use { cursor ->
                while (cursor.moveToNext()) {
                    val name = cursor.getString(1)?.trim().orEmpty()
                    if (name.isEmpty()) continue
                    result.add(
                        CalendarInfo(
                            id = cursor.getLong(0),
                            name = name,
                            accountName = cursor.getString(2).orEmpty(),
                            accountType = cursor.getString(3).orEmpty(),
                            syncEvents = cursor.getInt(4) == 1,
                            visible = cursor.getInt(5) == 1
                        )
                    )
                }
            }
        } catch (e: Exception) {
            // Provider refused the query. Empty list, and
            // the diagnostics below will say none found.
        }
        saveDiagnostics(context, result)
        return result
    }

    private fun saveDiagnostics(context: Context, calendars: List<CalendarInfo>) {
        val text = if (calendars.isEmpty()) {
            "none found"
        } else {
            calendars.joinToString(", ") { calendar ->
                calendar.name +
                    if (calendar.syncEvents) " (sync on)" else " (sync off)"
            }
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_CALENDAR_DIAGNOSTICS, text)
            .apply()
    }

    // Finds the calendar kyut writes tasks into. The exact
    // name wins. If the phone stored it under a slightly
    // different name, fall back to any name with kyut in
    // it, then any name with reminder in it. Inside each
    // group, a calendar with sync on and visible wins.
    // Returns null if nothing matches at all.
    fun matchedCalendar(context: Context): CalendarInfo? {
        val calendars = calendarsOnPhone(context)
        val groups = listOf(
            calendars.filter { it.name == CALENDAR_NAME },
            calendars.filter { it.name.lowercase().contains("kyut") },
            calendars.filter { it.name.lowercase().contains("reminder") }
        )
        for (group in groups) {
            if (group.isEmpty()) continue
            return group.sortedWith(
                compareByDescending<CalendarInfo> { it.syncEvents }
                    .thenByDescending { it.visible }
                    .thenBy { it.name.lowercase() }
            ).first()
        }
        return null
    }

    // Short version of matchedCalendar for callers that
    // only need the id and display name.
    fun findCalendar(context: Context): Pair<Long, String>? {
        val matched = matchedCalendar(context) ?: return null
        return matched.id to matched.name
    }

    // Main sync entry. Google API when signed in, phone
    // calendar provider as fallback. Safe to call often,
    // it only changes rows when events actually changed.
    // One sync at a time. The watcher service, the wake
    // chain, WorkManager, and opening the app can all ask
    // at once now, and two imports running together could
    // duplicate rows. Extra callers wait their turn.
    private val syncMutex = Mutex()

    suspend fun sync(context: Context): SyncResult {
        return syncMutex.withLock {
            if (GoogleAuth.isSignedIn(context)) {
                GoogleCalendarSync.sync(context)
            } else {
                syncFromProvider(context)
            }
        }
    }

    // Fallback sync through the phone calendar provider.
    suspend fun syncFromProvider(context: Context): SyncResult =
        withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        if (!hasPermission(appContext)) {
            return@withContext SyncResult(false, false, null, 0, 0, 0)
        }

        val calendar = matchedCalendar(appContext)
        if (calendar == null) {
            saveSyncState(appContext, null, false)
            return@withContext SyncResult(true, false, null, 0, 0, 0)
        }
        // Even with sync events off, read what is already
        // on the phone. Settings warns about the sync flag
        // so I can turn it on in Google Calendar.
        val calendarId = calendar.id
        val calendarName = calendar.name

        val events = readEvents(appContext, calendarId)
        importEvents(appContext, events, calendarName, calendar.syncEvents)
    }

    // Shared import for both sync paths. Upserts by source
    // event id, skips tombstoned and done tasks, guards
    // against duplicates, deletes future rows whose event
    // disappeared, and arms alarms for new and changed rows.
    suspend fun importEvents(
        context: Context,
        events: List<Reminder>,
        calendarName: String,
        syncEvents: Boolean
    ): SyncResult = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val dao = KyutDatabase.get(appContext).reminderDao()
        var imported = 0
        var updated = 0
        var removed = 0
        val newReminders = mutableListOf<NewReminder>()
        val seenIds = HashSet<String>()
        val removedIds = tombstones(appContext)

        for (event in events) {
            val sourceId = event.sourceEventId ?: continue
            // I removed this task in the app. Never bring it
            // back, even if the calendar event is still here
            // because the deletion has not synced yet. The
            // title and due key catches the same task coming
            // through the other sync path with a different id.
            if (sourceId in removedIds) continue
            if (titleDueKey(event.title, event.dueAtMillis) in removedIds) continue
            seenIds.add(sourceId)
            var existing = dao.bySourceEventId(sourceId)
            if (existing == null) {
                // Duplicate guard. The same task can show up
                // with a new source id if the event time was
                // edited, because the id includes the begin
                // time. Reuse the old row instead of making
                // a second copy of the same task.
                existing = dao.importedByTitleAndDue(event.title, event.dueAtMillis)
                    ?: sameEventRow(dao.imported(), sourceId)
            }
            if (existing == null) {
                // New event from kyut. Save it and arm alarms.
                val id = dao.insert(event)
                AlarmScheduler.scheduleReminder(appContext, event.copy(id = id))
                imported++
                newReminders.add(NewReminder(event.title, event.category))
            } else if (existing.done) {
                // Already done on the phone. Do not bring it back,
                // even if the calendar event is still there.
                continue
            } else if (changed(existing, event) || existing.sourceEventId != sourceId) {
                // kyut edited the event. Update and re-arm.
                // The source id is updated too, so the row
                // points at the current calendar event.
                // Snooze state is mine, not the calendar's,
                // so sync keeps it. Only a real title or
                // due time change clears it, because then
                // the old snooze ring no longer makes sense.
                val materialChange = existing.title != event.title ||
                    existing.dueAtMillis != event.dueAtMillis
                val merged = existing.copy(
                    title = event.title,
                    detail = event.detail,
                    dueAtMillis = event.dueAtMillis,
                    category = event.category,
                    alarmStyle = event.alarmStyle,
                    sourceEventId = sourceId,
                    snoozedUntilMillis = if (materialChange) {
                        null
                    } else {
                        existing.snoozedUntilMillis
                    }
                )
                dao.update(merged)
                AlarmScheduler.cancelReminder(appContext, merged.id)
                AlarmScheduler.scheduleReminder(appContext, merged)
                updated++
            }
            // Same as before: leave it alone, alarms stay armed.
        }

        // Events kyut deleted from the calendar should also
        // disappear here. Only future synced rows are checked,
        // past ones stay as history. Manual reminders have no
        // sourceEventId, so they are never touched.
        val now = System.currentTimeMillis()
        for (row in dao.imported()) {
            val sourceId = row.sourceEventId ?: continue
            if (row.dueAtMillis > now && sourceId !in seenIds) {
                AlarmScheduler.cancelReminder(appContext, row.id)
                dao.delete(row)
                removed++
            }
        }

        saveSyncState(appContext, calendarName, syncEvents)
        SyncResult(
            true, true, calendarName, imported, updated, removed,
            newReminders = newReminders
        )
    }

    // Finds the imported row for the same calendar event
    // when only the begin time changed. Only safe when one
    // row has that event id. Repeating events have many
    // rows with the same event id, one per date, and those
    // must stay separate.
    private fun sameEventRow(imported: List<Reminder>, sourceId: String): Reminder? {
        val eventId = sourceId.substringBeforeLast("_")
        val matches = imported.filter {
            it.sourceEventId?.substringBeforeLast("_") == eventId
        }
        return if (matches.size == 1) matches[0] else null
    }

    private fun changed(old: Reminder, new: Reminder): Boolean {
        return old.title != new.title ||
            old.detail != new.detail ||
            old.dueAtMillis != new.dueAtMillis ||
            old.category != new.category ||
            old.alarmStyle != new.alarmStyle
    }

    fun saveSyncState(
        context: Context,
        calendarName: String?,
        syncEvents: Boolean
    ) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putLong(KEY_LAST_SYNC, System.currentTimeMillis())
            .putString(KEY_CALENDAR_NAME, calendarName)
            .putBoolean(KEY_CALENDAR_SYNC_ON, syncEvents)
            .apply()
    }

    // Reads events for the next 60 days from the calendar.
    // Instances expands repeating events into single dates,
    // which is what alarms need.
    private fun readEvents(context: Context, calendarId: Long): List<Reminder> {
        val now = System.currentTimeMillis()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon()
            .appendPath(now.toString())
            .appendPath((now + WINDOW_DAYS * DAY_MILLIS).toString())
            .build()
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.DESCRIPTION,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.ALL_DAY
        )
        val selection = CalendarContract.Instances.CALENDAR_ID + " = ?"
        val result = ArrayList<Reminder>()

        context.contentResolver.query(
            uri,
            projection,
            selection,
            arrayOf(calendarId.toString()),
            CalendarContract.Instances.BEGIN + " ASC"
        )?.use { cursor ->
            while (cursor.moveToNext()) {
                val eventId = cursor.getLong(0)
                val title = cursor.getString(1)?.trim().orEmpty()
                if (title.isEmpty()) continue
                val description = cursor.getString(2).orEmpty()
                var begin = cursor.getLong(3)
                val allDay = cursor.getInt(4) == 1
                if (allDay) begin = allDayToLocalNineAm(begin)

                val parsed = parseDescription(description)
                result.add(
                    Reminder(
                        title = title,
                        detail = parsed.detail,
                        dueAtMillis = begin,
                        category = parsed.category,
                        alarmStyle = parsed.style,
                        sourceEventId = eventId.toString() + "_" + begin.toString()
                    )
                )
            }
        }
        return result
    }

    // All day events are stored at midnight UTC. Alarm at
    // 9 AM local on that date makes more sense for me.
    private fun allDayToLocalNineAm(beginUtcMillis: Long): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        utc.timeInMillis = beginUtcMillis
        val local = Calendar.getInstance()
        local.set(
            utc.get(Calendar.YEAR),
            utc.get(Calendar.MONTH),
            utc.get(Calendar.DAY_OF_MONTH),
            9, 0, 0
        )
        local.set(Calendar.MILLISECOND, 0)
        return local.timeInMillis
    }

    data class Parsed(val category: String, val style: String, val detail: String)

    // Reads the simple key lines from the event description.
    // Anything else in the description becomes the detail.
    fun parseDescription(description: String): Parsed {
        var category = "Personal"
        var style = AlarmScheduler.STYLE_FULL
        var detail: String? = null
        val extraLines = ArrayList<String>()

        for (rawLine in description.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            val lower = line.lowercase()
            when {
                lower.startsWith("category:") -> {
                    val value = line.substringAfter(":").trim()
                    if (value.isNotEmpty()) {
                        category = value.replaceFirstChar { it.uppercase() }
                    }
                }
                lower.startsWith("style:") -> {
                    val value = line.substringAfter(":").trim().lowercase()
                    style = if (value == "normal") {
                        AlarmScheduler.STYLE_NORMAL
                    } else {
                        AlarmScheduler.STYLE_FULL
                    }
                }
                lower.startsWith("detail:") -> {
                    detail = line.substringAfter(":").trim()
                }
                else -> extraLines.add(line)
            }
        }

        val finalDetail = detail?.takeIf { it.isNotEmpty() }
            ?: extraLines.joinToString(" ").ifEmpty { "Sir, action needed." }
        return Parsed(category, style, finalDetail)
    }
}
