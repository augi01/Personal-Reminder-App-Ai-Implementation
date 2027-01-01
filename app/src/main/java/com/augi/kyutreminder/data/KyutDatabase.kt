package com.augi.kyutreminder.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

// The local database file. Version 1 for now, if I change
// the table later I bump the version and add a migration.
@Database(entities = [Reminder::class], version = 1, exportSchema = false)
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
                ).build().also { instance = it }
            }
        }
    }
}
