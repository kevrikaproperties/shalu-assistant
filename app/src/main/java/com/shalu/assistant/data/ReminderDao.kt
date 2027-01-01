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

    @Query("SELECT * FROM reminders WHERE completed = 0 AND (dueAtMillis > :now OR dailyRepeat = 1)")
    suspend fun upcoming(now: Long): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<ReminderEntity>)

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): ReminderEntity?

    @Query("UPDATE reminders SET dueAtMillis = :dueAt, updatedAtMillis = :updatedAt WHERE id = :id")
    suspend fun updateDueAt(id: Long, dueAt: Long, updatedAt: Long = System.currentTimeMillis())
}
