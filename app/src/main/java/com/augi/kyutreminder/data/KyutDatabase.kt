package com.augi.kyutreminder.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

// The local database file. Version 2 adds sourceEventId
// for calendar sync. Version 3 adds snoozedUntilMillis
// so a snoozed task remembers its next ring time. The
// migrations below keep old data, so my reminders
// survive the update.
@Database(entities = [Reminder::class], version = 3, exportSchema = false)
abstract class KyutDatabase : RoomDatabase() {

    abstract fun reminderDao(): ReminderDao

    companion object {
        @Volatile
        private var instance: KyutDatabase? = null

        // One database for the whole app, made once.
        fun get(context: Context): KyutDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    KyutDatabase::class.java,
                    "kyut-reminders.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { instance = it }
            }
        }

        // Version 1 to 2: add the calendar source column.
        // Old rows get null, which means manual reminder.
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE reminders ADD COLUMN sourceEventId TEXT"
                )
            }
        }

        // Version 2 to 3: add the snooze column. Old rows
        // get null, which means not snoozed. Room stores
        // a Long as INTEGER.
        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE reminders ADD COLUMN snoozedUntilMillis INTEGER"
                )
            }
        }
    }
}
