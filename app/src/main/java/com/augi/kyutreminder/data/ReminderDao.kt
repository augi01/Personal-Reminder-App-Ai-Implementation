package com.augi.kyutreminder.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

// Database questions for reminders. Room writes the real
// SQL code for me from these annotations.
@Dao
interface ReminderDao {

    // All reminders, soonest first. Flow means the screens
    // update by themselves when the data changes.
    @Query("SELECT * FROM reminders ORDER BY dueAtMillis ASC")
    fun observeAll(): Flow<List<Reminder>>

    @Query("SELECT * FROM reminders WHERE done = 0 AND dueAtMillis > :now ORDER BY dueAtMillis ASC")
    suspend fun futureUndone(now: Long): List<Reminder>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun byId(id: Long): Reminder?

    // Synced reminder for one calendar event, if it exists.
    @Query("SELECT * FROM reminders WHERE sourceEventId = :sourceEventId LIMIT 1")
    suspend fun bySourceEventId(sourceEventId: String): Reminder?

    // Imported reminder with the same title and due time.
    // Used to avoid duplicates if an event id changes.
    @Query(
        "SELECT * FROM reminders WHERE sourceEventId IS NOT NULL " +
            "AND title = :title AND dueAtMillis = :dueAtMillis LIMIT 1"
    )
    suspend fun importedByTitleAndDue(title: String, dueAtMillis: Long): Reminder?

    // All reminders that came from calendar sync.
    @Query("SELECT * FROM reminders WHERE sourceEventId IS NOT NULL")
    suspend fun imported(): List<Reminder>

    @Query("SELECT COUNT(*) FROM reminders")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminder: Reminder): Long

    @Update
    suspend fun update(reminder: Reminder)

    @Delete
    suspend fun delete(reminder: Reminder)
}
