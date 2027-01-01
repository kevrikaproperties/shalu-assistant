package com.shalu.assistant.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {
    @Query("SELECT * FROM reminders ORDER BY dueAtMillis ASC")
    fun observeAll(): Flow<List<ReminderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminder: ReminderEntity): Long

    @Query("UPDATE reminders SET completed = 1, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun complete(id: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM reminders WHERE updatedAtMillis > :since")
    suspend fun changedSince(since: Long): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ReminderEntity>)

    @Query("INSERT INTO reminders (id, title, dueAtMillis, mood, completed, updatedAtMillis) VALUES (:id, :title, :dueAtMillis, :mood, :completed, :updatedAtMillis) ON CONFLICT(id) DO UPDATE SET title = excluded.title, dueAtMillis = excluded.dueAtMillis, mood = excluded.mood, completed = excluded.completed, updatedAtMillis = excluded.updatedAtMillis WHERE excluded.updatedAtMillis > reminders.updatedAtMillis")
    suspend fun mergeRemote(id: Long, title: String, dueAtMillis: Long, mood: String, completed: Boolean, updatedAtMillis: Long)
}
