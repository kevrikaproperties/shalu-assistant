package com.shalu.assistant.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ReminderEntity::class, MoodEntryEntity::class],
    version = 2,
    exportSchema = false
)
abstract class ShaluDatabase : RoomDatabase() {
    abstract fun reminderDao(): ReminderDao
    abstract fun moodDao(): MoodDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS mood_entries (" +
                        "id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "mood TEXT NOT NULL, response TEXT NOT NULL, createdAtMillis INTEGER NOT NULL)"
                )
            }
        }

        @Volatile private var INSTANCE: ShaluDatabase? = null
        fun get(context: Context): ShaluDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext, ShaluDatabase::class.java, "shalu_personal.db"
            ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
        }
    }
}
