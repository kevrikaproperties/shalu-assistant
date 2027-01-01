package com.shalu.assistant.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(entities = [ReminderEntity::class], version = 1, exportSchema = false)
abstract class ShaluDatabase : RoomDatabase() {
    abstract fun reminderDao(): ReminderDao

    companion object {
        @Volatile private var INSTANCE: ShaluDatabase? = null
        fun get(context: Context): ShaluDatabase = INSTANCE ?: synchronized(this) {
            INSTANCE ?: Room.databaseBuilder(
                context.applicationContext, ShaluDatabase::class.java, "shalu_personal.db"
            ).fallbackToDestructiveMigration().build().also { INSTANCE = it }
        }
    }
}
