package com.shalu.assistant.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [ReminderEntity::class, MoodEntryEntity::class],
    version = 3,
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

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE reminders ADD COLUMN dailyRepeat INTEGER NOT NULL DEFAULT 0")
            }
        }

        @Volatile private var INSTANCE: ShaluDatabase? = null
        fun get(context: Context): ShaluDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext, ShaluDatabase::class.java, "shalu_personal.db"
            ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build().also { INSTANCE = it }
        }
    }
}
